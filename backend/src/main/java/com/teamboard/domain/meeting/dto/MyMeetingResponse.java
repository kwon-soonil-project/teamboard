package com.teamboard.domain.meeting.dto;

/** 내 회의 목록 한 줄: 프로젝트 이름 + 회차. */
public record MyMeetingResponse(String projectName, MeetingOccurrenceResponse meeting) {
}
