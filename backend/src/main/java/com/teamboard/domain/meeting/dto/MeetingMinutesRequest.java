package com.teamboard.domain.meeting.dto;

/** 회의록 문서 연결. documentId 가 null 이면 연결을 풉니다. */
public record MeetingMinutesRequest(Long documentId) {
}
