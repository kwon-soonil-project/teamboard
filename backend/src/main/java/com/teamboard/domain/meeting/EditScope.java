package com.teamboard.domain.meeting;

/** 반복 회의를 바꾸거나 지울 때 범위. 단일 회의에서는 무시합니다. */
public enum EditScope {
    /** 이 회차만 (meeting_exceptions 에 기록) */
    THIS,
    /** 이 회차와 이후 회차 모두 (기존 반복을 이 회차 전날까지로 자르고 새 반복을 만듦) */
    FOLLOWING,
    /** 반복 전체 */
    ALL
}
