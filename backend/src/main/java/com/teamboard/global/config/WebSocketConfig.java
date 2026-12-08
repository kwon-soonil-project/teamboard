package com.teamboard.global.config;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import com.teamboard.global.realtime.auth.StompAuthChannelInterceptor;

/**
 * 실시간 반영용 STOMP 설정 (Spring 내장 Simple Broker).
 * <ul>
 *   <li>접속: {@code /ws}</li>
 *   <li>구독: {@code /topic/projects/{projectId}} 등 (서버 → 클라이언트 브로드캐스트)</li>
 *   <li>발행: {@code /app/...} (클라이언트 → 서버)</li>
 * </ul>
 * CONNECT 때 JWT 검증, SUBSCRIBE·SEND 때 프로젝트 권한 검사는 {@link StompAuthChannelInterceptor} 가 합니다.
 * 다른 기능이 변경을 알릴 때는 {@code ProjectEventPublisher}, 알림은 {@code NotificationService} 를 쓰세요.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final List<String> allowedOrigins;
    private final StompAuthChannelInterceptor authInterceptor;

    public WebSocketConfig(@Value("${teamboard.cors.allowed-origins}") List<String> allowedOrigins,
            StompAuthChannelInterceptor authInterceptor) {
        this.allowedOrigins = allowedOrigins;
        this.authInterceptor = authInterceptor;
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws").setAllowedOrigins(allowedOrigins.toArray(String[]::new));
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic", "/queue");
        registry.setApplicationDestinationPrefixes("/app");
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(authInterceptor);
    }
}
