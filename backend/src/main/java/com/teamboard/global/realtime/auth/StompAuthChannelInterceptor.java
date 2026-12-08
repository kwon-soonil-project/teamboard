package com.teamboard.global.realtime.auth;

import java.security.Principal;
import java.util.Optional;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import com.teamboard.global.realtime.RealtimeDestinations;

/**
 * STOMP 프레임 인증·인가.
 * <ul>
 *   <li>CONNECT: {@code Authorization: Bearer <JWT>} 헤더를 검증하고 세션 사용자를 정합니다.</li>
 *   <li>SUBSCRIBE: {@code /topic/projects/{id}[/presence]} 는 프로젝트 VIEWER 이상, {@code /user/queue/**} 는 로그인만.
 *       그 밖의 목적지는 거부합니다.</li>
 *   <li>SEND: {@code /app/projects/{id}/presence} 만 허용(VIEWER 이상).</li>
 * </ul>
 * 거부하면 예외를 던지고, 클라이언트는 ERROR 프레임을 받습니다.
 */
@Component
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    static final String DEV_TOKEN_PREFIX = "dev-";

    private final ObjectProvider<RealtimeTokenVerifier> tokenVerifier;
    private final ObjectProvider<RealtimeProjectAccessChecker> accessChecker;
    private final RealtimeProperties properties;

    public StompAuthChannelInterceptor(ObjectProvider<RealtimeTokenVerifier> tokenVerifier,
            ObjectProvider<RealtimeProjectAccessChecker> accessChecker,
            RealtimeProperties properties) {
        this.tokenVerifier = tokenVerifier;
        this.accessChecker = accessChecker;
        this.properties = properties;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }
        StompCommand command = accessor.getCommand();
        switch (command) {
            case CONNECT, STOMP -> accessor.setUser(authenticate(accessor));
            case SUBSCRIBE -> authorizeSubscribe(accessor);
            case SEND -> authorizeSend(accessor);
            default -> {
            }
        }
        return message;
    }

    private RealtimeUser authenticate(StompHeaderAccessor accessor) {
        String header = accessor.getFirstNativeHeader("Authorization");
        if (header == null || !header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new MessageDeliveryException("UNAUTHORIZED: Authorization 헤더가 없습니다.");
        }
        String token = header.substring(7).trim();
        Long userId = verify(token)
                .orElseThrow(() -> new MessageDeliveryException("UNAUTHORIZED: 토큰이 유효하지 않습니다."));
        return new RealtimeUser(userId);
    }

    private Optional<Long> verify(String token) {
        RealtimeTokenVerifier verifier = tokenVerifier.getIfAvailable();
        if (verifier != null) {
            return verifier.verify(token);
        }
        if (properties.devAuth() && token.startsWith(DEV_TOKEN_PREFIX)) {
            try {
                return Optional.of(Long.valueOf(token.substring(DEV_TOKEN_PREFIX.length())));
            } catch (NumberFormatException e) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    private void authorizeSubscribe(StompHeaderAccessor accessor) {
        Long userId = requireUser(accessor);
        String destination = accessor.getDestination();
        if (destination != null && destination.startsWith("/user/queue/")) {
            return;
        }
        Long projectId = RealtimeDestinations.projectIdOfTopic(destination);
        if (projectId == null || !canView(userId, projectId)) {
            throw new MessageDeliveryException("FORBIDDEN: 구독할 수 없는 경로입니다: " + destination);
        }
    }

    private void authorizeSend(StompHeaderAccessor accessor) {
        Long userId = requireUser(accessor);
        Long projectId = RealtimeDestinations.projectIdOfAppDestination(accessor.getDestination());
        if (projectId == null || !canView(userId, projectId)) {
            throw new MessageDeliveryException("FORBIDDEN: 보낼 수 없는 경로입니다: " + accessor.getDestination());
        }
    }

    private boolean canView(Long userId, Long projectId) {
        RealtimeProjectAccessChecker checker = accessChecker.getIfAvailable();
        if (checker != null) {
            return checker.canView(userId, projectId);
        }
        return properties.devAuth();
    }

    private static Long requireUser(StompHeaderAccessor accessor) {
        Principal user = accessor.getUser();
        if (user instanceof RealtimeUser realtimeUser) {
            return realtimeUser.userId();
        }
        throw new MessageDeliveryException("UNAUTHORIZED: 연결 인증이 필요합니다.");
    }
}
