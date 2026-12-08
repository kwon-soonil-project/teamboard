package com.teamboard.domain.meeting;

import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

/** 회의 참석자와 응답. 반복 회의는 반복 전체에 한 번 답합니다. */
@Entity
@Table(name = "meeting_attendees")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MeetingAttendee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "meeting_id")
    private Meeting meeting;

    @Column(nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AttendeeResponse response = AttendeeResponse.PENDING;

    private LocalDateTime respondedAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    MeetingAttendee(Meeting meeting, Long userId) {
        this.meeting = meeting;
        this.userId = userId;
    }

    void respond(AttendeeResponse response) {
        this.response = response;
        this.respondedAt = response == AttendeeResponse.PENDING ? null : LocalDateTime.now();
    }

    void resetResponse() {
        this.response = AttendeeResponse.PENDING;
        this.respondedAt = null;
    }

    void copyResponseFrom(MeetingAttendee other) {
        this.response = other.response;
        this.respondedAt = other.respondedAt;
    }
}
