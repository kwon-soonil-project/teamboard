package com.teamboard.domain.notification.reminder;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 예약 알림.
 * <ul>
 *   <li>1분마다: 회의 시작 30분 전 알림</li>
 *   <li>9시~21시 매 정각: 내일 마감인 작업의 담당자에게 마감 하루 전 알림 (그 사이 마감일이 바뀐 작업도 챙김)</li>
 * </ul>
 * {@code teamboard.notification.meeting-reminder.enabled=false} 로 둘 다 끌 수 있습니다. (테스트용)
 */
@Component
@ConditionalOnProperty(name = "teamboard.notification.meeting-reminder.enabled", havingValue = "true", matchIfMissing = true)
class MeetingReminderScheduler {

    private static final Logger log = LoggerFactory.getLogger(MeetingReminderScheduler.class);

    private final MeetingReminderService service;
    private final TaskDueReminderService taskDue;

    MeetingReminderScheduler(MeetingReminderService service, TaskDueReminderService taskDue) {
        this.service = service;
        this.taskDue = taskDue;
    }

    @Scheduled(fixedDelayString = "PT1M", initialDelayString = "PT30S")
    void run() {
        try {
            int sent = service.sendDueReminders();
            if (sent > 0) {
                log.info("회의 30분 전 알림 {}건 발송", sent);
            }
        } catch (RuntimeException e) {
            log.warn("회의 30분 전 알림 실패", e);
        }
    }

    @Scheduled(cron = "0 0 9-21 * * *", zone = "Asia/Seoul")
    void taskDueSoon() {
        try {
            int sent = taskDue.sendDueTomorrow();
            if (sent > 0) {
                log.info("작업 마감 하루 전 알림 {}건 발송", sent);
            }
        } catch (RuntimeException e) {
            log.warn("작업 마감 하루 전 알림 실패", e);
        }
    }

    @Scheduled(cron = "0 0 4 * * *", zone = "Asia/Seoul")
    void cleanUp() {
        service.cleanUp();
        taskDue.cleanUp();
    }
}
