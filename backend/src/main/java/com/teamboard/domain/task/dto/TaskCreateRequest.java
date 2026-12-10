package com.teamboard.domain.task.dto;

import java.time.LocalDate;
import java.util.List;

import com.teamboard.domain.task.TaskPriority;
import com.teamboard.domain.task.TaskStatus;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TaskCreateRequest(
        @NotBlank @Size(max = 200) String title,
        String description,
        Long milestoneId,
        Long parentId,
        TaskStatus status,
        TaskPriority priority,
        LocalDate startDate,
        LocalDate dueDate,
        @Min(0) @Max(100) Integer progress,
        Double sortOrder,
        @Size(max = 50) List<Long> assigneeIds,
        @Size(max = 20) List<Long> labelIds,
        @Size(max = 50) List<Long> documentIds,
        @Size(max = 50) List<Long> predecessorIds) {
}
