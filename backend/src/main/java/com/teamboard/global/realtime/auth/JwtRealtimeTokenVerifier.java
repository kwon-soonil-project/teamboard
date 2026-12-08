package com.teamboard.global.realtime.auth;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.teamboard.global.error.ApiException;
import com.teamboard.global.security.AccessTokenVerifier;

/** STOMP CONNECT 토큰을 로그인 기능의 JWT 검증으로 확인합니다. */
@Component
class JwtRealtimeTokenVerifier implements RealtimeTokenVerifier {

    private final AccessTokenVerifier accessTokenVerifier;

    JwtRealtimeTokenVerifier(AccessTokenVerifier accessTokenVerifier) {
        this.accessTokenVerifier = accessTokenVerifier;
    }

    @Override
    public Optional<Long> verify(String accessToken) {
        try {
            return Optional.of(accessTokenVerifier.verify(accessToken));
        } catch (ApiException e) {
            return Optional.empty();
        }
    }
}
