package com.teamboard.domain.notification;

import java.time.LocalDateTime;

/** 알림함 목록과 /user/queue/notifications 실시간 메시지에 같은 모양으로 씁니다. */
public record NotificationResponse(
        Long id,
        NotificationType type,
        Long projectId,
        String targetType,
        Long targetId,
        Long actorId,
        String message,
        boolean read,
        LocalDateTime createdAt,
        /** 눌렀을 때 열 화면 경로 (예: /projects/3/tasks?taskId=9) */
        String link) {

    public static NotificationResponse from(Notification n) {
        return new NotificationResponse(n.getId(), n.getType(), n.getProjectId(), n.getTargetType(),
                n.getTargetId(), n.getActorId(), n.getMessage(), n.isRead(), n.getCreatedAt(),
                NotificationLinks.of(n.getProjectId(), n.getTargetType(), n.getTargetId()));
    }
}
