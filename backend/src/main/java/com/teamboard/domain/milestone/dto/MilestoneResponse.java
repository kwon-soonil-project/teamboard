package com.teamboard.domain.milestone.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.teamboard.domain.milestone.Milestone;
import com.teamboard.domain.milestone.MilestoneStatus;

/** 마일스톤 + 진행률(완료 작업 수 / 전체 작업 수). */
public record MilestoneResponse(
        Long id,
        Long projectId,
        String name,
        String description,
        LocalDate dueDate,
        MilestoneStatus status,
        long taskCount,
        long doneTaskCount,
        int progress,
        Long createdBy,
        Long version,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {

    public static MilestoneResponse of(Milestone m, long total, long done) {
        int progress = total == 0 ? 0 : (int) Math.round(done * 100.0 / total);
        return new MilestoneResponse(m.getId(), m.getProjectId(), m.getName(), m.getDescription(), m.getDueDate(),
                m.getStatus(), total, done, progress, m.getCreatedBy(), m.getVersion(), m.getCreatedAt(),
                m.getUpdatedAt());
    }
}
