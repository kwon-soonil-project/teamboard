package com.teamboard.domain.task.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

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
        Long createdBy,
        Long version,
        Instant createdAt,
        Instant updatedAt) {

    public static TaskResponse from(Task t) {
        return new TaskResponse(t.getId(), t.getProjectId(), t.getMilestoneId(), t.getParentId(), t.getTitle(),
                t.getDescription(), t.getStatus(), t.getPriority(), t.getStartDate(), t.getDueDate(),
                t.getProgress(), t.getSortOrder(), List.copyOf(t.assigneeIds()), t.getCreatedBy(), t.getVersion(),
                t.getCreatedAt(), t.getUpdatedAt());
    }
}
