package com.teamboard.domain.milestone;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.teamboard.domain.activity.ActivityAction;
import com.teamboard.domain.activity.ActivityLogService;
import com.teamboard.domain.milestone.dto.MilestoneCreateRequest;
import com.teamboard.domain.milestone.dto.MilestoneResponse;
import com.teamboard.domain.milestone.dto.MilestoneUpdateRequest;
import com.teamboard.domain.project.ProjectRole;
import com.teamboard.domain.project.permission.ProjectAccess;
import com.teamboard.domain.task.TaskRepository;
import com.teamboard.domain.task.TaskRepository.MilestoneTaskCount;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;
import com.teamboard.global.realtime.ProjectEventPublisher;
import com.teamboard.global.realtime.ProjectEventTypes;

import lombok.RequiredArgsConstructor;

/** 마일스톤. 열람 VIEWER, 생성·수정 EDITOR, 삭제 MANAGER(소속 작업은 남기고 마일스톤만 떼어 냄). */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MilestoneService {

    private final MilestoneRepository milestoneRepository;
    private final TaskRepository taskRepository;
    private final ProjectAccess projectAccess;
    private final ProjectEventPublisher eventPublisher;
    private final ActivityLogService activityLog;

    public List<MilestoneResponse> list(Long projectId, Long userId) {
        projectAccess.require(projectId, userId, ProjectRole.VIEWER);
        return withProgress(projectId, milestoneRepository.findAllByProject(projectId));
    }

    public List<MilestoneResponse> withProgress(Long projectId, List<Milestone> milestones) {
        if (milestones.isEmpty()) {
            return List.of();
        }
        Map<Long, MilestoneTaskCount> counts = taskRepository
                .countByMilestones(projectId, milestones.stream().map(Milestone::getId).toList()).stream()
                .collect(Collectors.toMap(MilestoneTaskCount::getMilestoneId, Function.identity()));
        return milestones.stream().map(m -> {
            MilestoneTaskCount c = counts.get(m.getId());
            return c == null ? MilestoneResponse.of(m, 0, 0) : MilestoneResponse.of(m, c.getTotal(), c.getDone());
        }).toList();
    }

    @Transactional
    public MilestoneResponse create(Long projectId, Long userId, MilestoneCreateRequest req) {
        projectAccess.require(projectId, userId, ProjectRole.EDITOR);
        Milestone m = milestoneRepository.saveAndFlush(
                new Milestone(projectId, req.name().strip(), req.description(), req.dueDate(), userId));
        MilestoneResponse res = MilestoneResponse.of(m, 0, 0);
        eventPublisher.publish(projectId, ProjectEventTypes.MILESTONE_CREATED, m.getId(), m.getVersion(), userId, res);
        activityLog.record(projectId, userId, ActivityAction.MILESTONE_CREATED, m.getId(), m.getName(), null);
        return res;
    }

    @Transactional
    public MilestoneResponse update(Long projectId, Long userId, Long milestoneId, MilestoneUpdateRequest req) {
        projectAccess.require(projectId, userId, ProjectRole.EDITOR);
        Milestone m = load(projectId, milestoneId);
        if (!m.getVersion().equals(req.getVersion())) {
            throw new ApiException(ErrorCode.MILESTONE_CONFLICT, "다른 사람이 먼저 마일스톤을 수정했습니다.",
                    Map.of("current", withProgress(projectId, List.of(m)).getFirst()));
        }
        if (req.getName() != null) {
            m.rename(req.getName().strip());
        }
        if (req.getDescription() != null) {
            m.changeDescription(req.getDescription().orElse(null));
        }
        if (req.getDueDate() != null) {
            m.changeDueDate(req.getDueDate().orElse(null));
        }
        if (req.getStatus() != null) {
            m.changeStatus(req.getStatus());
        }
        try {
            milestoneRepository.saveAndFlush(m);
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new ApiException(ErrorCode.MILESTONE_CONFLICT, "다른 사람이 먼저 마일스톤을 수정했습니다.");
        }
        MilestoneResponse res = withProgress(projectId, List.of(m)).getFirst();
        eventPublisher.publish(projectId, ProjectEventTypes.MILESTONE_UPDATED, m.getId(), m.getVersion(), userId, res);
        activityLog.record(projectId, userId, ActivityAction.MILESTONE_UPDATED, m.getId(), m.getName(), null);
        return res;
    }

    @Transactional
    public void delete(Long projectId, Long userId, Long milestoneId) {
        projectAccess.require(projectId, userId, ProjectRole.MANAGER);
        Milestone m = load(projectId, milestoneId);
        taskRepository.detachMilestone(m.getId());
        milestoneRepository.delete(m);
        milestoneRepository.flush();
        eventPublisher.publish(projectId, ProjectEventTypes.MILESTONE_DELETED, milestoneId, null, userId,
                Map.of("deletedIds", List.of(milestoneId)));
        activityLog.record(projectId, userId, ActivityAction.MILESTONE_DELETED, milestoneId, m.getName(), null);
    }

    private Milestone load(Long projectId, Long milestoneId) {
        return milestoneRepository.findByIdAndProjectId(milestoneId, projectId)
                .orElseThrow(() -> new ApiException(ErrorCode.MILESTONE_NOT_FOUND, "마일스톤을 찾을 수 없습니다."));
    }
}
