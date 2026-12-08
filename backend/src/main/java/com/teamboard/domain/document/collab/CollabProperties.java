package com.teamboard.domain.document.collab;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 문서 동시 편집 서버(collab/, Hocuspocus) 연동 설정.
 *
 * @param url            collab 서버 HTTP 주소 (버전 저장 전 즉시 저장, 버전 복원 요청에 씀)
 * @param internalSecret collab ↔ Spring 내부 API 공유 비밀값 (X-Internal-Secret 헤더). 접속권 서명에도 씁니다.
 * @param ticketTtl      접속권 유효 시간
 * @param autoRevisionInterval 편집 중 자동 버전을 남기는 간격
 */
@ConfigurationProperties(prefix = "teamboard.collab")
public record CollabProperties(
        String url,
        String internalSecret,
        Duration ticketTtl,
        Duration autoRevisionInterval) {

    public static String documentName(Long documentId) {
        return "doc-" + documentId;
    }

    /** "doc-123" → 123, 형식이 다르면 null */
    public static Long parseDocumentName(String name) {
        if (name == null || !name.startsWith("doc-")) {
            return null;
        }
        try {
            return Long.valueOf(name.substring(4));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
