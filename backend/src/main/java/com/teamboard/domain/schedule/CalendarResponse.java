package com.teamboard.domain.schedule;

import java.time.LocalDate;
import java.util.List;

import com.teamboard.domain.milestone.dto.MilestoneResponse;
import com.teamboard.domain.task.dto.TaskResponse;

/**
 * 기간 안의 일정(캘린더·간트용). 회의(meetings)는 회의 일정 기능이 이 응답에 필드를 더합니다.
 */
public record CalendarResponse(LocalDate from, LocalDate to, List<TaskResponse> tasks,
        List<MilestoneResponse> milestones) {
}
