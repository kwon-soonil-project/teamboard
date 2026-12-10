package com.teamboard.domain.task.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.teamboard.domain.label.LabelDto;
import com.teamboard.domain.task.Task;
import com.teamboard.domain.task.TaskPriority;
import com.teamboard.domain.task.TaskStatus;

public record TaskResponse(
        Long id,
        Long projectId,
        Long milestoneId,
        Long parentId,
        String title,
        String description,
        TaskStatus status,
        TaskPriority priority,
        LocalDate startDate,
        LocalDate dueDate,
        int progress,
        double sortOrder,
        List<Long> assigneeIds,
        List<AssigneeSummary> assignees,
        List<LabelDto.Response> labels,
        List<LinkedDocument> documents,
        List<Long> predecessorIds,
        Long createdBy,
        Long version,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {

    /** 이름을 못 찾은 담당자는 id만 담고, 없어진 라벨·휴지통 문서는 뺍니다. */
    public static TaskResponse from(Task t, TaskRefs refs) {
        Map<Long, AssigneeSummary> directory = refs.users();
        List<Long> ids = List.copyOf(t.assigneeIds());
        List<AssigneeSummary> assignees = ids.stream()
                .map(id -> directory.getOrDefault(id, new AssigneeSummary(id, null, null)))
                .toList();
        List<LabelDto.Response> labels = t.getLabelIds().stream()
                .map(refs.labels()::get).filter(java.util.Objects::nonNull)
                .sorted(java.util.Comparator.comparing(LabelDto.Response::name)).toList();
        List<LinkedDocument> documents = t.getDocumentIds().stream()
                .map(refs.documents()::get).filter(java.util.Objects::nonNull).toList();
        return new TaskResponse(t.getId(), t.getProjectId(), t.getMilestoneId(), t.getParentId(), t.getTitle(),
                t.getDescription(), t.getStatus(), t.getPriority(), t.getStartDate(), t.getDueDate(),
                t.getProgress(), t.getSortOrder(), ids, assignees, labels, documents,
                t.getPredecessorIds().stream().sorted().toList(), t.getCreatedBy(), t.getVersion(),
                t.getCreatedAt(), t.getUpdatedAt());
    }
}
