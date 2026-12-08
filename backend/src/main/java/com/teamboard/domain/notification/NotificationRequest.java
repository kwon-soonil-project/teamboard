package com.teamboard.domain.notification;

import java.util.Collection;

/** [임시] 실시간·알림 PR이 합쳐지면 그쪽 파일로 바뀝니다. */
public record NotificationRequest(Collection<Long> recipientIds, NotificationType type, Long projectId,
        String targetType, Long targetId, String message, Long actorId) {
}
