package com.teamboard.domain.activity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 프로젝트 활동 한 줄: 누가(actor) 언제(occurredAt) 무엇을(action, target) 했는지.
 * 대상이 지워져도 기록은 남도록 대상 제목을 그때 값으로 같이 저장합니다.
 */
@Entity
@Table(name = "activity_logs")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ActivityLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    /** 시스템이 한 일이면 null */
    @Column(name = "actor_id")
    private Long actorId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private ActivityAction action;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 20)
    private ActivityTargetType targetType;

    @Column(name = "target_id")
    private Long targetId;

    @Column(name = "target_title", length = 255)
    private String targetTitle;

    /** 바뀐 값(작업 상태, 역할, 회차 등). 없으면 null */
    @Column(length = 255)
    private String detail;

    @Column(name = "occurred_at", nullable = false)
    private LocalDateTime occurredAt;

    public ActivityLog(Long projectId, Long actorId, ActivityAction action, Long targetId, String targetTitle,
            String detail, LocalDateTime occurredAt) {
        this.projectId = projectId;
        this.actorId = actorId;
        this.action = action;
        this.targetType = action.targetType();
        this.targetId = targetId;
        this.targetTitle = truncate(targetTitle);
        this.detail = truncate(detail);
        this.occurredAt = occurredAt;
    }

    private static String truncate(String s) {
        return s == null || s.length() <= 255 ? s : s.substring(0, 254) + "…";
    }
}
