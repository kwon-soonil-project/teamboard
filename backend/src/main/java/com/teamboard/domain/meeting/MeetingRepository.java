package com.teamboard.domain.meeting;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MeetingRepository extends JpaRepository<Meeting, Long> {

    Optional<Meeting> findByIdAndProjectId(Long id, Long projectId);

    /**
     * [from, to) 기간에 회차가 있을 수 있는 회의. 반복 회의는 시작이 to 전이고 끝날이 fromDate 이후인 것.
     * 회의 길이는 최대 24시간이라 fromDate 는 from 의 전날을 넘깁니다.
     */
    @Query("""
            select m from Meeting m
            where m.projectId = :projectId and m.startAt < :to
              and ((m.recurrenceRule is null and m.endAt > :from)
                or (m.recurrenceRule is not null and m.recurrenceUntil >= :fromDate))
            """)
    List<Meeting> findCandidates(@Param("projectId") Long projectId, @Param("from") LocalDateTime from,
                                 @Param("to") LocalDateTime to, @Param("fromDate") LocalDate fromDate);

    /** 모든 프로젝트 대상 (회의 시작 알림용). */
    @Query("""
            select m from Meeting m
            where m.startAt < :to
              and ((m.recurrenceRule is null and m.endAt > :from)
                or (m.recurrenceRule is not null and m.recurrenceUntil >= :fromDate))
            """)
    List<Meeting> findCandidatesInAllProjects(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
                                              @Param("fromDate") LocalDate fromDate);

    /** 시간을 옮긴 회차 중 [from, to) 와 겹치는 것 (원래 시각은 기간 밖일 수 있음). */
    @Query("""
            select e.meeting.id from MeetingException e
            where e.meeting.projectId = :projectId and e.cancelled = false
              and e.startAt is not null and e.startAt < :to and e.endAt > :from
            """)
    List<Long> findMeetingIdsWithMovedOccurrences(@Param("projectId") Long projectId,
                                                  @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("""
            select e.meeting.id from MeetingException e
            where e.cancelled = false and e.startAt is not null and e.startAt < :to and e.endAt > :from
            """)
    List<Long> findMeetingIdsWithMovedOccurrencesInAllProjects(@Param("from") LocalDateTime from,
                                                               @Param("to") LocalDateTime to);

    /** 내가 참석자인 회의 중 [from, to) 에 회차가 있을 수 있는 것 (모든 프로젝트). */
    @Query("""
            select distinct m from Meeting m join m.attendees a
            where a.userId = :userId and m.startAt < :to
              and ((m.recurrenceRule is null and m.endAt > :from)
                or (m.recurrenceRule is not null and m.recurrenceUntil >= :fromDate))
            """)
    List<Meeting> findCandidatesForAttendee(@Param("userId") Long userId, @Param("from") LocalDateTime from,
                                            @Param("to") LocalDateTime to, @Param("fromDate") LocalDate fromDate);

    @Query("""
            select distinct e.meeting.id from MeetingException e join e.meeting.attendees a
            where a.userId = :userId and e.cancelled = false
              and e.startAt is not null and e.startAt < :to and e.endAt > :from
            """)
    List<Long> findMeetingIdsWithMovedOccurrencesForAttendee(@Param("userId") Long userId,
                                                             @Param("from") LocalDateTime from,
                                                             @Param("to") LocalDateTime to);
}
