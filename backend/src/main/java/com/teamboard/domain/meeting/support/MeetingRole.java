package com.teamboard.domain.meeting.support;

/**
 * 프로젝트 안 역할 (회의 기능에서 보는 값).
 * TODO(팀·프로젝트 PR 합친 뒤): com.teamboard.domain.project.ProjectRole 로 바꿉니다.
 */
public enum MeetingRole {
    VIEWER, EDITOR, MANAGER;

    public boolean atLeast(MeetingRole other) {
        return compareTo(other) >= 0;
    }
}
