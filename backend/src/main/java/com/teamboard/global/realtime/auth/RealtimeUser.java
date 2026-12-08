package com.teamboard.global.realtime.auth;

import java.security.Principal;

/**
 * WebSocket 세션의 사용자. {@link #getName()} 이 사용자 id 문자열이라
 * {@code convertAndSendToUser(userId.toString(), ...)} 로 그 사용자에게 보낼 수 있습니다.
 */
public record RealtimeUser(Long userId) implements Principal {

    @Override
    public String getName() {
        return String.valueOf(userId);
    }
}
