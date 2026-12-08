package com.teamboard.global.realtime;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** STOMP 목적지 경로를 한곳에서 관리합니다. */
public final class RealtimeDestinations {

    private RealtimeDestinations() {
    }

    /** 사용자별 알림 큐. 서버는 convertAndSendToUser(userId, 이 값) 으로 보내고, 클라이언트는 /user/queue/notifications 를 구독합니다. */
    public static final String NOTIFICATION_QUEUE = "/queue/notifications";

    private static final Pattern PROJECT_TOPIC = Pattern.compile("^/topic/projects/(\\d+)(/presence)?$");
    private static final Pattern PROJECT_APP = Pattern.compile("^/app/projects/(\\d+)/presence$");

    public static String projectTopic(Long projectId) {
        return "/topic/projects/" + projectId;
    }

    public static String presenceTopic(Long projectId) {
        return "/topic/projects/" + projectId + "/presence";
    }

    /** {@code /topic/projects/{id}} 또는 {@code /topic/projects/{id}/presence} 이면 프로젝트 id, 아니면 null. */
    public static Long projectIdOfTopic(String destination) {
        return match(PROJECT_TOPIC, destination);
    }

    /** {@code /app/projects/{id}/presence} 이면 프로젝트 id, 아니면 null. */
    public static Long projectIdOfAppDestination(String destination) {
        return match(PROJECT_APP, destination);
    }

    private static Long match(Pattern pattern, String destination) {
        if (destination == null) {
            return null;
        }
        Matcher m = pattern.matcher(destination);
        return m.matches() ? Long.valueOf(m.group(1)) : null;
    }
}
