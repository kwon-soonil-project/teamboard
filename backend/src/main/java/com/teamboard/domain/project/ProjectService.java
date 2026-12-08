package com.teamboard.domain.project;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.teamboard.domain.activity.ActivityAction;
import com.teamboard.domain.activity.ActivityLogService;
import com.teamboard.domain.project.ProjectDtos.CreateProjectRequest;
import com.teamboard.domain.project.ProjectDtos.ManagerlessProject;
import com.teamboard.domain.project.ProjectDtos.ProjectResponse;
import com.teamboard.domain.project.ProjectDtos.UpdateProjectRequest;
import com.teamboard.domain.project.permission.ProjectAccess;
import com.teamboard.domain.team.TeamAccess;
import com.teamboard.domain.team.TeamRole;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;

/**
 * 프로젝트 CRUD. 권한 확인은 컨트롤러의 &#64;PreAuthorize("&#64;perm...")가 먼저 하고,
 * 여기서는 응답에 넣을 내 역할만 다시 읽습니다.
 */
@Service
@Transactional
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final ProjectAccess projectAccess;
    private final TeamAccess teamAccess;
    private final ActivityLogService activityLog;

    public ProjectService(ProjectRepository projectRepository, ProjectMemberRepository projectMemberRepository,
            ProjectAccess projectAccess, TeamAccess teamAccess, ActivityLogService activityLog) {
        this.projectRepository = projectRepository;
        this.projectMemberRepository = projectMemberRepository;
        this.projectAccess = projectAccess;
        this.teamAccess = teamAccess;
        this.activityLog = activityLog;
    }

    /** 프로젝트를 만들고 만든 사람을 MANAGER로 넣습니다. (팀 OWNER·ADMIN만 호출) */
    public ProjectResponse create(Long teamId, Long userId, CreateProjectRequest request) {
        validatePeriod(request.startDate(), request.endDate());
        Project project = projectRepository.save(new Project(teamId, request.name().strip(), request.description(),
                request.startDate(), request.endDate(), userId));
        projectMemberRepository.save(new ProjectMember(project.getId(), userId, ProjectRole.MANAGER));
        activityLog.record(project.getId(), userId, ActivityAction.PROJECT_CREATED, project.getId(), project.getName(),
                null);
        return ProjectResponse.of(project, ProjectRole.MANAGER);
    }

    /** 팀의 프로젝트 중 내가 멤버인 것만. */
    @Transactional(readOnly = true)
    public List<ProjectResponse> listInTeam(Long teamId, Long userId) {
        List<Project> projects = projectRepository.findAllInTeamForMember(teamId, userId);
        Map<Long, ProjectRole> roles = projectMemberRepository
                .findAllByUserIdAndProjectIdIn(userId, projects.stream().map(Project::getId).toList()).stream()
                .collect(Collectors.toMap(ProjectMember::getProjectId, ProjectMember::getRole));
        return projects.stream().map(p -> ProjectResponse.of(p, roles.get(p.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public ProjectResponse get(Long projectId, Long userId) {
        ProjectRole role = projectAccess.require(projectId, userId, ProjectRole.VIEWER);
        return ProjectResponse.of(load(projectId), role);
    }

    public ProjectResponse update(Long projectId, Long userId, UpdateProjectRequest request) {
        ProjectRole role = projectAccess.require(projectId, userId, ProjectRole.MANAGER);
        Project project = load(projectId);
        if (request.name() != null) {
            project.rename(request.name().strip());
        }
        if (request.description() != null) {
            project.changeDescription(request.description());
        }
        if (request.status() != null) {
            project.changeStatus(request.status());
        }
        if (Boolean.TRUE.equals(request.clearPeriod())) {
            project.changePeriod(null, null);
        } else if (request.startDate() != null || request.endDate() != null) {
            var start = request.startDate() != null ? request.startDate() : project.getStartDate();
            var end = request.endDate() != null ? request.endDate() : project.getEndDate();
            validatePeriod(start, end);
            project.changePeriod(start, end);
        }
        activityLog.record(projectId, userId, ActivityAction.PROJECT_UPDATED, projectId, project.getName(), null);
        return ProjectResponse.of(project, role);
    }

    /** 프로젝트 삭제. 하위 자원은 DB의 ON DELETE CASCADE로 함께 지워집니다. */
    public void delete(Long projectId, Long userId) {
        projectAccess.require(projectId, userId, ProjectRole.MANAGER);
        projectRepository.deleteById(projectId);
    }

    /** MANAGER가 없는 프로젝트 목록. 팀 OWNER가 새 MANAGER를 지정할 수 있게 보여 줍니다. */
    @Transactional(readOnly = true)
    public List<ManagerlessProject> managerless(Long teamId, Long userId) {
        teamAccess.require(teamId, userId, TeamRole.OWNER);
        return projectRepository.findAllByTeamId(teamId).stream()
                .filter(p -> projectMemberRepository.countByProjectIdAndRole(p.getId(), ProjectRole.MANAGER) == 0)
                .map(p -> new ManagerlessProject(p.getId(), p.getName()))
                .toList();
    }

    private Project load(Long projectId) {
        return projectRepository.findById(projectId)
                .orElseThrow(() -> new ApiException(ErrorCode.PROJECT_NOT_FOUND));
    }

    private static void validatePeriod(java.time.LocalDate start, java.time.LocalDate end) {
        if (start != null && end != null && end.isBefore(start)) {
            throw new ApiException(ErrorCode.INVALID_INPUT, "종료일은 시작일보다 빠를 수 없습니다.");
        }
    }
}
