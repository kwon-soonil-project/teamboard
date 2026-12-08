package com.teamboard.domain.meeting.support;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.teamboard.domain.activity.ActivityAction;
import com.teamboard.domain.activity.ActivityLogService;
import com.teamboard.domain.meeting.Meeting;
import com.teamboard.domain.notification.NotificationRequest;
import com.teamboard.domain.notification.NotificationService;
import com.teamboard.domain.notification.NotificationType;
import com.teamboard.global.realtime.ProjectEventPublisher;
import com.teamboard.global.realtime.ProjectEventTypes;

import lombok.RequiredArgsConstructor;

/**
 * 회의 변경을 실시간 반영(/topic/projects/{id})과 알림함으로 내보냅니다. 모두 서비스 트랜잭션 안에서 부르며,
 * 실제 전송은 커밋 뒤에 일어납니다.
 * <p>
 * 실시간 payload 는 { meetingId, occurrence } 정도만 담습니다. 화면은 이벤트를 받으면 목록을 다시 불러옵니다.
 */
@Component
@RequiredArgsConstructor
public class MeetingNotifier {

    static final String TARGET_TYPE = "MEETING";
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("M/d HH:mm");

    private final ProjectEventPublisher events;
    private final NotificationService notifications;
    private final ActivityLogService activityLog;

    /** 회의 등록: 참석자 전원에게 MEETING_INVITED. */
    public void created(Meeting m, long actorId) {
        publish(m, ProjectEventTypes.MEETING_CREATED, null, actorId);
        record(m, ActivityAction.MEETING_CREATED, null, actorId);
        notify(m, m.attendeeIds(), NotificationType.MEETING_INVITED,
                "'" + m.getTitle() + "' 회의에 초대됐어요 (" + WHEN.format(m.getStartAt()) + ").", actorId);
    }

    /**
     * 회의 내용 변경.
     *
     * @param occurrence      한 회차만 바꿨으면 그 회차의 원래 시작 시각, 아니면 null
     * @param invited         새로 초대된 사람 (MEETING_INVITED)
     * @param scheduleChanged 시간·장소·반복이 바뀌었는지 (기존 참석자에게 MEETING_UPDATED)
     */
    public void updated(Meeting m, LocalDateTime occurrence, Collection<Long> invited, boolean scheduleChanged,
                        long actorId) {
        publish(m, ProjectEventTypes.MEETING_UPDATED, occurrence, actorId);
        record(m, ActivityAction.MEETING_UPDATED, occurrence == null ? null : WHEN.format(occurrence) + " 회차", actorId);
        notifyChanges(m, occurrence, invited, scheduleChanged, actorId);
    }

    /** "이후 회차 모두 변경"으로 반복을 나눔: original 은 MEETING_UPDATED, created 는 MEETING_CREATED. */
    public void split(Meeting original, Meeting created, Collection<Long> invited, boolean scheduleChanged,
                      long actorId) {
        publish(original, ProjectEventTypes.MEETING_UPDATED, null, actorId);
        record(original, ActivityAction.MEETING_UPDATED, null, actorId);
        publish(created, ProjectEventTypes.MEETING_CREATED, null, actorId);
        notifyChanges(created, null, invited, scheduleChanged, actorId);
    }

    /**
     * 회의 또는 회차 취소·삭제: 참석자에게 MEETING_CANCELLED.
     *
     * @param occurrence 한 회차만 취소했으면 그 회차, "이후 모두"면 첫 취소 회차, 전체 삭제면 null
     * @param following  occurrence 부터 이후 회차 모두 취소했는지
     * @param removed    meetings 행이 지워졌는지 (MEETING_DELETED)
     */
    public void cancelled(Meeting m, LocalDateTime occurrence, boolean following, Collection<Long> attendeeIds,
                          boolean removed, long actorId) {
        publish(m, removed ? ProjectEventTypes.MEETING_DELETED : ProjectEventTypes.MEETING_UPDATED, occurrence,
                actorId);
        record(m, removed ? ActivityAction.MEETING_DELETED : ActivityAction.MEETING_CANCELLED,
                occurrence == null ? null : WHEN.format(occurrence) + (following ? " 회차부터 이후 모두" : " 회차"),
                actorId);
        String message = occurrence == null
                ? "'" + m.getTitle() + "' 회의가 취소됐어요."
                : following
                ? "'" + m.getTitle() + "' 회의의 " + WHEN.format(occurrence) + " 회차부터 이후 회차가 취소됐어요."
                : "'" + m.getTitle() + "' 회의의 " + WHEN.format(occurrence) + " 회차가 취소됐어요.";
        notify(m, attendeeIds, NotificationType.MEETING_CANCELLED, message, actorId);
    }

    /** 참석 응답 변경 (실시간 반영만). */
    public void responded(Meeting m, long userId, long actorId) {
        events.publish(m.getProjectId(), ProjectEventTypes.MEETING_RESPONSE_UPDATED, m.getId(), m.getVersion(),
                actorId, Map.of("meetingId", m.getId(), "userId", userId,
                        "response", m.attendee(userId).map(a -> a.getResponse().name()).orElse("PENDING")));
    }

    private void notifyChanges(Meeting m, LocalDateTime occurrence, Collection<Long> invited, boolean scheduleChanged,
                               long actorId) {
        if (!invited.isEmpty()) {
            notify(m, invited, NotificationType.MEETING_INVITED,
                    "'" + m.getTitle() + "' 회의에 초대됐어요 (" + WHEN.format(m.getStartAt()) + ").", actorId);
        }
        if (scheduleChanged) {
            Set<Long> invitedSet = new HashSet<>(invited);
            List<Long> existing = m.attendeeIds().stream().filter(id -> !invitedSet.contains(id)).toList();
            String message = occurrence == null
                    ? "'" + m.getTitle() + "' 회의 일정이 바뀌었어요."
                    : "'" + m.getTitle() + "' 회의의 " + WHEN.format(occurrence) + " 회차 일정이 바뀌었어요.";
            notify(m, existing, NotificationType.MEETING_UPDATED, message, actorId);
        }
    }

    private void publish(Meeting m, String type, LocalDateTime occurrence, long actorId) {
        Map<String, Object> payload = occurrence == null
                ? Map.of("meetingId", m.getId())
                : Map.of("meetingId", m.getId(), "occurrence", occurrence.toString());
        events.publish(m.getProjectId(), type, m.getId(), m.getVersion(), actorId, payload);
    }

    private void record(Meeting m, ActivityAction action, String detail, long actorId) {
        activityLog.record(m.getProjectId(), actorId, action, m.getId(), m.getTitle(), detail);
    }

    private void notify(Meeting m, Collection<Long> recipients, NotificationType type, String message, long actorId) {
        notifications.send(new NotificationRequest(recipients, type, m.getProjectId(), TARGET_TYPE, m.getId(),
                message, actorId));
    }
}
