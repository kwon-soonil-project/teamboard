package com.teamboard.domain.notification;

/** 알림을 눌렀을 때 열 화면 경로. 알림함·브라우저 푸시가 같은 값을 씁니다. */
public final class NotificationLinks {

    private NotificationLinks() {
    }

    public static String of(Long projectId, String targetType, Long targetId) {
        if (projectId == null || targetType == null) {
            return "/"; // 팀 초대 등: 홈의 "받은 초대"에서 확인
        }
        String project = "/projects/" + projectId;
        if (targetId == null) {
            return project;
        }
        return switch (targetType) {
            case "TASK" -> project + "/tasks?taskId=" + targetId;
            case "MEETING" -> project + "/meetings?meetingId=" + targetId;
            case "DOCUMENT" -> project + "/docs/" + targetId;
            default -> project;
        };
    }
}
