package com.teamboard.domain.notification.reminder;

import java.time.LocalDateTime;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface MeetingReminderLogRepository extends JpaRepository<MeetingReminderLog, Long> {

    boolean existsByMeetingIdAndOccurrenceStartAt(Long meetingId, LocalDateTime occurrenceStartAt);

    @Modifying
    @Query("delete from MeetingReminderLog l where l.occurrenceStartAt < :before")
    int deleteOlderThan(@Param("before") LocalDateTime before);
}
