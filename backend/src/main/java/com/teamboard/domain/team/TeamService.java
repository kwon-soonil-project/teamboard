package com.teamboard.domain.team;

import java.util.List;
import java.util.Map;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.teamboard.domain.team.TeamDtos.CreateTeamRequest;
import com.teamboard.domain.team.TeamDtos.TeamMemberResponse;
import com.teamboard.domain.team.TeamDtos.TeamResponse;
import com.teamboard.domain.team.TeamDtos.UpdateTeamRequest;
import com.teamboard.domain.team.UserLookup.UserSummary;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;

@Service
@Transactional
public class TeamService {

    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final TeamAccess teamAccess;
    private final UserLookup userLookup;
    private final ApplicationEventPublisher events;

    public TeamService(TeamRepository teamRepository, TeamMemberRepository teamMemberRepository,
            TeamAccess teamAccess, UserLookup userLookup, ApplicationEventPublisher events) {
        this.teamRepository = teamRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.teamAccess = teamAccess;
        this.userLookup = userLookup;
        this.events = events;
    }

    /** 팀을 만들고 만든 사람을 OWNER로 넣습니다. */
    public TeamResponse create(Long userId, CreateTeamRequest request) {
        Team team = teamRepository.save(new Team(request.name().strip(), request.description(), userId));
        teamMemberRepository.save(new TeamMember(team.getId(), userId, TeamRole.OWNER));
        return TeamResponse.of(team, TeamRole.OWNER);
    }

    @Transactional(readOnly = true)
    public List<TeamResponse> myTeams(Long userId) {
        Map<Long, TeamRole> roles = new java.util.HashMap<>();
        teamMemberRepository.findAllByUserId(userId).forEach(m -> roles.put(m.getTeamId(), m.getRole()));
        return teamRepository.findAllByMember(userId).stream()
                .map(t -> TeamResponse.of(t, roles.get(t.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public TeamResponse get(Long teamId, Long userId) {
        TeamRole role = teamAccess.require(teamId, userId, TeamRole.MEMBER);
        return TeamResponse.of(load(teamId), role);
    }

    public TeamResponse update(Long teamId, Long userId, UpdateTeamRequest request) {
        TeamRole role = teamAccess.require(teamId, userId, TeamRole.ADMIN);
        Team team = load(teamId);
        team.update(request.name() == null ? null : request.name().strip(), request.description());
        return TeamResponse.of(team, role);
    }

    /** 팀 삭제. 팀의 프로젝트와 그 하위 자원도 DB의 ON DELETE CASCADE로 함께 지워집니다. */
    public void delete(Long teamId, Long userId) {
        teamAccess.require(teamId, userId, TeamRole.OWNER);
        teamRepository.deleteById(teamId);
    }

    @Transactional(readOnly = true)
    public List<TeamMemberResponse> members(Long teamId, Long userId) {
        teamAccess.require(teamId, userId, TeamRole.MEMBER);
        List<TeamMember> members = teamMemberRepository.findAllByTeamIdOrderByJoinedAt(teamId);
        Map<Long, UserSummary> users = userLookup.findAll(members.stream().map(TeamMember::getUserId).toList());
        return members.stream().map(m -> {
            UserSummary u = users.get(m.getUserId());
            return new TeamMemberResponse(m.getUserId(), u == null ? null : u.name(), u == null ? null : u.email(),
                    m.getRole(), m.getJoinedAt(), u == null ? null : u.accountType());
        }).toList();
    }

    /**
     * 팀 역할 변경 (OWNER만). role을 OWNER로 주면 소유권 이전이며, 기존 OWNER는 ADMIN이 됩니다.
     */
    public void changeRole(Long teamId, Long actorId, Long targetUserId, TeamRole role) {
        teamAccess.require(teamId, actorId, TeamRole.OWNER);
        if (actorId.equals(targetUserId)) {
            throw new ApiException(ErrorCode.INVALID_INPUT, "자기 역할은 바꿀 수 없습니다. 소유권을 다른 팀원에게 넘겨 주세요.");
        }
        TeamMember target = teamMemberRepository.findByTeamIdAndUserId(teamId, targetUserId)
                .orElseThrow(() -> new ApiException(ErrorCode.TEAM_MEMBER_NOT_FOUND));
        if (role != TeamRole.MEMBER && userLookup.find(targetUserId).map(UserSummary::isAgent).orElse(false)) {
            throw new ApiException(ErrorCode.AGENT_ROLE_NOT_ALLOWED);
        }
        if (role == TeamRole.OWNER) {
            TeamMember owner = teamMemberRepository.findByTeamIdAndUserId(teamId, actorId).orElseThrow();
            owner.changeRole(TeamRole.ADMIN);
            load(teamId).changeOwner(targetUserId);
        }
        target.changeRole(role);
    }

    /**
     * 팀원 제거 또는 본인 탈퇴.
     * OWNER는 소유권을 넘기기 전에는 나갈 수 없고, ADMIN은 MEMBER만 제거할 수 있습니다.
     */
    public void removeMember(Long teamId, Long actorId, Long targetUserId) {
        TeamRole actorRole = teamAccess.require(teamId, actorId, TeamRole.MEMBER);
        TeamMember target = teamMemberRepository.findByTeamIdAndUserId(teamId, targetUserId)
                .orElseThrow(() -> new ApiException(ErrorCode.TEAM_MEMBER_NOT_FOUND));
        if (target.getRole() == TeamRole.OWNER) {
            throw new ApiException(ErrorCode.TEAM_OWNER_CANNOT_LEAVE);
        }
        boolean self = actorId.equals(targetUserId);
        if (!self) {
            boolean allowed = actorRole == TeamRole.OWNER
                    || (actorRole == TeamRole.ADMIN && target.getRole() == TeamRole.MEMBER);
            if (!allowed) {
                throw new ApiException(ErrorCode.FORBIDDEN);
            }
        }
        teamMemberRepository.delete(target);
        events.publishEvent(new TeamMemberRemovedEvent(teamId, targetUserId, actorId));
    }

    private Team load(Long teamId) {
        return teamRepository.findById(teamId).orElseThrow(() -> new ApiException(ErrorCode.TEAM_NOT_FOUND));
    }
}
