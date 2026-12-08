package com.teamboard.domain.document.collab;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * collab 서버 전용 내부 API(/internal/**) 보안.
 * 로그인(JWT)과 무관하게 X-Internal-Secret 헤더가 맞는 요청만 통과시킵니다. 일반 API 보안 설정보다 먼저 적용됩니다.
 * 운영에서는 /internal/** 을 외부에 노출하지 않도록 프록시에서도 막습니다.
 */
@Configuration
public class InternalApiSecurityConfig {

    @Bean
    @Order(1)
    SecurityFilterChain internalApiFilterChain(HttpSecurity http, CollabProperties props) throws Exception {
        byte[] expected = props.internalSecret().getBytes(StandardCharsets.UTF_8);
        http
                .securityMatcher("/internal/**")
                .csrf(AbstractHttpConfigurer::disable)
                .cors(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new SecretHeaderFilter(expected), SecurityContextHolderFilter.class)
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        return http.build();
    }

    static final class SecretHeaderFilter extends OncePerRequestFilter {

        private final byte[] expected;

        SecretHeaderFilter(byte[] expected) {
            this.expected = expected;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            String given = request.getHeader(CollabClient.SECRET_HEADER);
            if (given == null || !MessageDigest.isEqual(expected, given.getBytes(StandardCharsets.UTF_8))) {
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
                return;
            }
            chain.doFilter(request, response);
        }
    }
}
