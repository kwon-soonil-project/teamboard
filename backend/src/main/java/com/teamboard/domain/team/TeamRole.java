package com.teamboard.domain.team;

/** 팀 역할. 뒤로 갈수록 권한이 큽니다. */
public enum TeamRole {
    MEMBER, ADMIN, OWNER;

    public boolean atLeast(TeamRole other) {
        return this.ordinal() >= other.ordinal();
    }
}
