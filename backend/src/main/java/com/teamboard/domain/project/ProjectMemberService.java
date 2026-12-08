package com.teamboard.domain.project;

import java.util.List;
import java.util.Map;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.teamboard.domain.activity.ActivityAction;
import com.teamboard.domain.activity.ActivityLogService;
import com.teamboard.domain.project.ProjectDtos.ProjectMemberResponse;
import com.teamboard.domain.project.event.ProjectMemberChangedEvent;
import com.teamboard.domain.project.permission.ProjectAccess;
import com.teamboard.domain.team.TeamAccess;
import com.teamboard.domain.team.TeamMemberRemovedEvent;
import com.teamboard.domain.team.TeamRole;
import com.teamboard.domain.team.UserLookup;
import com.teamboard.domain.team.UserLookup.UserSummary;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;

/**
 * 프로젝트 멤버 추가·역할 변경·제외.
 * <ul>
 *   <li>프로젝트에 넣을 수 있는 사람은 같은 팀의 팀원뿐입니다.</li>
 *   <li>MANAGER가 한 명도 안 남게 되는 변경은 막습니다.</li>
 *   <li>MANAGER가 없는 프로젝트(담당자가 팀을 떠난 경우)는 팀 OWNER가 새 MANAGER를 지정할 수 있습니다.</li>
 * </ul>
 * 바뀔 때마다 {@link ProjectMemberChangedEvent}를 발행합니다.
 */
