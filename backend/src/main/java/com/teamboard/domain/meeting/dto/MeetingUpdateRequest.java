package com.teamboard.domain.meeting.dto;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 회의 수정 (PATCH). null 인 항목은 바꾸지 않습니다. version 은 필수(낙관적 락)입니다.
 * <ul>
 *   <li>scope=THIS: title, agenda, location, meetingUrl, startAt, endAt 만 바꿀 수 있습니다.</li>
 *   <li>scope=FOLLOWING: startAt/endAt 은 그 회차의 새 시각이고, 새 반복이 그 시각부터 시작합니다.</li>
 *   <li>scope=ALL: startAt/endAt 은 반복 전체의 첫 회차 시각입니다.</li>
 * </ul>
 *
 * @param removeRecurrence true 면 반복을 없애고 단일 회의로 만듭니다.
 * @param attendeeIds      보내면 참석자 목록을 이 값으로 바꿉니다 (남는 사람의 응답은 유지).
 */
public record MeetingUpdateRequest(
        @NotNull Long version,
        @Size(min = 1, max = 200) String title,
        @Size(max = 20000) String agenda,
        @Size(max = 200) String location,
        @Size(max = 500) String meetingUrl,
        LocalDateTime startAt,
        LocalDateTime endAt,
        @Valid RecurrenceDto recurrence,
        Boolean removeRecurrence,
        List<Long> attendeeIds) {

    public boolean hasDetailChange() {
        return title != null || agenda != null || location != null || meetingUrl != null;
    }

    public boolean touchesSeriesOnlyFields() {
        return recurrence != null || Boolean.TRUE.equals(removeRecurrence) || attendeeIds != null;
    }
}
