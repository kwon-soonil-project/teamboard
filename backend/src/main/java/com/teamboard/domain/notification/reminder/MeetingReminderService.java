package com.teamboard.domain.notification.reminder;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.teamboard.domain.notification.NotificationRequest;
import com.teamboard.domain.notification.NotificationService;
import com.teamboard.domain.notification.NotificationType;

/** 회의 시작 30분 전 알림 한 번 돌리기. {@link MeetingReminderScheduler} 가 1분마다 부릅니다. */
@Service
public class MeetingReminderService {

    static final Duration LEAD_TIME = Duration.ofMinutes(30);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final ObjectProvider<MeetingReminderSource> source;
    private final MeetingReminderLogRepository logs;
    private final NotificationService notifications;
    private final Clock clock;

    public MeetingReminderService(ObjectProvider<MeetingReminderSource> source, MeetingReminderLogRepository logs,
            NotificationService notifications, ObjectProvider<Clock> clock) {
        this.source = source;
        this.logs = logs;
        this.notifications = notifications;
        this.clock = clock.getIfAvailable(Clock::systemDefaultZone);
    }

    /**
     * 지금부터 30분 안에 시작하는 회차 중 아직 알리지 않은 것을 알립니다.
     * 서버가 잠시 멈췄다 켜져도 시작 전이면 늦게라도 한 번 보냅니다. 보낸 회차 수를 돌려줍니다.
     */
    @Transactional
    public int sendDueReminders() {
        MeetingReminderSource meetings = source.getIfAvailable();
        if (meetings == null) {
            return 0;
        }
        LocalDateTime now = LocalDateTime.now(clock);
        int sent = 0;
        for (UpcomingMeeting m : meetings.findStartingBetween(now, now.plus(LEAD_TIME))) {
            if (logs.existsByMeetingIdAndOccurrenceStartAt(m.meetingId(), m.startAt())) {
                continue;
            }
            logs.save(new MeetingReminderLog(m.meetingId(), m.startAt()));
            long minutes = Math.max(1, Duration.between(now, m.startAt()).toMinutes());
            notifications.send(new NotificationRequest(m.attendeeUserIds(), NotificationType.MEETING_REMINDER,
                    m.projectId(), "MEETING", m.meetingId(),
                    "%s 회의가 %d분 뒤(%s)에 시작합니다.".formatted(m.title(), minutes, m.startAt().format(TIME)),
                    null));
            sent++;
        }
        return sent;
    }

    /** 지난 기록 정리 (하루 지난 것). */
    @Transactional
    public int cleanUp() {
        return logs.deleteOlderThan(LocalDateTime.now(clock).minusDays(1));
    }
}
