package com.teamboard.domain.project;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.teamboard.domain.activity.ActivityAction;
import com.teamboard.domain.activity.ActivityLogService;
import com.teamboard.domain.project.ProjectDtos.CreateProjectRequest;
import com.teamboard.domain.project.ProjectDtos.ManagerlessProject;
import com.teamboard.domain.project.ProjectDtos.ProjectResponse;
import com.teamboard.domain.project.ProjectDtos.TrashedProject;
import com.teamboard.domain.project.ProjectDtos.UpdateProjectRequest;
import com.teamboard.domain.project.permission.ProjectAccess;
import com.teamboard.domain.team.TeamAccess;
import com.teamboard.domain.team.TeamRole;
import com.teamboard.domain.team.UserLookup;
import com.teamboard.domain.team.UserLookup.UserSummary;
import com.teamboard.global.realtime.ProjectEventPublisher;
import com.teamboard.global.realtime.ProjectEventTypes;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;

/**
 * 프로젝트 CRUD. 권한 확인은 컨트롤러의 &#64;PreAuthorize("&#64;perm...")가 먼저 하고,
 * 여기서는 응답에 넣을 내 역할만 다시 읽습니다.
 */
@Service
@Transactional
public class ProjectService {

    /** 휴지통에 들어간 프로젝트는 이 기간이 지나면 자동으로 영구 삭제됩니다. */
    public static final Duration TRASH_RETENTION = Duration.ofDays(30);

    private static final Logger log = LoggerFactory.getLogger(ProjectService.class);

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final ProjectAccess projectAccess;
    private final TeamAccess teamAccess;
    private final ActivityLogService activityLog;
    private final UserLookup userLookup;
    private final ProjectEventPublisher projectEvents;

