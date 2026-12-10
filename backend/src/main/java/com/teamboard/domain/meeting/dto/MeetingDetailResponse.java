package com.teamboard.domain.meeting.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.teamboard.domain.meeting.AttendeeResponse;
import com.teamboard.domain.meeting.Meeting;
import com.teamboard.domain.meeting.MeetingAttendee;
import com.teamboard.domain.meeting.MeetingException;
import com.teamboard.domain.meeting.MeetingOccurrence;

/**
 * 회의 상세. 반복 회의면 반복 전체 정보 + (occurrence 를 지정했으면) 그 회차의 실제 값.
 */
public record MeetingDetailResponse(
        Long id,
        Long projectId,
        String title,
        String agenda,
        String location,
        String meetingUrl,
        LocalDateTime startAt,
        LocalDateTime endAt,
        RecurrenceDto recurrence,
        Long minutesDocumentId,
        Long createdBy,
        Long version,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<Attendee> attendees,
        List<Exception> exceptions,
        Occurrence occurrence) {

    public record Attendee(Long userId, AttendeeResponse response, LocalDateTime respondedAt) {
        static Attendee of(MeetingAttendee a) {
            return new Attendee(a.getUserId(), a.getResponse(), a.getRespondedAt());
        }
    }

    /** 이 회차만 바뀐 기록. null 인 값은 반복 회의의 값을 따릅니다. */
    public record Exception(LocalDateTime originalStartAt, LocalDateTime startAt, LocalDateTime endAt,
                            boolean cancelled, String title, String agenda, String location, String meetingUrl,
                            Long minutesDocumentId) {
        static Exception of(MeetingException e) {
            return new Exception(e.getOriginalStartAt(), e.getStartAt(), e.getEndAt(), e.isCancelled(),
                    e.getTitle(), e.getAgenda(), e.getLocation(), e.getMeetingUrl(), e.getMinutesDocumentId());
        }
    }

    /** 지정한 회차의 실제 값 (예외 적용 후). */
    public record Occurrence(LocalDateTime originalStartAt, LocalDateTime startAt, LocalDateTime endAt,
                             String title, String agenda, String location, String meetingUrl,
                             boolean cancelled, boolean modified, Long minutesDocumentId) {
        static Occurrence of(MeetingOccurrence o) {
            return new Occurrence(o.originalStartAt(), o.startAt(), o.endAt(), o.title(), o.agenda(),
                    o.location(), o.meetingUrl(), o.cancelled(), o.modified(), o.minutesDocumentId());
        }
    }

    public static MeetingDetailResponse of(Meeting m, MeetingOccurrence occurrence) {
        return new MeetingDetailResponse(m.getId(), m.getProjectId(), m.getTitle(), m.getAgenda(), m.getLocation(),
                m.getMeetingUrl(), m.getStartAt(), m.getEndAt(), RecurrenceDto.from(m), m.getMinutesDocumentId(),
                m.getCreatedBy(), m.getVersion(), m.getCreatedAt(), m.getUpdatedAt(),
                m.getAttendees().stream().map(Attendee::of).toList(),
                m.sortedExceptions().stream().map(Exception::of).toList(),
                occurrence == null ? null : Occurrence.of(occurrence));
    }
}
