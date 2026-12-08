package com.teamboard.domain.project;

/** 프로젝트 역할. 뒤로 갈수록 권한이 큽니다. */
public enum ProjectRole {
    VIEWER, EDITOR, MANAGER;

    public boolean atLeast(ProjectRole other) {
        return this.ordinal() >= other.ordinal();
    }
}
