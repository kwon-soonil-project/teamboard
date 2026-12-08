package com.teamboard.domain.project.permission;

import java.time.LocalDateTime;

import com.teamboard.domain.project.ProjectRole;
import com.teamboard.domain.project.ProjectStatus;

/** 프로젝트 멤버 역할 + 권한에 영향을 주는 프로젝트 상태(보관·휴지통). */
public record Membership(ProjectRole role, ProjectStatus status, LocalDateTime deletedAt) {

    public boolean archived() {
        return status == ProjectStatus.ARCHIVED;
    }

    public boolean trashed() {
        return deletedAt != null;
    }

    /** 보관된 프로젝트에서는 누구든 VIEWER(읽기 전용)로 봅니다. */
    public ProjectRole effectiveRole() {
        return archived() ? ProjectRole.VIEWER : role;
    }
}
