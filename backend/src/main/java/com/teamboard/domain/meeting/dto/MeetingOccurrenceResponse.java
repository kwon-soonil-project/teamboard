package com.teamboard.domain.meeting.dto;

import java.time.LocalDateTime;

import com.teamboard.domain.meeting.AttendeeResponse;
import com.teamboard.domain.meeting.MeetingOccurrence;

/**
 * 캘린더·목록용 회차 한 개.
 *
 * @param originalStartAt 회차 구분 값. 이 회차만 바꾸거나 취소할 때 occurrence 파라미터로 보냅니다.
 * @param myResponse      내가 참석자가 아니면 null
 */
public record MeetingOccurrenceResponse(
        Long meetingId,
        Long projectId,
        LocalDateTime originalStartAt,
        LocalDateTime startAt,
        LocalDateTime endAt,
        String title,
        String location,
        String meetingUrl,
        boolean recurring,
        boolean modified,
        boolean cancelled,
        Long minutesDocumentId,
        AttendeeResponse myResponse,
        Long version) {

    public static MeetingOccurrenceResponse of(MeetingOccurrence o, long me) {
        var m = o.meeting();
        return new MeetingOccurrenceResponse(m.getId(), m.getProjectId(), o.originalStartAt(), o.startAt(),
                o.endAt(), o.title(), o.location(), o.meetingUrl(), m.isRecurring(), o.modified(), o.cancelled(),
                m.getMinutesDocumentId(), m.attendee(me).map(a -> a.getResponse()).orElse(null), m.getVersion());
    }
}
