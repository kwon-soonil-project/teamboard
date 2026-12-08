package com.teamboard.domain.task.dto;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;

import com.teamboard.domain.task.TaskStatus;

/** 작업 목록 필터. from·to를 주면 그 기간과 일정이 겹치는 작업만 돌려줍니다. */
public record TaskSearchCondition(
        TaskStatus status,
        Long assigneeId,
        Long milestoneId,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
}
