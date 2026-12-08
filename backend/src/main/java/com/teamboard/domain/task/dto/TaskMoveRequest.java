package com.teamboard.domain.task.dto;

import com.teamboard.domain.task.TaskStatus;

import jakarta.validation.constraints.NotNull;

/** 칸반 이동: 상태와 정렬 순서만 바꿉니다. */
public record TaskMoveRequest(@NotNull Long version, @NotNull TaskStatus status, Double sortOrder) {
}
