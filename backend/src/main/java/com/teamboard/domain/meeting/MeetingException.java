package com.teamboard.domain.meeting;

import java.time.LocalDateTime;


import com.teamboard.global.entity.BaseTimeEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 반복 회의 중 한 회차만 바꾸거나 취소한 기록 (meeting_exceptions).
 * 값이 null 인 항목은 반복 회의의 값을 그대로 씁니다.
 */
@Entity
@Table(name = "meeting_exceptions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MeetingException extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "meeting_id")
    private Meeting meeting;

    @Column(nullable = false)
    private LocalDateTime originalStartAt;

    private LocalDateTime startAt;

    private LocalDateTime endAt;

    @Column(nullable = false)
    private boolean cancelled;

    @Column(length = 200)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String agenda;

    @Column(length = 200)
    private String location;

    @Column(length = 500)
    private String meetingUrl;

    /** 이 회차의 회의록 문서. null 이면 반복 회의(meetings)의 회의록을 따릅니다. */
    private Long minutesDocumentId;

    MeetingException(Meeting meeting, LocalDateTime originalStartAt) {
        this.meeting = meeting;
        this.originalStartAt = originalStartAt;
    }

    void linkMinutes(Long documentId) {
        this.minutesDocumentId = documentId;
    }

    /** 시간·내용을 바꾸거나 취소했는지 (회의록 연결만 있는 경우는 false). */
    public boolean hasOverrides() {
        return cancelled || startAt != null || endAt != null || title != null || agenda != null
                || location != null || meetingUrl != null;
    }

    void cancel() {
        this.cancelled = true;
    }

    void override(String title, String agenda, String location, String meetingUrl,
                  LocalDateTime startAt, LocalDateTime endAt) {
        if (title != null) {
            this.title = title;
        }
        if (agenda != null) {
            this.agenda = agenda;
        }
        if (location != null) {
            this.location = location;
        }
        if (meetingUrl != null) {
            this.meetingUrl = meetingUrl;
        }
        if (startAt != null) {
            this.startAt = startAt;
        }
        if (endAt != null) {
            this.endAt = endAt;
        }
    }

    MeetingException copyTo(Meeting target) {
        MeetingException copy = new MeetingException(target, originalStartAt);
        copy.cancelled = cancelled;
        copy.title = title;
        copy.agenda = agenda;
        copy.location = location;
        copy.meetingUrl = meetingUrl;
        copy.startAt = startAt;
        copy.endAt = endAt;
        copy.minutesDocumentId = minutesDocumentId;
        return copy;
    }
}
