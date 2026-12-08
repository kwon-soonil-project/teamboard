package com.teamboard.domain.notification.reminder;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 1분마다 회의 30분 전 알림을 확인합니다. {@code teamboard.notification.meeting-reminder.enabled=false} 로 끌 수 있습니다. */
@Component
@ConditionalOnProperty(name = "teamboard.notification.meeting-reminder.enabled", havingValue = "true", matchIfMissing = true)
class MeetingReminderScheduler {

    private static final Logger log = LoggerFactory.getLogger(MeetingReminderScheduler.class);

    private final MeetingReminderService service;

    MeetingReminderScheduler(MeetingReminderService service) {
        this.service = service;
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

    @Scheduled(cron = "0 0 4 * * *")
    void cleanUp() {
        service.cleanUp();
    }
}
