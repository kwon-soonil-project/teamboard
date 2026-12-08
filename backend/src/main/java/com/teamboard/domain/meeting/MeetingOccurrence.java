package com.teamboard.domain.meeting;

import java.time.LocalDateTime;

/**
 * 펼친 회의 한 회차 (예외 적용 후). 캘린더·목록·알림이 씁니다.
 *
 * @param originalStartAt 회차를 구분하는 원래 시작 시각. 회차를 바꾸거나 취소할 때 이 값을 보냅니다.
 * @param modified        이 회차만 바뀐 내용이 있는지
 */
public record MeetingOccurrence(
        Meeting meeting,
        LocalDateTime originalStartAt,
        LocalDateTime startAt,
        LocalDateTime endAt,
        String title,
        String agenda,
        String location,
        String meetingUrl,
        boolean cancelled,
        boolean modified) {

    static MeetingOccurrence of(Meeting meeting, LocalDateTime originalStartAt) {
        MeetingException ex = meeting.exceptionFor(originalStartAt).orElse(null);
        LocalDateTime defaultEnd = originalStartAt.plus(meeting.duration());
        if (ex == null) {
            return new MeetingOccurrence(meeting, originalStartAt, originalStartAt, defaultEnd,
                    meeting.getTitle(), meeting.getAgenda(), meeting.getLocation(), meeting.getMeetingUrl(),
                    false, false);
        }
        return new MeetingOccurrence(meeting, originalStartAt,
                ex.getStartAt() != null ? ex.getStartAt() : originalStartAt,
                ex.getEndAt() != null ? ex.getEndAt() : defaultEnd,
                ex.getTitle() != null ? ex.getTitle() : meeting.getTitle(),
                ex.getAgenda() != null ? ex.getAgenda() : meeting.getAgenda(),
                ex.getLocation() != null ? ex.getLocation() : meeting.getLocation(),
                ex.getMeetingUrl() != null ? ex.getMeetingUrl() : meeting.getMeetingUrl(),
                ex.isCancelled(), true);
    }

    boolean overlaps(LocalDateTime from, LocalDateTime to) {
        return startAt.isBefore(to) && endAt.isAfter(from);
    }
}