@Service
@Transactional
public class ProjectMemberService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final ProjectAccess projectAccess;
    private final TeamAccess teamAccess;
    private final UserLookup userLookup;
    private final ApplicationEventPublisher events;
    private final ActivityLogService activityLog;

    public ProjectMemberService(ProjectRepository projectRepository, ProjectMemberRepository projectMemberRepository,
            ProjectAccess projectAccess, TeamAccess teamAccess, UserLookup userLookup,
            ApplicationEventPublisher events, ActivityLogService activityLog) {
        this.projectRepository = projectRepository;
        this.projectMemberRepository = projectMemberRepository;
        this.projectAccess = projectAccess;
        this.teamAccess = teamAccess;
        this.userLookup = userLookup;
        this.events = events;
        this.activityLog = activityLog;
    }

    @Transactional(readOnly = true)
    public List<ProjectMemberResponse> members(Long projectId, Long userId) {
        projectAccess.require(projectId, userId, ProjectRole.VIEWER);
        List<ProjectMember> members = projectMemberRepository.findAllByProjectIdOrderById(projectId);
        Map<Long, UserSummary> users = userLookup.findAll(members.stream().map(ProjectMember::getUserId).toList());
        return members.stream().map(m -> {
            UserSummary u = users.get(m.getUserId());
            return new ProjectMemberResponse(m.getUserId(), u == null ? null : u.name(),
                    u == null ? null : u.email(), m.getRole(), m.getCreatedAt(),
                    u == null ? null : u.accountType());
        }).toList();
    }

    /** 팀원을 프로젝트에 넣거나 역할을 바꿉니다. */
    public void put(Long projectId, Long actorId, Long targetUserId, ProjectRole role) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ApiException(ErrorCode.PROJECT_NOT_FOUND));
        requireCanManageMembers(project, actorId, role);

        if (role == ProjectRole.MANAGER
                && userLookup.find(targetUserId).map(UserSummary::isAgent).orElse(false)) {
            throw new ApiException(ErrorCode.AGENT_ROLE_NOT_ALLOWED);
        }
        if (teamAccess.findRole(project.getTeamId(), targetUserId).isEmpty()) {
            throw new ApiException(ErrorCode.NOT_TEAM_MEMBER);
        }
        var existing = projectMemberRepository.findByProjectIdAndUserId(projectId, targetUserId);
        if (existing.isPresent()) {
            ProjectMember member = existing.get();
            if (member.getRole() == role) {
                return;
            }
            if (member.getRole() == ProjectRole.MANAGER) {
                requireAnotherManager(projectId);
            }
            member.changeRole(role);
        } else {
            projectMemberRepository.save(new ProjectMember(projectId, targetUserId, role));
        }
        recordMember(projectId, actorId, existing.isPresent() ? ActivityAction.MEMBER_ROLE_CHANGED
                : ActivityAction.MEMBER_ADDED, targetUserId, role.name());
        events.publishEvent(new ProjectMemberChangedEvent(projectId, targetUserId, role, actorId));
    }

    /** 프로젝트에서 제외. 본인이면 스스로 나가기입니다. */
    public void remove(Long projectId, Long actorId, Long targetUserId) {
        if (!actorId.equals(targetUserId)) {
            projectAccess.require(projectId, actorId, ProjectRole.MANAGER);
        }
        ProjectMember member = projectMemberRepository.findByProjectIdAndUserId(projectId, targetUserId)
                .orElseThrow(() -> new ApiException(actorId.equals(targetUserId)
                        ? ErrorCode.PROJECT_NOT_FOUND : ErrorCode.PROJECT_MEMBER_NOT_FOUND));
        if (member.getRole() == ProjectRole.MANAGER) {
            requireAnotherManager(projectId);
        }
        projectMemberRepository.delete(member);
        recordMember(projectId, actorId, actorId.equals(targetUserId) ? ActivityAction.MEMBER_LEFT
                : ActivityAction.MEMBER_REMOVED, targetUserId, null);
        events.publishEvent(new ProjectMemberChangedEvent(projectId, targetUserId, null, actorId));
    }

    /** 팀에서 빠진 사람은 그 팀의 모든 프로젝트에서도 뺍니다. (같은 트랜잭션) */
    @EventListener
    public void onTeamMemberRemoved(TeamMemberRemovedEvent event) {
        List<Long> projectIds = projectRepository.findAllByTeamId(event.teamId()).stream()
                .map(Project::getId).toList();
        for (ProjectMember member : projectMemberRepository.findAllByUserIdAndProjectIdIn(event.userId(),
                projectIds)) {
            projectMemberRepository.delete(member);
            recordMember(member.getProjectId(), event.actorId(), ActivityAction.MEMBER_REMOVED, event.userId(), null);
            events.publishEvent(new ProjectMemberChangedEvent(member.getProjectId(), event.userId(), null,
                    event.actorId()));
        }
    }

    private void requireCanManageMembers(Project project, Long actorId, ProjectRole newRole) {
        if (projectAccess.findRole(project.getId(), actorId).orElse(null) == ProjectRole.MANAGER) {
            return;
        }
        // MANAGER가 없는 프로젝트에서는 팀 OWNER가 새 MANAGER를 지정할 수 있습니다.
        boolean teamOwner = teamAccess.findRole(project.getTeamId(), actorId).orElse(null) == TeamRole.OWNER;
        boolean noManager = projectMemberRepository.countByProjectIdAndRole(project.getId(),
                ProjectRole.MANAGER) == 0;
        if (teamOwner && noManager && newRole == ProjectRole.MANAGER) {
            return;
        }
        // 일반 규칙과 같은 응답(404/403)을 주기 위해 다시 확인합니다.
        projectAccess.require(project.getId(), actorId, ProjectRole.MANAGER);
    }

    private void recordMember(Long projectId, Long actorId, ActivityAction action, Long userId, String detail) {
        String name = userLookup.find(userId).map(UserSummary::name).orElse(null);
        activityLog.record(projectId, actorId, action, userId, name, detail);
    }

    private void requireAnotherManager(Long projectId) {
        if (projectMemberRepository.countByProjectIdAndRole(projectId, ProjectRole.MANAGER) <= 1) {
            throw new ApiException(ErrorCode.LAST_PROJECT_MANAGER);
        }
    }
}
