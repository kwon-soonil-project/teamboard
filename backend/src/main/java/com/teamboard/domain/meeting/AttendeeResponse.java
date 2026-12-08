package com.teamboard.domain.meeting;

/** 참석 응답. 처음 초대되면 PENDING 이고, 참석자가 참석/불참/미정 중 하나로 답합니다. */
public enum AttendeeResponse {
    /** 아직 답하지 않음 */
    PENDING,
    /** 참석 */
    ACCEPTED,
    /** 불참 */
    DECLINED,
    /** 미정 */
    TENTATIVE
}
