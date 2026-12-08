package com.teamboard.domain.task.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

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
        Long createdBy,
        Long version,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {

    /** directory에 없는 담당자는 이름 없이 id만 담습니다. */
    public static TaskResponse from(Task t, Map<Long, AssigneeSummary> directory) {
        List<Long> ids = List.copyOf(t.assigneeIds());
        List<AssigneeSummary> assignees = ids.stream()
                .map(id -> directory.getOrDefault(id, new AssigneeSummary(id, null, null)))
                .toList();
        return new TaskResponse(t.getId(), t.getProjectId(), t.getMilestoneId(), t.getParentId(), t.getTitle(),
                t.getDescription(), t.getStatus(), t.getPriority(), t.getStartDate(), t.getDueDate(),
                t.getProgress(), t.getSortOrder(), ids, assignees, t.getCreatedBy(), t.getVersion(),
                t.getCreatedAt(), t.getUpdatedAt());
    }
}
