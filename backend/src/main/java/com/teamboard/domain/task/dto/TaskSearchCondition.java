package com.teamboard.domain.task.dto;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;

import com.teamboard.domain.task.TaskStatus;

/**
 * 작업 목록 필터. from·to를 주면 그 기간과 일정이 겹치는 작업만 돌려줍니다.
 * labelId는 그 라벨이 붙은 작업, documentId는 그 문서에 연결된 작업입니다.
 */
public record TaskSearchCondition(
        TaskStatus status,
        Long assigneeId,
        Long milestoneId,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        Long labelId,
        Long documentId) {

    public TaskSearchCondition(TaskStatus status, Long assigneeId, Long milestoneId, LocalDate from, LocalDate to) {
        this(status, assigneeId, milestoneId, from, to, null, null);
    }
}
