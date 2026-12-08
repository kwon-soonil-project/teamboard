package com.teamboard.domain.auth;

import com.teamboard.domain.user.UserResponse;

/** 서비스 내부 결과: 응답 본문 + 쿠키로 내려줄 리프레시 토큰 원문 */
public record AuthTokens(String accessToken, long expiresIn, String refreshToken, UserResponse user) {

    public TokenResponse toResponse() {
        return new TokenResponse(accessToken, "Bearer", expiresIn, user);
    }
}
