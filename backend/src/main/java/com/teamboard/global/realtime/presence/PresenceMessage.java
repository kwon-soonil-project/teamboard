package com.teamboard.global.realtime.presence;

/**
 * 클라이언트 → 서버 접속 알림.
 *
 * @param action     ENTER 또는 LEAVE
 * @param documentId 지금 보고 있는 문서 id (문서 화면이 아니면 null)
 */
public record PresenceMessage(PresenceAction action, Long documentId) {
}
