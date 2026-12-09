package com.teamboard.domain.task;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.data.domain.Sort;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.teamboard.domain.activity.ActivityAction;
import com.teamboard.domain.activity.ActivityLogService;
import com.teamboard.domain.document.DocumentRepository;
import com.teamboard.domain.label.LabelDto;
import com.teamboard.domain.label.LabelRepository;
import com.teamboard.domain.milestone.MilestoneRepository;
import com.teamboard.domain.notification.NotificationRequest;
import com.teamboard.domain.notification.NotificationService;
import com.teamboard.domain.notification.NotificationType;
import com.teamboard.domain.project.ProjectRole;
import com.teamboard.domain.project.permission.ProjectAccess;
import com.teamboard.domain.task.dto.AssigneeSummary;
import com.teamboard.domain.task.dto.LinkedDocument;
import com.teamboard.domain.task.dto.TaskRefs;
import com.teamboard.domain.task.dto.TaskCreateRequest;
import com.teamboard.domain.task.dto.TaskMoveRequest;
import com.teamboard.domain.task.dto.TaskResponse;
import com.teamboard.domain.task.dto.TaskSearchCondition;
import com.teamboard.domain.task.dto.TaskUpdateRequest;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;
import com.teamboard.global.realtime.ProjectEventPublisher;
import com.teamboard.global.realtime.ProjectEventTypes;

import lombok.RequiredArgsConstructor;

