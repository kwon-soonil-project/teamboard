package com.teamboard.domain.notification;

import java.util.Collection;

/**
 * 알림 보내기 요청.
 *
 * @param recipientIds 받는 사람 id. actorId 와 같은 사람은 자동으로 빠집니다
 * @param type         알림 종류
 * @param projectId    관련 프로젝트 (없으면 null)
 * @param targetType   눌렀을 때 이동할 대상 종류 (TASK, MEETING, DOCUMENT, PROJECT, TEAM 등)
 * @param targetId     대상 id
 * @param message      알림함·브라우저 알림에 보일 문장 (최대 500자)
 * @param actorId      알림을 일으킨 사람 (시스템이면 null)
 */
public record NotificationRequest(
        Collection<Long> recipientIds,
        NotificationType type,
        Long projectId,
        String targetType,
        Long targetId,
        String message,
        Long actorId) {
}
