package com.teamboard.domain.auth;

import com.teamboard.domain.user.UserResponse;

/** 로그인·회원가입·갱신 응답. 리프레시 토큰은 본문이 아니라 HttpOnly 쿠키로 내려갑니다. */
public record TokenResponse(String accessToken, String tokenType, long expiresIn, UserResponse user) {
}
