package com.teamboard.domain.notification.reminder;

import java.time.LocalDateTime;
import java.util.Collection;

/** 곧 시작하는 회의 한 회차. 반복 회의는 회차마다 startAt 이 다릅니다. */
public record UpcomingMeeting(
        Long meetingId,
        Long projectId,
        String title,
        LocalDateTime startAt,
        Collection<Long> attendeeUserIds) {
}
