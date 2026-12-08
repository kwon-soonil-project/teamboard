package com.teamboard.domain.team;

import java.time.LocalDateTime;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class InvitationDtos {

    private InvitationDtos() {
    }

    /**
     * @param email         EMAIL 초대에서 필수
     * @param role          수락 시 받을 팀 역할 (MEMBER 기본, ADMIN은 팀 OWNER만 지정 가능)
     * @param expiresInDays 1~30일, 기본 7일
     * @param maxUses       LINK 초대 최대 사용 횟수, 비우면 무제한
     */
    public record CreateInvitationRequest(
            @NotNull InvitationType type,
            @Email @Size(max = 255) String email,
            TeamRole role,
            @Min(1) @Max(30) Integer expiresInDays,
            @Min(1) @Max(1000) Integer maxUses) {
    }

    /** @param invitePath 프론트 초대 수락 화면 경로 (/invite/{token}) */
    public record InvitationResponse(Long id, Long teamId, InvitationType type, String email, TeamRole role,
            String token, String invitePath, Integer maxUses, int usedCount, InvitationStatus status,
            LocalDateTime expiresAt, Long invitedBy, LocalDateTime createdAt) {

        public static InvitationResponse of(TeamInvitation i) {
            return new InvitationResponse(i.getId(), i.getTeamId(), i.getType(), i.getEmail(), i.getRole(),
                    i.getToken(), "/invite/" + i.getToken(), i.getMaxUses(), i.getUsedCount(), i.getStatus(),
                    i.getExpiresAt(), i.getInvitedBy(), i.getCreatedAt());
        }
    }

    /** 초대 수락 화면에 보여 줄 정보. usable=false면 만료·취소·사용 완료된 초대입니다. */
    public record InvitationPreview(Long teamId, String teamName, TeamRole role, InvitationType type,
            String inviterName, boolean usable, boolean alreadyMember, LocalDateTime expiresAt) {
    }

    /** 내 이메일로 온 대기 중 초대 (알림함·홈 화면용). */
    public record MyInvitation(String token, Long teamId, String teamName, TeamRole role, String inviterName,
            LocalDateTime expiresAt) {
    }

    public record AcceptResponse(Long teamId, TeamRole role) {
    }
}
