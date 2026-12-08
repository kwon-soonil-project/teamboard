package com.teamboard.domain.notification.reminder;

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

/** 회차별 30분 전 알림을 이미 보냈는지 기록. (meeting_id, occurrence_start_at) UNIQUE 로 중복 발송을 막습니다. */
@Entity
@Table(name = "meeting_reminder_logs")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class MeetingReminderLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "meeting_id", nullable = false)
    private Long meetingId;

    @Column(name = "occurrence_start_at", nullable = false)
    private LocalDateTime occurrenceStartAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    MeetingReminderLog(Long meetingId, LocalDateTime occurrenceStartAt) {
        this.meetingId = meetingId;
        this.occurrenceStartAt = occurrenceStartAt;
    }
}
