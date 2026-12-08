package com.teamboard.global.realtime.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param devAuth 개발 전용. true 면 JWT·권한 구현이 없을 때 {@code dev-{userId}} 토큰을 받고 모든 프로젝트 구독을 허용합니다.
 *                운영에서는 절대 켜지 마세요.
 */
@ConfigurationProperties("teamboard.realtime")
public record RealtimeProperties(boolean devAuth) {
}
