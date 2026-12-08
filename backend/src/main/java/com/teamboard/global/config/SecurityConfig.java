package com.teamboard.global.config;

import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationProvider;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.teamboard.domain.agent.AgentKeyAuthenticator;
import com.teamboard.domain.agent.AgentKeys;
import com.teamboard.domain.agent.AgentRequestGuard;
import com.teamboard.global.security.JsonSecurityErrorHandler;
import com.teamboard.global.security.JwtConfig;

/**
 * 보안 설정.
 * <ul>
 *   <li>인증: {@code Authorization: Bearer <accessToken>} (Spring OAuth2 Resource Server 의 JWT 필터)</li>
 *   <li>현재 사용자: {@link com.teamboard.global.security.CurrentUser#id()}</li>
 *   <li>인가(프로젝트 역할)는 @PreAuthorize 메서드 보안에서 검사합니다.</li>
 * </ul>
 * {@code @WebMvcTest} 에서는 {@code @Import(SecurityConfig.class)} 하나로 JWT 설정까지 함께 들어옵니다.
 */
@Configuration
@Import({JwtConfig.class, JsonSecurityErrorHandler.class})
public class SecurityConfig {

    /** 로그인 없이 열어 두는 경로 */
    private static final String[] PUBLIC_PATHS = {
            "/api/health", "/actuator/health/**", "/error",
            "/ws/**", // STOMP 는 CONNECT 프레임에서 JWT 를 검증합니다.
            "/api/v1/auth/signup", "/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/auth/logout",
    };

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, JsonSecurityErrorHandler errorHandler,
            JwtDecoder jwtDecoder, ObjectProvider<AgentKeyAuthenticator> agentKeyAuthenticator,
            @Value("${teamboard.agent.rate-limit-per-minute:120}") int agentRateLimit) throws Exception {
        AuthenticationManager bearerManager = bearerAuthenticationManager(jwtDecoder,
                agentKeyAuthenticator.getIfAvailable());
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(errorHandler)
                        .accessDeniedHandler(errorHandler))
                .oauth2ResourceServer(o -> o
                        .authenticationManagerResolver(request -> bearerManager)
                        .authenticationEntryPoint(errorHandler)
                        .accessDeniedHandler(errorHandler))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        .anyRequest().authenticated())
                .addFilterAfter(new AgentRequestGuard(errorHandler, agentRateLimit),
                        BearerTokenAuthenticationFilter.class);
        return http.build();
    }

    /**
     * Bearer 토큰이 {@code tb_agent_} 로 시작하면 에이전트 API 키로, 아니면 사람의 JWT 로 확인합니다.
     * 두 경우 모두 인증 이름은 users.id 입니다. ({@code @WebMvcTest} 처럼 에이전트 빈이 없으면 JWT 만 받습니다.)
     */
    static AuthenticationManager bearerAuthenticationManager(JwtDecoder jwtDecoder,
            AgentKeyAuthenticator agentKeyAuthenticator) {
        AuthenticationManager jwtManager = new ProviderManager(new JwtAuthenticationProvider(jwtDecoder));
        return authentication -> {
            String token = ((BearerTokenAuthenticationToken) authentication).getToken();
            if (agentKeyAuthenticator != null && AgentKeys.looksLikeKey(token)) {
                return agentKeyAuthenticator.authenticate(token)
                        .orElseThrow(() -> new InvalidBearerTokenException("API 키가 유효하지 않습니다."));
            }
            return jwtManager.authenticate(authentication);
        };
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder(); // 기본 bcrypt
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${teamboard.cors.allowed-origins}") List<String> allowedOrigins) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
