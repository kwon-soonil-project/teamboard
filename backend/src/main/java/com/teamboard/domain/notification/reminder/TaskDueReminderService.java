package com.teamboard.domain.notification.reminder;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.teamboard.domain.notification.NotificationRequest;
import com.teamboard.domain.notification.NotificationService;
import com.teamboard.domain.notification.NotificationType;
import com.teamboard.domain.task.Task;
import com.teamboard.domain.task.TaskRepository;

/** 작업 마감 하루 전 알림(DUE_SOON). 내일 마감인 끝나지 않은 작업의 담당자에게 한 번 보냅니다. */
@Service
public class TaskDueReminderService {

    private final TaskRepository tasks;
    private final TaskDueReminderLogRepository logs;
    private final NotificationService notifications;
    private final Clock clock;

    public TaskDueReminderService(TaskRepository tasks, TaskDueReminderLogRepository logs,
            NotificationService notifications, ObjectProvider<Clock> clock) {
        this.tasks = tasks;
        this.logs = logs;
        this.notifications = notifications;
        this.clock = clock.getIfAvailable(Clock::systemDefaultZone);
    }

    /** 알림을 보낸 작업 수. */
    @Transactional
    public int sendDueTomorrow() {
        LocalDate tomorrow = LocalDate.now(clock).plusDays(1);
        int sent = 0;
        for (Task task : tasks.findOpenDueOn(tomorrow)) {
            if (task.assigneeIds().isEmpty() || logs.existsByTaskIdAndDueDate(task.getId(), tomorrow)) {
                continue;
            }
            logs.save(new TaskDueReminderLog(task.getId(), tomorrow));
            notifications.send(new NotificationRequest(task.assigneeIds(), NotificationType.DUE_SOON,
                    task.getProjectId(), "TASK", task.getId(),
                    "'%s' 작업 마감이 내일(%d/%d)입니다.".formatted(task.getTitle(), tomorrow.getMonthValue(),
                            tomorrow.getDayOfMonth()),
                    null));
            sent++;
        }
        return sent;
    }

    @Transactional
    public int cleanUp() {
        return logs.deleteOlderThan(LocalDate.now(clock).minusDays(7));
    }
}
