package com.teamboard.domain.meeting.dto;

import com.teamboard.domain.meeting.AttendeeResponse;

import jakarta.validation.constraints.NotNull;

/** 내 참석 응답: ACCEPTED(참석) / DECLINED(불참) / TENTATIVE(미정) */
public record MeetingRespondRequest(@NotNull AttendeeResponse response) {
}
