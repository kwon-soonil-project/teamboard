package com.teamboard.domain.meeting;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Component;

import com.teamboard.domain.notification.reminder.MeetingReminderSource;
import com.teamboard.domain.notification.reminder.UpcomingMeeting;

import lombok.RequiredArgsConstructor;

/** 회의 시작 30분 전 알림 스케줄러에 곧 시작하는 회차를 알려 줍니다. */
@Component
@RequiredArgsConstructor
public class MeetingReminders implements MeetingReminderSource {

    private final MeetingService meetingService;

    @Override
    public List<UpcomingMeeting> findStartingBetween(LocalDateTime fromExclusive, LocalDateTime toInclusive) {
        return meetingService.findStartingBetween(fromExclusive, toInclusive).stream()
                .map(o -> new UpcomingMeeting(o.meetingId(), o.projectId(), o.title(), o.startAt(), o.attendeeUserIds()))
                .toList();
    }
}
