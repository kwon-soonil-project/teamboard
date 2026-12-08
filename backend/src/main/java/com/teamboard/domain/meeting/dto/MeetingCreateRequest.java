package com.teamboard.domain.meeting.dto;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 회의 등록. 시각은 서버 시간대(Asia/Seoul) 기준 "2026-12-15T10:00:00" 형식입니다.
 * 반복 회의면 startAt/endAt 은 첫 회차입니다.
 */
public record MeetingCreateRequest(
        @NotBlank @Size(max = 200) String title,
        @Size(max = 20000) String agenda,
        @Size(max = 200) String location,
        @Size(max = 500) String meetingUrl,
        @NotNull LocalDateTime startAt,
        @NotNull LocalDateTime endAt,
        @Valid RecurrenceDto recurrence,
        List<Long> attendeeIds) {
}
