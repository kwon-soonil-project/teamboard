package com.teamboard.domain.activity;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.teamboard.domain.project.Project;
import com.teamboard.domain.project.ProjectRepository;
import com.teamboard.domain.project.ProjectRole;
import com.teamboard.domain.project.permission.ProjectAccess;
import com.teamboard.domain.team.UserLookup;
import com.teamboard.domain.team.UserLookup.UserSummary;
import com.teamboard.global.realtime.ProjectEventPublisher;
import com.teamboard.global.realtime.ProjectEventTypes;

/**
 * 프로젝트 활동 기록.
 * <p>
 * 각 기능의 서비스가 변경을 저장한 <b>같은 트랜잭션 안에서</b> {@link #record} 를 부르면, 변경이 롤백될 때 기록도 함께
 * 롤백되고, 커밋되면 프로젝트 토픽으로 ACTIVITY_CREATED 이벤트가 나갑니다.
 *
 * <pre>{@code
 * activityLog.record(projectId, userId, ActivityAction.TASK_CREATED, task.getId(), task.getTitle(), null);
 * }</pre>
 */
@Service
public class ActivityLogService {

    /** 같은 사람이 같은 대상에 이 시간 안에 다시 한 merge 활동은 한 줄로 합칩니다. */
    public static final Duration MERGE_WINDOW = Duration.ofMinutes(10);
    static final int MAX_PAGE_SIZE = 100;

    private final ActivityLogRepository repository;
    private final ProjectAccess projectAccess;
    private final ProjectRepository projects;
    private final UserLookup userLookup;
    private final ProjectEventPublisher events;

    public ActivityLogService(ActivityLogRepository repository, ProjectAccess projectAccess,
            ProjectRepository projects, UserLookup userLookup, ProjectEventPublisher events) {
        this.repository = repository;
        this.projectAccess = projectAccess;
        this.projects = projects;
        this.userLookup = userLookup;
        this.events = events;
    }

    /**
     * 활동 한 줄을 남깁니다.
     *
     * @param actorId 한 사람(에이전트 포함). 시스템이면 null
     * @param detail  바뀐 값(작업 상태 이름, 역할 이름, 회차 등). 없으면 null
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(Long projectId, Long actorId, ActivityAction action, Long targetId, String targetTitle,
            String detail) {
        LocalDateTime now = LocalDateTime.now();
        Long replacedId = null;
        if (action.merge() && actorId != null && targetId != null) {
            var previous = repository
                    .findFirstByProjectIdAndActorIdAndActionAndTargetIdAndOccurredAtAfterOrderByIdDesc(
                            projectId, actorId, action, targetId, now.minus(MERGE_WINDOW));
            if (previous.isPresent()) {
                replacedId = previous.get().getId();
                repository.delete(previous.get());
            }
        }
        ActivityLog saved = repository.save(new ActivityLog(projectId, actorId, action, targetId, targetTitle,
                detail, now));
        ActivityResponse res = toResponses(List.of(saved), null, replacedId).getFirst();
        events.publish(projectId, ProjectEventTypes.ACTIVITY_CREATED, saved.getId(), null, actorId, res);
    }

    /** 프로젝트 활동, 최신순. before 는 이전 페이지의 nextCursor. */
    @Transactional(readOnly = true)
    public ActivityResponse.Page list(Long projectId, Long userId, Long before, int size,
            ActivityTargetType targetType, Long targetId, Long actorId) {
        projectAccess.require(projectId, userId, ProjectRole.VIEWER);
        int limit = Math.clamp(size, 1, MAX_PAGE_SIZE);
        List<ActivityLog> rows = repository.findPage(projectId, before, targetType, targetId, actorId,
                PageRequest.of(0, limit + 1));
        return page(rows, limit, null);
    }

    /** 내가 멤버인 모든 프로젝트의 활동, 최신순. 대시보드 "최근 활동"용. */
    @Transactional(readOnly = true)
    public ActivityResponse.Page listForMember(Long userId, Long before, int size) {
        int limit = Math.clamp(size, 1, MAX_PAGE_SIZE);
        List<ActivityLog> rows = repository.findPageForMember(userId, before, PageRequest.of(0, limit + 1));
        Map<Long, String> names = projects
                .findAllById(rows.stream().map(ActivityLog::getProjectId).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(Project::getId, Project::getName));
        return page(rows, limit, names);
    }

    private ActivityResponse.Page page(List<ActivityLog> rows, int limit, Map<Long, String> projectNames) {
        boolean more = rows.size() > limit;
        List<ActivityLog> shown = more ? rows.subList(0, limit) : rows;
        Long next = more ? shown.getLast().getId() : null;
        return new ActivityResponse.Page(toResponses(shown, projectNames, null), next);
    }

    private List<ActivityResponse> toResponses(Collection<ActivityLog> rows, Map<Long, String> projectNames,
            Long replacedId) {
        Map<Long, UserSummary> users = userLookup.findAll(
                rows.stream().map(ActivityLog::getActorId).filter(Objects::nonNull).distinct().toList());
        Function<ActivityLog, ActivityResponse> map = a -> {
            UserSummary u = a.getActorId() == null ? null : users.get(a.getActorId());
            ActivityResponse.Actor actor = a.getActorId() == null ? null
                    : new ActivityResponse.Actor(a.getActorId(), u == null ? null : u.name(),
                            u == null ? null : u.accountType());
            return new ActivityResponse(a.getId(), a.getProjectId(),
                    projectNames == null ? null : projectNames.get(a.getProjectId()), a.getAction(),
                    a.getTargetType(), a.getTargetId(), a.getTargetTitle(), a.getDetail(),
                    ActivitySummaries.of(a.getAction(), a.getDetail()), actor, a.getOccurredAt(), replacedId);
        };
        return rows.stream().map(map).toList();
    }
}
