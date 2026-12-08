package com.teamboard.domain.notification.reminder;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 작업 마감 하루 전 알림을 보낸 기록. (task_id, due_date) UNIQUE. 마감일을 바꾸면 새 마감일로 다시 알립니다. */
@Entity
@Table(name = "task_due_reminder_logs")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class TaskDueReminderLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "task_id", nullable = false)
    private Long taskId;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    TaskDueReminderLog(Long taskId, LocalDate dueDate) {
        this.taskId = taskId;
        this.dueDate = dueDate;
    }
}