/**
 * 작업 생성·조회·수정·삭제.
 * <p>
 * 권한: 열람 VIEWER, 생성·수정 EDITOR, 삭제는 본인이 만든 작업이면 EDITOR, 아니면 MANAGER.
 * 변경은 {@link ProjectEventPublisher}로 커밋 뒤 프로젝트 구독자에게 알립니다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TaskService {

    private final TaskRepository taskRepository;
    private final MilestoneRepository milestoneRepository;
    private final ProjectAccess projectAccess;
    private final ProjectEventPublisher eventPublisher;
    private final NotificationService notificationService;
    private final AssigneeDirectory assigneeDirectory;
    private final ActivityLogService activityLog;
    private final LabelRepository labelRepository;
    private final DocumentRepository documentRepository;

    public List<TaskResponse> list(Long projectId, Long userId, TaskSearchCondition condition) {
        projectAccess.require(projectId, userId, ProjectRole.VIEWER);
        return toResponses(taskRepository
                .findAll(TaskSpecs.search(projectId, condition), Sort.by("sortOrder", "id"))
                .stream().distinct().toList());
    }

    public TaskResponse get(Long projectId, Long userId, Long taskId) {
        projectAccess.require(projectId, userId, ProjectRole.VIEWER);
        return toResponse(load(projectId, taskId));
    }

    /** 나에게 배정된 끝나지 않은 작업(내가 아직 멤버인 프로젝트만). */
    public List<TaskResponse> myOpenTasks(Long userId) {
        return toResponses(taskRepository.findOpenTasksAssignedTo(userId).stream()
                .filter(t -> projectAccess.findRole(t.getProjectId(), userId).isPresent())
                .toList());
    }

    @Transactional
    public TaskResponse create(Long projectId, Long userId, TaskCreateRequest req) {
        projectAccess.require(projectId, userId, ProjectRole.EDITOR);
        if (req.parentId() != null) {
            Task parent = taskRepository.findByIdAndProjectId(req.parentId(), projectId)
                    .orElseThrow(() -> invalid("parentId", "상위 작업을 찾을 수 없습니다."));
            if (parent.getParentId() != null) {
                throw invalid("parentId", "하위 작업 아래에는 작업을 만들 수 없습니다.");
            }
        }
        checkMilestone(projectId, req.milestoneId());
        checkDates(req.startDate(), req.dueDate());

        Task task = new Task(projectId, req.parentId(), req.title().strip(), userId);
        task.changeDescription(req.description());
        task.changeMilestone(req.milestoneId());
        if (req.priority() != null) {
            task.changePriority(req.priority());
        }
        task.changeSchedule(req.startDate(), req.dueDate());
        if (req.progress() != null) {
            task.changeProgress(req.progress());
        }
        if (req.status() != null) {
            task.changeStatus(req.status());
        }
        task.changeSortOrder(req.sortOrder() != null ? req.sortOrder() : taskRepository.maxSortOrder(projectId) + 1);
        Set<Long> added = Set.of();
        if (req.assigneeIds() != null) {
            checkAssignees(projectId, req.assigneeIds());
            added = task.replaceAssignees(req.assigneeIds());
        }
        if (req.labelIds() != null) {
            checkLabels(projectId, req.labelIds());
            task.replaceLabels(req.labelIds());
        }
        if (req.documentIds() != null) {
            checkDocuments(projectId, req.documentIds());
            task.replaceDocuments(req.documentIds());
        }
        if (req.predecessorIds() != null) {
            // 새 작업은 아직 누구의 선행 작업도 아니라 순환이 생길 수 없습니다.
            checkPredecessors(projectId, null, req.predecessorIds());
            task.replacePredecessors(req.predecessorIds());
        }
        taskRepository.saveAndFlush(task);

        TaskResponse res = toResponse(task);
        eventPublisher.publish(projectId, ProjectEventTypes.TASK_CREATED, task.getId(), task.getVersion(), userId, res);
        activityLog.record(projectId, userId, ActivityAction.TASK_CREATED, task.getId(), task.getTitle(), null);
        notifyAssigned(task, added, userId);
        return res;
    }

    @Transactional
    public TaskResponse update(Long projectId, Long userId, Long taskId, TaskUpdateRequest req) {
        projectAccess.require(projectId, userId, ProjectRole.EDITOR);
        Task task = load(projectId, taskId);
        checkVersion(task, req.getVersion());
        TaskStatus beforeStatus = task.getStatus();

        if (req.getTitle() != null) {
            task.changeTitle(req.getTitle().strip());
        }
        if (req.getDescription() != null) {
            task.changeDescription(req.getDescription().orElse(null));
        }
        if (req.getMilestoneId() != null) {
            Long milestoneId = req.getMilestoneId().orElse(null);
            checkMilestone(projectId, milestoneId);
            task.changeMilestone(milestoneId);
        }
        if (req.getStartDate() != null || req.getDueDate() != null) {
            var start = req.getStartDate() != null ? req.getStartDate().orElse(null) : task.getStartDate();
            var due = req.getDueDate() != null ? req.getDueDate().orElse(null) : task.getDueDate();
            checkDates(start, due);
            task.changeSchedule(start, due);
        }
        if (req.getPriority() != null) {
            task.changePriority(req.getPriority());
        }
        if (req.getProgress() != null) {
            task.changeProgress(req.getProgress());
        }
        if (req.getStatus() != null) {
            task.changeStatus(req.getStatus());
        }
        if (req.getSortOrder() != null) {
            task.changeSortOrder(req.getSortOrder());
        }
        Set<Long> added = Set.of();
        if (req.getAssigneeIds() != null) {
            checkAssignees(projectId, req.getAssigneeIds());
            added = task.replaceAssignees(req.getAssigneeIds());
        }
        if (req.getLabelIds() != null) {
            checkLabels(projectId, req.getLabelIds());
            task.replaceLabels(req.getLabelIds());
        }
        if (req.getDocumentIds() != null) {
            checkDocuments(projectId, req.getDocumentIds());
            task.replaceDocuments(req.getDocumentIds());
        }
        if (req.getPredecessorIds() != null) {
            checkPredecessors(projectId, task.getId(), req.getPredecessorIds());
            task.replacePredecessors(req.getPredecessorIds());
        }
        flush(task);

        TaskResponse res = toResponse(task);
        eventPublisher.publish(projectId, ProjectEventTypes.TASK_UPDATED, task.getId(), task.getVersion(), userId, res);
        recordStatusOr(task, beforeStatus, userId, ActivityAction.TASK_UPDATED);
        notifyAssigned(task, added, userId);
        notifyStatusChanged(task, beforeStatus, userId, added);
        return res;
    }

    @Transactional
    public TaskResponse move(Long projectId, Long userId, Long taskId, TaskMoveRequest req) {
        projectAccess.require(projectId, userId, ProjectRole.EDITOR);
        Task task = load(projectId, taskId);
        checkVersion(task, req.version());
        TaskStatus beforeStatus = task.getStatus();
        task.changeStatus(req.status());
        if (req.sortOrder() != null) {
            task.changeSortOrder(req.sortOrder());
        }
        flush(task);

        TaskResponse res = toResponse(task);
        eventPublisher.publish(projectId, ProjectEventTypes.TASK_MOVED, task.getId(), task.getVersion(), userId, res);
        recordStatusOr(task, beforeStatus, userId, null); // 같은 칸 안 순서 바꾸기는 기록하지 않습니다
        notifyStatusChanged(task, beforeStatus, userId, Set.of());
        return res;
    }

    @Transactional
    public void delete(Long projectId, Long userId, Long taskId) {
        ProjectRole role = projectAccess.require(projectId, userId, ProjectRole.EDITOR);
        Task task = load(projectId, taskId);
        if (role != ProjectRole.MANAGER && !task.getCreatedBy().equals(userId)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "본인이 만든 작업만 삭제할 수 있습니다.");
        }
        List<Long> deletedIds = new ArrayList<>();
        List<Task> children = taskRepository.findAllByParentId(task.getId());
        children.sort(Comparator.comparing(Task::getId));
        children.forEach(c -> deletedIds.add(c.getId()));
        deletedIds.addFirst(task.getId());
        taskRepository.deleteAll(children);
        taskRepository.delete(task);
        taskRepository.flush();

        eventPublisher.publish(projectId, ProjectEventTypes.TASK_DELETED, task.getId(), null, userId,
                Map.of("deletedIds", deletedIds));
        activityLog.record(projectId, userId, ActivityAction.TASK_DELETED, task.getId(), task.getTitle(), null);
    }

    /** 상태가 바뀌었으면 TASK_STATUS_CHANGED, 아니면 otherwise(null 이면 기록 안 함). */
    private void recordStatusOr(Task task, TaskStatus beforeStatus, Long userId, ActivityAction otherwise) {
        if (task.getStatus() != beforeStatus) {
            activityLog.record(task.getProjectId(), userId, ActivityAction.TASK_STATUS_CHANGED, task.getId(),
                    task.getTitle(), task.getStatus().name());
        } else if (otherwise != null) {
            activityLog.record(task.getProjectId(), userId, otherwise, task.getId(), task.getTitle(), null);
        }
    }

    private TaskResponse toResponse(Task task) {
        return toResponses(List.of(task)).getFirst();
    }

    /** 담당자 이름·라벨·연결 문서를 한 번에 조회해 채웁니다. */
    private List<TaskResponse> toResponses(List<Task> tasks) {
        Set<Long> userIds = new LinkedHashSet<>();
        Set<Long> labelIds = new LinkedHashSet<>();
        Set<Long> documentIds = new LinkedHashSet<>();
        tasks.forEach(t -> {
            userIds.addAll(t.assigneeIds());
            labelIds.addAll(t.getLabelIds());
            documentIds.addAll(t.getDocumentIds());
        });
        Map<Long, AssigneeSummary> users = userIds.isEmpty() ? Map.of() : assigneeDirectory.find(userIds);
        Map<Long, LabelDto.Response> labels = new java.util.HashMap<>();
        if (!labelIds.isEmpty()) {
            labelRepository.findAllById(labelIds).forEach(l -> labels.put(l.getId(), LabelDto.Response.from(l)));
        }
        Map<Long, LinkedDocument> documents = new java.util.HashMap<>();
        if (!documentIds.isEmpty()) {
            documentRepository.findAllById(documentIds).forEach(d -> {
                if (!d.isDeleted()) {
                    documents.put(d.getId(), new LinkedDocument(d.getId(), d.getTitle()));
                }
            });
        }
        TaskRefs refs = new TaskRefs(users, labels, documents);
        return tasks.stream().map(t -> TaskResponse.from(t, refs)).toList();
    }

    private void checkLabels(Long projectId, List<Long> ids) {
        Set<Long> unique = new LinkedHashSet<>(ids);
        if (unique.contains(null) || labelRepository.findAllByProjectIdAndIdIn(projectId, unique).size() != unique.size()) {
            throw invalid("labelIds", "이 프로젝트의 라벨만 붙일 수 있습니다.");
        }
    }

    private void checkDocuments(Long projectId, List<Long> ids) {
        for (Long id : new LinkedHashSet<>(ids)) {
            if (id == null || documentRepository.findByIdAndProjectIdAndDeletedAtIsNull(id, projectId).isEmpty()) {
                throw invalid("documentIds", "이 프로젝트의 문서만 연결할 수 있습니다.");
            }
        }
    }

    /**
     * 선행 작업 검사: 같은 프로젝트 작업이어야 하고, 자기 자신이나 순환(A→B→A)은 안 됩니다.
     * taskId 가 null 이면 새 작업입니다.
     */
    private void checkPredecessors(Long projectId, Long taskId, List<Long> ids) {
        Set<Long> unique = new LinkedHashSet<>(ids);
        if (unique.contains(null)) {
            throw invalid("predecessorIds", "선행 작업을 찾을 수 없습니다.");
        }
        if (taskId != null && unique.contains(taskId)) {
            throw invalid("predecessorIds", "자기 자신을 선행 작업으로 지정할 수 없습니다.");
        }
        if (!unique.isEmpty() && taskRepository.findAllById(unique).stream()
                .filter(t -> t.getProjectId().equals(projectId)).count() != unique.size()) {
            throw invalid("predecessorIds", "같은 프로젝트의 작업만 선행 작업으로 지정할 수 있습니다.");
        }
        if (taskId == null || unique.isEmpty()) {
            return;
        }
        // 선행 작업들에서 거슬러 올라가다 이 작업에 닿으면 순환입니다. (이 작업 자신의 기존 선행 관계는 무시)
        Map<Long, List<Long>> preds = new java.util.HashMap<>();
        for (var e : taskRepository.findDependencyEdges(projectId)) {
            if (!e.getTaskId().equals(taskId)) {
                preds.computeIfAbsent(e.getTaskId(), k -> new ArrayList<>()).add(e.getPredecessorId());
            }
        }
        java.util.ArrayDeque<Long> stack = new java.util.ArrayDeque<>(unique);
        Set<Long> seen = new java.util.HashSet<>(unique);
        while (!stack.isEmpty()) {
            Long current = stack.pop();
            if (current.equals(taskId)) {
                throw invalid("predecessorIds", "선후 관계가 순환하게 됩니다. 이 작업 뒤에 오는 작업은 선행 작업이 될 수 없습니다.");
            }
            for (Long p : preds.getOrDefault(current, List.of())) {
                if (seen.add(p)) {
                    stack.push(p);
                }
            }
        }
    }

    private Task load(Long projectId, Long taskId) {
        return taskRepository.findByIdAndProjectId(taskId, projectId)
                .orElseThrow(() -> new ApiException(ErrorCode.TASK_NOT_FOUND, "작업을 찾을 수 없습니다."));
    }

    private void checkVersion(Task task, Long version) {
        if (!task.getVersion().equals(version)) {
            throw conflict(task);
        }
    }

    private void flush(Task task) {
        try {
            taskRepository.saveAndFlush(task);
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new ApiException(ErrorCode.TASK_CONFLICT, "다른 사람이 먼저 작업을 수정했습니다. 최신 내용을 확인해 주세요.");
        }
    }

    private ApiException conflict(Task current) {
        return new ApiException(ErrorCode.TASK_CONFLICT, "다른 사람이 먼저 작업을 수정했습니다. 최신 내용을 확인해 주세요.",
                Map.of("current", toResponse(current)));
    }

    private void checkMilestone(Long projectId, Long milestoneId) {
        if (milestoneId != null && !milestoneRepository.existsByIdAndProjectId(milestoneId, projectId)) {
            throw invalid("milestoneId", "마일스톤을 찾을 수 없습니다.");
        }
    }

    private void checkDates(java.time.LocalDate start, java.time.LocalDate due) {
        if (start != null && due != null && start.isAfter(due)) {
            throw invalid("dueDate", "마감일은 시작일보다 빠를 수 없습니다.");
        }
    }

    private void checkAssignees(Long projectId, List<Long> userIds) {
        for (Long id : new LinkedHashSet<>(userIds)) {
            if (id == null || projectAccess.findRole(projectId, id).isEmpty()) {
                throw invalid("assigneeIds", "담당자는 프로젝트 멤버만 지정할 수 있습니다.");
            }
        }
    }

    private void notifyAssigned(Task task, Set<Long> added, Long actorId) {
        if (added.isEmpty()) {
            return;
        }
        notificationService.send(new NotificationRequest(added, NotificationType.TASK_ASSIGNED, task.getProjectId(),
                "TASK", task.getId(), "'" + task.getTitle() + "' 작업의 담당자가 되었습니다.", actorId));
    }

    private static final Map<TaskStatus, String> STATUS_LABEL = Map.of(TaskStatus.TODO, "'할 일'로",
            TaskStatus.IN_PROGRESS, "'진행 중'으로", TaskStatus.REVIEW, "'검토'로", TaskStatus.DONE, "'완료'로");

    /** 내가 담당한 작업의 상태를 다른 사람이 바꾸면 알립니다. (방금 담당자가 된 사람은 배정 알림만) */
    private void notifyStatusChanged(Task task, TaskStatus beforeStatus, Long actorId, Set<Long> justAssigned) {
        if (task.getStatus() == beforeStatus) {
            return;
        }
        Set<Long> recipients = new LinkedHashSet<>(task.assigneeIds());
        recipients.removeAll(justAssigned);
        recipients.remove(actorId);
        if (recipients.isEmpty()) {
            return;
        }
        notificationService.send(new NotificationRequest(recipients, NotificationType.TASK_STATUS_CHANGED,
                task.getProjectId(), "TASK", task.getId(),
                "'%s' 작업 상태가 %s 바뀌었습니다.".formatted(task.getTitle(), STATUS_LABEL.get(task.getStatus())),
                actorId));
    }

    private static ApiException invalid(String field, String message) {
        return new ApiException(ErrorCode.INVALID_INPUT, message, Map.of("field", field));
    }
}
