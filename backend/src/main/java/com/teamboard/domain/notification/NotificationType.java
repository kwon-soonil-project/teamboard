package com.teamboard.domain.notification;

/** 알림 종류. DB 에는 이름 문자열로 저장합니다. */
public enum NotificationType {
    TASK_ASSIGNED,
    TASK_STATUS_CHANGED,
    DUE_SOON,
    MEETING_INVITED,
    MEETING_UPDATED,
    MEETING_CANCELLED,
    MEETING_REMINDER,
    COMMENT_ADDED,
    MENTION,
    ROLE_CHANGED,
    PROJECT_REMOVED,
    TEAM_INVITED
}
