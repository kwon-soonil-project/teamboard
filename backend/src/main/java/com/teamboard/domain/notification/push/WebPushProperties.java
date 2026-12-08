package com.teamboard.domain.notification.push;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Web Push(VAPID) 설정.
 *
 * @param publicKey  VAPID 공개키 (base64url, 비압축 P-256 65바이트). 비우면 DB 에 한 번 만들어 둔 키를 씁니다
 * @param privateKey VAPID 개인키 (base64url, 32바이트)
 * @param subject    푸시 서비스가 문제 시 연락할 주소 (mailto: 또는 https:)
 * @param enabled    false 면 푸시를 보내지 않습니다 (알림함·실시간 알림은 그대로)
 */
@ConfigurationProperties("teamboard.webpush")
public record WebPushProperties(String publicKey, String privateKey, String subject, Boolean enabled) {

    public boolean isEnabled() {
        return enabled == null || enabled;
    }

    public String subjectOrDefault() {
        return subject == null || subject.isBlank() ? "mailto:admin@teamboard.local" : subject;
    }
}
