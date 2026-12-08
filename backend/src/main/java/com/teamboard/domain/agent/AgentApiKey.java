package com.teamboard.domain.agent;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import com.teamboard.global.entity.BaseTimeEntity;

/** 에이전트 API 키. 원문은 발급 응답에서 한 번만 보여 주고, 여기에는 SHA-256 해시만 둡니다. */
@Getter
@Entity
@Table(name = "agent_api_keys")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AgentApiKey extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "agent_id", nullable = false)
    private Long agentId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, unique = true, length = 8, columnDefinition = "CHAR(8)")
    private String prefix;

    @Column(name = "key_hash", nullable = false, unique = true, length = 64, columnDefinition = "CHAR(64)")
    private String keyHash;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "last_used_at")
    private LocalDateTime lastUsedAt;

    @Column(name = "revoked_at")
    private LocalDateTime revokedAt;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    public AgentApiKey(Long agentId, String name, String prefix, String keyHash, LocalDateTime expiresAt,
            Long createdBy) {
        this.agentId = agentId;
        this.name = name;
        this.prefix = prefix;
        this.keyHash = keyHash;
        this.expiresAt = expiresAt;
        this.createdBy = createdBy;
    }

    public boolean isUsable(LocalDateTime now) {
        return revokedAt == null && (expiresAt == null || expiresAt.isAfter(now));
    }

    public void revoke(LocalDateTime now) {
        if (revokedAt == null) {
            revokedAt = now;
        }
    }
}
