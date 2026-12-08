package com.teamboard.domain.team;

import java.time.LocalDateTime;

import com.teamboard.global.entity.BaseTimeEntity;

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

@Getter
@Entity
@Table(name = "team_invitations")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TeamInvitation extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "team_id", nullable = false)
    private Long teamId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private InvitationType type;

    @Column(length = 255)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TeamRole role;

    @Column(nullable = false, length = 64, unique = true)
    private String token;

    @Column(name = "max_uses")
    private Integer maxUses;

    @Column(name = "used_count", nullable = false)
    private int usedCount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InvitationStatus status;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "invited_by", nullable = false)
    private Long invitedBy;

    private TeamInvitation(Long teamId, InvitationType type, String email, TeamRole role, String token,
            Integer maxUses, LocalDateTime expiresAt, Long invitedBy) {
        this.teamId = teamId;
        this.type = type;
        this.email = email;
        this.role = role;
        this.token = token;
        this.maxUses = maxUses;
        this.usedCount = 0;
        this.status = InvitationStatus.PENDING;
        this.expiresAt = expiresAt;
        this.invitedBy = invitedBy;
    }

    public static TeamInvitation email(Long teamId, String email, TeamRole role, String token,
            LocalDateTime expiresAt, Long invitedBy) {
        return new TeamInvitation(teamId, InvitationType.EMAIL, email, role, token, 1, expiresAt, invitedBy);
    }

    public static TeamInvitation link(Long teamId, TeamRole role, String token, Integer maxUses,
            LocalDateTime expiresAt, Long invitedBy) {
        return new TeamInvitation(teamId, InvitationType.LINK, null, role, token, maxUses, expiresAt, invitedBy);
    }

    /** 지금 수락할 수 있는지. 기한이 지났으면 상태를 EXPIRED로 바꿉니다. */
    public boolean isUsable(LocalDateTime now) {
        if (status == InvitationStatus.PENDING && !now.isBefore(expiresAt)) {
            status = InvitationStatus.EXPIRED;
        }
        return status == InvitationStatus.PENDING;
    }

    /** 한 번 사용. 이메일 초대이거나 최대 사용 횟수에 닿으면 ACCEPTED로 닫습니다. */
    public void use() {
        usedCount++;
        if (maxUses != null && usedCount >= maxUses) {
            status = InvitationStatus.ACCEPTED;
        }
    }

    public void revoke() {
        if (status == InvitationStatus.PENDING) {
            status = InvitationStatus.REVOKED;
        }
    }
}
