package com.teamboard.domain.meeting;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import com.teamboard.domain.meeting.recurrence.RecurrenceRule;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 회의. 반복 회의는 한 행이 반복 전체(series)를 뜻하고, 회차는 조회할 때 규칙으로 펼칩니다.
 * 회차는 (meetingId, 원래 시작 시각) 으로 구분합니다.
 */
@Entity
@Table(name = "meetings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Meeting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long projectId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String agenda;

    @Column(length = 200)
    private String location;

    @Column(length = 500)
    private String meetingUrl;

    @Column(nullable = false)
    private LocalDateTime startAt;

    @Column(nullable = false)
    private LocalDateTime endAt;

    @Column(length = 255)
    private String recurrenceRule;

    private LocalDate recurrenceUntil;

    private Long minutesDocumentId;

    @Column(nullable = false, updatable = false)
    private Long createdBy;

    @Version
    private Long version;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @BatchSize(size = 100)
    @OneToMany(mappedBy = "meeting", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<MeetingAttendee> attendees = new ArrayList<>();

    @BatchSize(size = 100)
    @OneToMany(mappedBy = "meeting", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<MeetingException> exceptions = new ArrayList<>();

    public Meeting(Long projectId, String title, String agenda, String location, String meetingUrl,
                   LocalDateTime startAt, LocalDateTime endAt, RecurrenceRule rule, LocalDate until,
                   Long createdBy) {
        this.projectId = projectId;
        this.title = title;
        this.agenda = agenda;
        this.location = location;
        this.meetingUrl = meetingUrl;
        this.startAt = startAt;
        this.endAt = endAt;
        setRecurrence(rule, until);
        this.createdBy = createdBy;
    }

    // ---- 반복 ----

    public boolean isRecurring() {
        return recurrenceRule != null;
    }

    public Optional<RecurrenceRule> rule() {
        return Optional.ofNullable(recurrenceRule).map(RecurrenceRule::parse);
    }

    public Duration duration() {
        return Duration.between(startAt, endAt);
    }

    /** 예외를 적용하기 전, [from, to) 에 시작하는 원래 회차 시각들. */
    public List<LocalDateTime> originalStartsBetween(LocalDateTime from, LocalDateTime to) {
        if (!isRecurring()) {
            return !startAt.isBefore(from) && startAt.isBefore(to) ? List.of(startAt) : List.of();
        }
        return rule().orElseThrow().occurrences(startAt, recurrenceUntil, from, to);
    }

    /** originalStartAt 이 이 회의의 (예외 적용 전) 회차인지. */
    public boolean hasOccurrence(LocalDateTime originalStartAt) {
        if (!isRecurring()) {
            return startAt.equals(originalStartAt);
        }
        return rule().orElseThrow().isOccurrence(startAt, recurrenceUntil, originalStartAt);
    }

    /** 마지막 회차의 원래 시작 시각. 반복이 아니면 startAt. */
    public LocalDateTime lastOriginalStart() {
        if (!isRecurring()) {
            return startAt;
        }
        List<LocalDateTime> all = originalStartsBetween(startAt, recurrenceUntil.plusDays(1).atStartOfDay());
        return all.isEmpty() ? startAt : all.getLast();
    }

    void setRecurrence(RecurrenceRule rule, LocalDate until) {
        this.recurrenceRule = rule == null ? null : rule.toRRule();
        this.recurrenceUntil = rule == null ? null : until;
    }

    /** "이후 회차 모두"를 바꿀 때 기존 반복을 newUntil 까지로 자릅니다. 그 뒤 회차의 예외는 넘겨줍니다. */
    List<MeetingException> truncateBefore(LocalDateTime originalStartAt) {
        this.recurrenceUntil = originalStartAt.toLocalDate().minusDays(1);
        List<MeetingException> after = exceptions.stream()
                .filter(e -> !e.getOriginalStartAt().isBefore(originalStartAt))
                .toList();
        exceptions.removeAll(after);
        return after;
    }

    // ---- 내용 수정 ----

    void changeDetails(String title, String agenda, String location, String meetingUrl) {
        if (title != null) {
            this.title = title;
        }
        if (agenda != null) {
            this.agenda = agenda;
        }
        if (location != null) {
            this.location = location;
        }
        if (meetingUrl != null) {
            this.meetingUrl = meetingUrl;
        }
    }

    void reschedule(LocalDateTime startAt, LocalDateTime endAt) {
        this.startAt = startAt;
        this.endAt = endAt;
    }

    void linkMinutes(Long documentId) {
        this.minutesDocumentId = documentId;
    }

    /** 내용이 그대로여도 버전을 올리고 싶을 때 (예: 한 회차만 바꾼 경우) */
    void touch() {
        this.updatedAt = LocalDateTime.now();
    }

    // ---- 참석자 ----

    public Optional<MeetingAttendee> attendee(Long userId) {
        return attendees.stream().filter(a -> a.getUserId().equals(userId)).findFirst();
    }

    public List<Long> attendeeIds() {
        return attendees.stream().map(MeetingAttendee::getUserId).toList();
    }

    /**
     * 참석자 목록을 바꿉니다. 그대로 남는 사람의 응답은 유지합니다.
     *
     * @return 새로 초대된 사람들
     */
    List<Long> replaceAttendees(Collection<Long> userIds, boolean keepResponses) {
        Map<Long, MeetingAttendee> current = attendees.stream()
                .collect(Collectors.toMap(MeetingAttendee::getUserId, Function.identity()));
        attendees.removeIf(a -> !userIds.contains(a.getUserId()));
        List<Long> invited = new ArrayList<>();
        for (Long userId : userIds.stream().distinct().toList()) {
            MeetingAttendee existing = current.get(userId);
            if (existing == null) {
                attendees.add(new MeetingAttendee(this, userId));
                invited.add(userId);
            } else if (!keepResponses) {
                existing.resetResponse();
            }
        }
        return invited;
    }

    /** 다른 회의의 참석자를 응답째로 복사합니다 (반복 분할용). */
    void copyAttendeesFrom(Meeting source, Collection<Long> userIds, boolean keepResponses) {
        for (Long userId : userIds.stream().distinct().toList()) {
            MeetingAttendee copy = new MeetingAttendee(this, userId);
            if (keepResponses) {
                source.attendee(userId).ifPresent(copy::copyResponseFrom);
            }
            attendees.add(copy);
        }
    }

    void resetAllResponses() {
        attendees.forEach(MeetingAttendee::resetResponse);
    }

    // ---- 회차 예외 ----

    public Optional<MeetingException> exceptionFor(LocalDateTime originalStartAt) {
        return exceptions.stream().filter(e -> e.getOriginalStartAt().equals(originalStartAt)).findFirst();
    }

    MeetingException exceptionOrCreate(LocalDateTime originalStartAt) {
        return exceptionFor(originalStartAt).orElseGet(() -> {
            MeetingException created = new MeetingException(this, originalStartAt);
            exceptions.add(created);
            return created;
        });
    }

    void adoptExceptions(List<MeetingException> moved) {
        for (MeetingException e : moved) {
            exceptions.add(e.copyTo(this));
        }
    }

    void clearExceptions() {
        exceptions.clear();
    }

    public List<MeetingException> sortedExceptions() {
        return exceptions.stream().sorted(Comparator.comparing(MeetingException::getOriginalStartAt)).toList();
    }
}