    public ProjectService(ProjectRepository projectRepository, ProjectMemberRepository projectMemberRepository,
            ProjectAccess projectAccess, TeamAccess teamAccess, ActivityLogService activityLog,
            UserLookup userLookup, ProjectEventPublisher projectEvents) {
        this.projectRepository = projectRepository;
        this.projectMemberRepository = projectMemberRepository;
        this.projectAccess = projectAccess;
        this.teamAccess = teamAccess;
        this.activityLog = activityLog;
        this.userLookup = userLookup;
        this.projectEvents = projectEvents;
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

    /** 팀의 프로젝트 중 내가 멤버인 것만. archived=true면 보관된 것만, 아니면 보관된 것은 뺍니다. */
    @Transactional(readOnly = true)
    public List<ProjectResponse> listInTeam(Long teamId, Long userId, boolean archived) {
        List<Project> projects = projectRepository.findAllInTeamForMember(teamId, userId).stream()
                .filter(p -> p.isArchived() == archived)
                .toList();
        Map<Long, ProjectRole> roles = projectMemberRepository
                .findAllByUserIdAndProjectIdIn(userId, projects.stream().map(Project::getId).toList()).stream()
                .collect(Collectors.toMap(ProjectMember::getProjectId, ProjectMember::getRole));
        return projects.stream().map(p -> ProjectResponse.of(p, roles.get(p.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public ProjectResponse get(Long projectId, Long userId) {
        projectAccess.require(projectId, userId, ProjectRole.VIEWER);
        return ProjectResponse.of(load(projectId), memberRole(projectId, userId));
    }

    /** 정보 수정 (MANAGER). 보관된 프로젝트는 먼저 보관을 풀어야 합니다. status=ARCHIVED면 보관입니다. */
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
        publishUpdated(project, userId);
        return ProjectResponse.of(project, role);
    }

    /** 보관: 읽기 전용으로 바꾸고 팀 홈 목록에서 숨깁니다. (MANAGER) */
    public ProjectResponse archive(Long projectId, Long userId) {
        projectAccess.requireManagerEvenIfArchived(projectId, userId);
        Project project = load(projectId);
        project.archive();
        activityLog.record(projectId, userId, ActivityAction.PROJECT_UPDATED, projectId, project.getName(), "보관");
        publishUpdated(project, userId);
        return ProjectResponse.of(project, ProjectRole.MANAGER);
    }

    /** 보관 해제: 보관 전 상태로 돌아갑니다. (MANAGER) */
    public ProjectResponse unarchive(Long projectId, Long userId) {
        projectAccess.requireManagerEvenIfArchived(projectId, userId);
        Project project = load(projectId);
        project.unarchive();
        activityLog.record(projectId, userId, ActivityAction.PROJECT_UPDATED, projectId, project.getName(),
                "보관 해제");
        publishUpdated(project, userId);
        return ProjectResponse.of(project, ProjectRole.MANAGER);
    }

    /** 휴지통으로 보내기 (MANAGER, 보관된 프로젝트도 가능). 30일 안에 복구할 수 있습니다. */
    public void delete(Long projectId, Long userId) {
        projectAccess.requireManagerEvenIfArchived(projectId, userId);
        Project project = load(projectId);
        project.moveToTrash(userId, LocalDateTime.now());
        projectEvents.publish(projectId, ProjectEventTypes.PROJECT_DELETED, projectId, null, userId, null);
    }

    /** 팀 휴지통. 팀 OWNER는 모두, 그 밖에는 내가 MANAGER였던 프로젝트만 봅니다. */
    @Transactional(readOnly = true)
    public List<TrashedProject> trash(Long teamId, Long userId) {
        TeamRole teamRole = teamAccess.require(teamId, userId, TeamRole.MEMBER);
        List<Project> projects = projectRepository.findAllByTeamIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(teamId)
                .stream()
                .filter(p -> teamRole == TeamRole.OWNER || memberRole(p.getId(), userId) == ProjectRole.MANAGER)
                .toList();
        Map<Long, UserSummary> users = userLookup.findAll(projects.stream().map(Project::getDeletedBy)
                .filter(java.util.Objects::nonNull).toList());
        return projects.stream().map(p -> new TrashedProject(p.getId(), p.getName(), p.getDeletedAt(),
                p.getDeletedBy(), users.containsKey(p.getDeletedBy()) ? users.get(p.getDeletedBy()).name() : null,
                p.getDeletedAt().plus(TRASH_RETENTION))).toList();
    }

    /** 휴지통에서 복구. 그 프로젝트의 MANAGER 또는 팀 OWNER. */
    public ProjectResponse restore(Long projectId, Long userId) {
        Project project = loadTrashed(projectId, userId);
        project.restoreFromTrash();
        activityLog.record(projectId, userId, ActivityAction.PROJECT_UPDATED, projectId, project.getName(), "복구");
        return ProjectResponse.of(project, memberRole(projectId, userId));
    }

    /** 영구 삭제. 휴지통에 있어야 하고, 프로젝트 이름을 똑같이 입력해야 합니다. 되돌릴 수 없습니다. */
    public void purge(Long projectId, Long userId, String confirmName) {
        Project project = loadTrashed(projectId, userId);
        if (confirmName == null || !confirmName.strip().equals(project.getName())) {
            throw new ApiException(ErrorCode.PROJECT_NAME_MISMATCH);
        }
        projectRepository.delete(project);
    }

    /** 매일 새벽, 휴지통에서 30일이 지난 프로젝트를 영구 삭제합니다. */
    @Scheduled(cron = "${teamboard.project.trash-purge-cron:0 30 4 * * *}")
    public void purgeExpired() {
        List<Project> expired = projectRepository.findAllByDeletedAtBefore(LocalDateTime.now().minus(TRASH_RETENTION));
        if (!expired.isEmpty()) {
            log.info("휴지통 보관 기간이 지난 프로젝트 {}개를 영구 삭제합니다: {}", expired.size(),
                    expired.stream().map(Project::getId).toList());
            projectRepository.deleteAll(expired);
        }
    }

    /** 휴지통에 있는 프로젝트를 읽고, 복구·영구 삭제 권한(그 프로젝트 MANAGER 또는 팀 OWNER)을 확인합니다. */
    private Project loadTrashed(Long projectId, Long userId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ApiException(ErrorCode.PROJECT_NOT_FOUND));
        TeamRole teamRole = teamAccess.findRole(project.getTeamId(), userId).orElse(null);
        boolean manager = memberRole(projectId, userId) == ProjectRole.MANAGER;
        if (teamRole == null || !(manager || teamRole == TeamRole.OWNER)) {
            throw new ApiException(ErrorCode.PROJECT_NOT_FOUND);
        }
        if (!project.isTrashed()) {
            throw new ApiException(ErrorCode.PROJECT_NOT_IN_TRASH);
        }
        return project;
    }

    private ProjectRole memberRole(Long projectId, Long userId) {
        return projectMemberRepository.findRole(projectId, userId).orElse(null);
    }

    private void publishUpdated(Project project, Long userId) {
        projectEvents.publish(project.getId(), ProjectEventTypes.PROJECT_UPDATED, project.getId(), null, userId,
                ProjectResponse.of(project, null));
    }

    /** MANAGER가 없는 프로젝트 목록. 팀 OWNER가 새 MANAGER를 지정할 수 있게 보여 줍니다. */
    @Transactional(readOnly = true)
    public List<ManagerlessProject> managerless(Long teamId, Long userId) {
        teamAccess.require(teamId, userId, TeamRole.OWNER);
        return projectRepository.findAllByTeamIdAndDeletedAtIsNull(teamId).stream()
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
