package com.teamboard.domain.agent;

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

import com.teamboard.global.entity.BaseTimeEntity;

/**
 * AI 에이전트 팀원. 계정 자체는 {@code users}(account_type = AGENT) 행이고, 여기에는 소속 팀과 상태를 둡니다.
 * 팀 역할은 항상 MEMBER, 프로젝트 역할은 EDITOR·VIEWER 만 받을 수 있습니다.
 */
@Getter
@Entity
@Table(name = "agents")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Agent extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Column(name = "team_id", nullable = false)
    private Long teamId;

    @Column(length = 300)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AgentStatus status;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    public Agent(Long userId, Long teamId, String description, Long createdBy) {
        this.userId = userId;
        this.teamId = teamId;
        this.description = description;
        this.createdBy = createdBy;
        this.status = AgentStatus.ACTIVE;
    }

    public boolean isActive() {
        return status == AgentStatus.ACTIVE;
    }

    public void updateDescription(String description) {
        this.description = description == null || description.isBlank() ? null : description.strip();
    }

    public void changeStatus(AgentStatus status) {
        this.status = status;
    }
}
