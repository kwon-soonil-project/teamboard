package com.teamboard.domain.project;

/**
 * [임시] 팀·프로젝트·권한 PR이 합쳐지면 그쪽 정의로 대체됩니다.
 */
public enum ProjectRole {
    VIEWER, EDITOR, MANAGER;

    public boolean atLeast(ProjectRole other) {
        return this.ordinal() >= other.ordinal();
    }
}
