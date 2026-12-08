package com.teamboard.domain.auth.oauth;

import com.teamboard.domain.user.AuthProvider;

/**
 * 소셜 로그인 제공자별 사용자 정보. (소셜 로그인을 붙일 때 구현합니다 — 아직 구현체 없음)
 * <p>
 * 붙이는 순서: application.yml 에 spring.security.oauth2.client 설정 → 제공자별 구현체(GoogleUserInfo 등) →
 * OAuth2SuccessHandler 에서 {@code AuthService.loginWithIdentity(info)} 호출 → 프론트 /oauth/callback 화면.
 */
public interface OAuth2UserInfo {

    AuthProvider provider();

    String providerUserId();

    String email();

    String name();

    String profileImageUrl();
}
