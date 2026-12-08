package com.teamboard.domain.team;

import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;

/**
 * 팀 역할 확인. 팀 멤버가 아니면 404(TEAM_NOT_FOUND)로 팀의 존재를 숨기고,
 * 멤버지만 역할이 모자라면 403(FORBIDDEN)을 던집니다.
 */
@Component
@Transactional(readOnly = true)
public class TeamAccess {

    private final TeamMemberRepository teamMemberRepository;

    public TeamAccess(TeamMemberRepository teamMemberRepository) {
        this.teamMemberRepository = teamMemberRepository;
    }

    public Optional<TeamRole> findRole(Long teamId, Long userId) {
        return teamMemberRepository.findByTeamIdAndUserId(teamId, userId).map(TeamMember::getRole);
    }

    public TeamRole require(Long teamId, Long userId, TeamRole minRole) {
        TeamRole role = findRole(teamId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.TEAM_NOT_FOUND));
        if (!role.atLeast(minRole)) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        return role;
    }
}
