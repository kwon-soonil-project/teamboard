package com.teamboard.domain.meeting.support;

import java.time.LocalDateTime;
import java.util.Collection;

import org.springframework.stereotype.Component;

import com.teamboard.domain.meeting.Meeting;

import lombok.extern.slf4j.Slf4j;

/** 임시 구현: 실시간·알림 기능이 합쳐지기 전까지 로그만 남깁니다. */
@Slf4j
@Component
public class LoggingMeetingNotifier implements MeetingNotifier {

    @Override
    public void created(Meeting m, long actorId) {
        log.debug("MEETING_CREATED project={} meeting={} attendees={}", m.getProjectId(), m.getId(), m.attendeeIds());
    }

    @Override
    public void updated(Meeting m, LocalDateTime occurrence, Collection<Long> invited, boolean scheduleChanged,
                        long actorId) {
        log.debug("MEETING_UPDATED project={} meeting={} occurrence={} invited={} scheduleChanged={}",
                m.getProjectId(), m.getId(), occurrence, invited, scheduleChanged);
    }

    @Override
    public void split(Meeting original, Meeting created, Collection<Long> invited, boolean scheduleChanged,
                      long actorId) {
        log.debug("MEETING_SPLIT project={} original={} created={} invited={}",
                original.getProjectId(), original.getId(), created.getId(), invited);
    }

    @Override
    public void cancelled(Meeting m, LocalDateTime occurrence, Collection<Long> attendeeIds, boolean removed,
                          long actorId) {
        log.debug("MEETING_CANCELLED project={} meeting={} occurrence={} removed={}",
                m.getProjectId(), m.getId(), occurrence, removed);
    }

    @Override
    public void responded(Meeting m, long userId, long actorId) {
        log.debug("MEETING_RESPONSE_UPDATED project={} meeting={} user={}", m.getProjectId(), m.getId(), userId);
    }
}
