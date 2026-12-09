package com.teamboard.domain.meeting;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.teamboard.domain.meeting.dto.MeetingCreateRequest;
import com.teamboard.domain.meeting.dto.MeetingDetailResponse;
import com.teamboard.domain.meeting.dto.MeetingOccurrenceResponse;
import com.teamboard.domain.meeting.dto.MeetingUpdateRequest;
import com.teamboard.domain.meeting.dto.MyMeetingResponse;
import com.teamboard.domain.meeting.recurrence.InvalidRecurrenceException;
import com.teamboard.domain.meeting.recurrence.RecurrenceRule;
import com.teamboard.domain.document.DocumentCategory;
import com.teamboard.domain.document.DocumentDto;
import com.teamboard.domain.document.DocumentRepository;
import com.teamboard.domain.document.DocumentService;
import com.teamboard.domain.meeting.support.MeetingNotifier;
import com.teamboard.domain.project.ProjectMemberRepository;
import com.teamboard.domain.project.ProjectRepository;
import com.teamboard.domain.project.ProjectRole;
import com.teamboard.domain.project.permission.ProjectAccess;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;
import com.teamboard.domain.user.UserRepository;
import com.teamboard.global.security.CurrentUser;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class MeetingService {

    /** 회의 한 번의 최대 길이. 기간 조회에서 전날 시작한 회차를 찾는 범위이기도 합니다. */
    static final Duration MAX_DURATION = Duration.ofHours(24);
    /** 반복 끝날은 첫 회차부터 최대 5년 */
    static final int MAX_RECURRENCE_YEARS = 5;
    /** 목록 조회 기간 최대 길이 */
    static final int MAX_RANGE_DAYS = 366;

    private final MeetingRepository meetingRepository;
    private final ProjectAccess projectAccess;
    private final MeetingNotifier notifier;
    private final EntityManager entityManager;
    private final DocumentRepository documentRepository;
    private final DocumentService documentService;
    private final UserRepository userRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final ProjectRepository projectRepository;

    // ===================== 조회 =====================

    /** [from, to) 와 겹치는 회차 (취소된 회차 제외), 시작 시각 순. */
    @Transactional(readOnly = true)
    public List<MeetingOccurrenceResponse> list(long projectId, LocalDateTime from, LocalDateTime to) {
        long me = CurrentUser.id();
        projectAccess.require(projectId, me, ProjectRole.VIEWER);
        validateRange(from, to);
        List<Meeting> meetings = new ArrayList<>(meetingRepository.findCandidates(
                projectId, from, to, from.minus(MAX_DURATION).toLocalDate()));
        addMovedMeetings(meetings, meetingRepository.findMeetingIdsWithMovedOccurrences(projectId, from, to));
        return expand(meetings, from, to).stream()
                .filter(o -> !o.cancelled())
                .map(o -> MeetingOccurrenceResponse.of(o, me))
                .toList();
    }

    /**
     * 내 회의: 내가 참석자인 모든 프로젝트의 회차 (취소 제외, 지금 멤버인 프로젝트만), 시작 시각 순.
     */
    @Transactional(readOnly = true)
    public List<MyMeetingResponse> myMeetings(LocalDateTime from, LocalDateTime to) {
        long me = CurrentUser.id();
        validateRange(from, to);
        List<Meeting> meetings = new ArrayList<>(meetingRepository.findCandidatesForAttendee(
                me, from, to, from.minus(MAX_DURATION).toLocalDate()));
        addMovedMeetings(meetings, meetingRepository.findMeetingIdsWithMovedOccurrencesForAttendee(me, from, to));
        Set<Long> projectIds = new HashSet<>();
        meetings.forEach(m -> projectIds.add(m.getProjectId()));
        if (projectIds.isEmpty()) {
            return List.of();
        }
        Set<Long> memberOf = new HashSet<>();
        projectMemberRepository.findAllByUserIdAndProjectIdIn(me, projectIds)
                .forEach(pm -> memberOf.add(pm.getProjectId()));
        Map<Long, String> projectNames = new HashMap<>();
        projectRepository.findAllById(memberOf).forEach(p -> projectNames.put(p.getId(), p.getName()));
        return expand(meetings.stream().filter(m -> memberOf.contains(m.getProjectId())).toList(), from, to).stream()
                .filter(o -> !o.cancelled())
                .map(o -> new MyMeetingResponse(projectNames.get(o.meeting().getProjectId()),
                        MeetingOccurrenceResponse.of(o, me)))
                .toList();
    }

    @Transactional(readOnly = true)
    public MeetingDetailResponse get(long projectId, long meetingId, LocalDateTime occurrence) {
        projectAccess.require(projectId, CurrentUser.id(), ProjectRole.VIEWER);
        Meeting meeting = find(projectId, meetingId);
        return MeetingDetailResponse.of(meeting, occurrence == null ? null : occurrenceOf(meeting, occurrence));
    }

    /**
     * 모든 프로젝트에서 (fromExclusive, toInclusive] 에 시작하는 회차 (취소 제외). 회의 시작 알림 스케줄러용.
     * 반환 값의 attendeeIds 에서 불참(DECLINED)한 사람은 뺍니다.
     */
    @Transactional(readOnly = true)
    public List<UpcomingOccurrence> findStartingBetween(LocalDateTime fromExclusive, LocalDateTime toInclusive) {
        LocalDateTime to = toInclusive.plusNanos(1000);
        List<Meeting> meetings = new ArrayList<>(meetingRepository.findCandidatesInAllProjects(
                fromExclusive, to, fromExclusive.minus(MAX_DURATION).toLocalDate()));
        addMovedMeetings(meetings, meetingRepository.findMeetingIdsWithMovedOccurrencesInAllProjects(fromExclusive, to));
        return expand(meetings, fromExclusive, to).stream()
                .filter(o -> !o.cancelled())
                .filter(o -> o.startAt().isAfter(fromExclusive) && !o.startAt().isAfter(toInclusive))
                .map(o -> new UpcomingOccurrence(o.meeting().getId(), o.meeting().getProjectId(), o.title(),
                        o.startAt(), o.meeting().getAttendees().stream()
                        .filter(a -> a.getResponse() != AttendeeResponse.DECLINED)
                        .map(MeetingAttendee::getUserId).toList()))
                .toList();
    }

    public record UpcomingOccurrence(Long meetingId, Long projectId, String title, LocalDateTime startAt,
                                     List<Long> attendeeUserIds) {
    }

    // ===================== 등록 =====================

    public MeetingDetailResponse create(long projectId, MeetingCreateRequest req) {
        long me = CurrentUser.id();
        projectAccess.require(projectId, me, ProjectRole.EDITOR);
        validateTimes(req.startAt(), req.endAt());
        RecurrenceRule rule = req.recurrence() == null ? null : toRule(req.recurrence()::toRule);
        LocalDate until = req.recurrence() == null ? null : req.recurrence().until();
        validateRecurrence(rule, until, req.startAt());
        List<Long> attendeeIds = req.attendeeIds() == null ? List.of() : req.attendeeIds();
        validateAttendees(projectId, attendeeIds);

        Meeting meeting = new Meeting(projectId, req.title().strip(), req.agenda(), req.location(), req.meetingUrl(),
                req.startAt(), req.endAt(), rule, until, me);
        meeting.replaceAttendees(attendeeIds, true);
        // 회의를 만든 사람이 참석자면 '응답 전' 대신 참석으로 시작합니다.
        meeting.attendee(me).ifPresent(a -> a.respond(AttendeeResponse.ACCEPTED));
        meetingRepository.save(meeting);
        flush();
        notifier.created(meeting, me);
        return MeetingDetailResponse.of(meeting, null);
    }

    // ===================== 수정 =====================

    /**
     * 회의 수정.
     *
     * @param scope      반복 회의에서 필수. 단일 회의는 무시.
     * @param occurrence scope 가 THIS/FOLLOWING 이면 필수: 바꿀 회차의 원래 시작 시각
     * @return 바뀐 회의. FOLLOWING 으로 반복을 나눴으면 새로 만든 회의
     */
    public MeetingDetailResponse update(long projectId, long meetingId, EditScope scope, LocalDateTime occurrence,
                                        MeetingUpdateRequest req) {
        long me = CurrentUser.id();
        projectAccess.require(projectId, me, ProjectRole.EDITOR);
        Meeting meeting = find(projectId, meetingId);
        checkVersion(meeting, req.version());

        if (!meeting.isRecurring()) {
            return updateWhole(meeting, req, me);
        }
        EditScope effective = requireScope(scope);
        if (effective != EditScope.ALL) {
            requireOccurrence(meeting, occurrence);
        }
        return switch (effective) {
            case THIS -> updateOne(meeting, occurrence, req, me);
            case FOLLOWING -> occurrence.equals(meeting.getStartAt())
                    ? updateWhole(meeting, req, me)
                    : splitFollowing(meeting, occurrence, req, me);
            case ALL -> updateWhole(meeting, req, me);
        };
    }

    private MeetingDetailResponse updateOne(Meeting meeting, LocalDateTime occurrence, MeetingUpdateRequest req,
                                            long me) {
        if (req.touchesSeriesOnlyFields()) {
            throw new ApiException(ErrorCode.MEETING_INVALID_SCOPE,
                    "반복 규칙과 참석자는 한 회차만 바꿀 수 없어요. 이후 회차 모두 또는 전체로 바꿔 주세요.");
        }
        MeetingOccurrence current = MeetingOccurrence.of(meeting, occurrence);
        if (current.cancelled()) {
            throw new ApiException(ErrorCode.MEETING_OCCURRENCE_CANCELLED, "취소된 회차는 바꿀 수 없어요.");
        }
        LocalDateTime start = req.startAt() != null ? req.startAt() : current.startAt();
        LocalDateTime end = req.endAt() != null ? req.endAt()
                : req.startAt() != null ? start.plus(Duration.between(current.startAt(), current.endAt()))
                : current.endAt();
        validateTimes(start, end);
        boolean timeChanged = !start.equals(current.startAt()) || !end.equals(current.endAt());
        boolean scheduleChanged = timeChanged
                || (req.location() != null && !req.location().equals(current.location()));

        MeetingException ex = meeting.exceptionOrCreate(occurrence);
        ex.override(strip(req.title()), req.agenda(), req.location(), req.meetingUrl(),
                timeChanged ? start : null, timeChanged ? end : null);
        entityManager.lock(meeting, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
        flush();
        notifier.updated(meeting, occurrence, List.of(), scheduleChanged, me);
        return MeetingDetailResponse.of(meeting, MeetingOccurrence.of(meeting, occurrence));
    }

    private MeetingDetailResponse updateWhole(Meeting meeting, MeetingUpdateRequest req, long me) {
        LocalDateTime start = req.startAt() != null ? req.startAt() : meeting.getStartAt();
        LocalDateTime end = req.endAt() != null ? req.endAt()
                : req.startAt() != null ? start.plus(meeting.duration()) : meeting.getEndAt();
        validateTimes(start, end);

        RecurrenceRule rule;
        LocalDate until;
        if (Boolean.TRUE.equals(req.removeRecurrence())) {
            rule = null;
            until = null;
        } else if (req.recurrence() != null) {
            rule = toRule(req.recurrence()::toRule);
            until = req.recurrence().until();
        } else {
            rule = meeting.rule().orElse(null);
            until = meeting.getRecurrenceUntil();
        }
        validateRecurrence(rule, until, start);

        boolean scheduleChanged = !start.equals(meeting.getStartAt()) || !end.equals(meeting.getEndAt())
                || !Objects.equals(rule == null ? null : rule.toRRule(), meeting.getRecurrenceRule())
                || !Objects.equals(until, meeting.getRecurrenceUntil())
                || (req.location() != null && !req.location().equals(meeting.getLocation()));

        meeting.reschedule(start, end);
        meeting.setRecurrence(rule, until);
        meeting.changeDetails(strip(req.title()), req.agenda(), req.location(), req.meetingUrl());
        // 시간·반복이 바뀌어 더 이상 회차가 아닌 예외는 지웁니다.
        if (meeting.isRecurring()) {
            meeting.getExceptions().removeIf(e -> !meeting.hasOccurrence(e.getOriginalStartAt()));
        } else {
            meeting.clearExceptions();
        }

        List<Long> invited = List.of();
        if (req.attendeeIds() != null) {
            validateAttendees(meeting.getProjectId(), req.attendeeIds());
            invited = meeting.replaceAttendees(req.attendeeIds(), true);
        }
        flush();
        notifier.updated(meeting, null, invited, scheduleChanged, me);
        return MeetingDetailResponse.of(meeting, null);
    }

    /** "이후 회차 모두 변경": 기존 반복은 그 회차 전날까지로 자르고, 그 회차부터 새 반복을 만듭니다. */
    private MeetingDetailResponse splitFollowing(Meeting meeting, LocalDateTime occurrence, MeetingUpdateRequest req,
                                                 long me) {
        LocalDateTime start = req.startAt() != null ? req.startAt() : occurrence;
        LocalDateTime end = req.endAt() != null ? req.endAt() : start.plus(meeting.duration());
        validateTimes(start, end);

        RecurrenceRule rule;
        LocalDate until;
        if (Boolean.TRUE.equals(req.removeRecurrence())) {
            rule = null;
            until = null;
        } else if (req.recurrence() != null) {
            rule = toRule(req.recurrence()::toRule);
            until = req.recurrence().until();
        } else {
            rule = meeting.rule().orElseThrow();
            until = meeting.getRecurrenceUntil();
        }
        validateRecurrence(rule, until, start);

        List<Long> attendeeIds = req.attendeeIds() != null ? req.attendeeIds() : meeting.attendeeIds();
        validateAttendees(meeting.getProjectId(), attendeeIds);

        Meeting next = new Meeting(meeting.getProjectId(),
                req.title() != null ? req.title().strip() : meeting.getTitle(),
                req.agenda() != null ? req.agenda() : meeting.getAgenda(),
                req.location() != null ? req.location() : meeting.getLocation(),
                req.meetingUrl() != null ? req.meetingUrl() : meeting.getMeetingUrl(),
                start, end, rule, until, meeting.getCreatedBy());
        next.copyAttendeesFrom(meeting, attendeeIds, true);

        List<MeetingException> moved = meeting.truncateBefore(occurrence);
        next.adoptExceptions(moved.stream().filter(e -> next.hasOccurrence(e.getOriginalStartAt())).toList());

        boolean scheduleChanged = !start.equals(occurrence) || !end.equals(occurrence.plus(meeting.duration()))
                || !Objects.equals(next.getRecurrenceRule(), meeting.getRecurrenceRule())
                || !Objects.equals(next.getLocation(), meeting.getLocation());
        Set<Long> before = new HashSet<>(meeting.attendeeIds());
        List<Long> invited = attendeeIds.stream().distinct().filter(id -> !before.contains(id)).toList();

        meetingRepository.save(next);
        flush();
        notifier.split(meeting, next, invited, scheduleChanged, me);
        return MeetingDetailResponse.of(next, null);
    }

    // ===================== 삭제 =====================

    public void delete(long projectId, long meetingId, EditScope scope, LocalDateTime occurrence) {
        long me = CurrentUser.id();
        projectAccess.require(projectId, me, ProjectRole.EDITOR);
        Meeting meeting = find(projectId, meetingId);
        projectAccess.requireDelete(projectId, me, meeting.getCreatedBy());
        List<Long> attendeeIds = meeting.attendeeIds();
        EditScope effective = meeting.isRecurring() ? requireScope(scope) : EditScope.ALL;
        if (effective != EditScope.ALL) {
            requireOccurrence(meeting, occurrence);
        }
        if (effective == EditScope.FOLLOWING && occurrence.equals(meeting.getStartAt())) {
            effective = EditScope.ALL;
        }
        switch (effective) {
            case ALL -> {
                meetingRepository.delete(meeting);
                flush();
                notifier.cancelled(meeting, null, false, attendeeIds, true, me);
            }
            case THIS -> {
                meeting.exceptionOrCreate(occurrence).cancel();
                entityManager.lock(meeting, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
                flush();
                notifier.cancelled(meeting, occurrence, false, attendeeIds, false, me);
            }
            case FOLLOWING -> {
                meeting.truncateBefore(occurrence);
                flush();
                notifier.cancelled(meeting, occurrence, true, attendeeIds, false, me);
            }
        }
    }

    // ===================== 참석 응답·회의록 =====================

    public MeetingDetailResponse respond(long projectId, long meetingId, AttendeeResponse response) {
        long me = CurrentUser.id();
        projectAccess.require(projectId, me, ProjectRole.VIEWER);
        if (response == AttendeeResponse.PENDING) {
            throw new ApiException(ErrorCode.MEETING_INVALID_RESPONSE, "참석, 불참, 미정 중 하나로 답해 주세요.");
        }
        Meeting meeting = find(projectId, meetingId);
        MeetingAttendee attendee = meeting.attendee(me).orElseThrow(() -> new ApiException(ErrorCode.MEETING_NOT_ATTENDEE, "이 회의의 참석자가 아니에요."));
        attendee.respond(response);
        flush();
        notifier.responded(meeting, me, me);
        return MeetingDetailResponse.of(meeting, null);
    }

    /**
     * 회의록 문서 연결·해제. 같은 프로젝트의 지워지지 않은 문서만 연결할 수 있습니다.
     *
     * @param occurrence 반복 회의에서 한 회차에만 연결할 때 그 회차의 원래 시작 시각. 없으면 회의(반복 전체)에 연결
     * @param documentId null 이면 연결을 풉니다
     */
    public MeetingDetailResponse linkMinutes(long projectId, long meetingId, LocalDateTime occurrence,
                                             Long documentId) {
        long me = CurrentUser.id();
        projectAccess.require(projectId, me, ProjectRole.EDITOR);
        Meeting meeting = find(projectId, meetingId);
        if (documentId != null) {
            documentRepository.findByIdAndProjectIdAndDeletedAtIsNull(documentId, projectId)
                    .orElseThrow(() -> new ApiException(ErrorCode.MEETING_MINUTES_INVALID));
        }
        LocalDateTime target = minutesTarget(meeting, occurrence);
        setMinutes(meeting, target, documentId);
        flush();
        notifier.updated(meeting, target, List.of(), false, me);
        return MeetingDetailResponse.of(meeting, target == null ? null : MeetingOccurrence.of(meeting, target));
    }

    /**
     * 회의록 작성: MEETING 카테고리 문서를 회의 정보(일시·장소·참석자·안건)로 채워 만들고 회의에 연결합니다.
     * 이미 회의록이 연결돼 있으면 409 MEETING_MINUTES_EXISTS (details.documentId).
     *
     * @param occurrence 반복 회의면 회의록을 만들 회차. 없으면 첫 회차 기준으로 반복 전체에 연결
     */
    public MeetingDetailResponse createMinutes(long projectId, long meetingId, LocalDateTime occurrence) {
        long me = CurrentUser.id();
        projectAccess.require(projectId, me, ProjectRole.EDITOR);
        Meeting meeting = find(projectId, meetingId);
        LocalDateTime target = minutesTarget(meeting, occurrence);
        MeetingOccurrence o = MeetingOccurrence.of(meeting, target != null ? target : meeting.getStartAt());

        Long existing = target != null
                ? meeting.exceptionFor(target).map(MeetingException::getMinutesDocumentId).orElse(null)
                : meeting.getMinutesDocumentId();
        if (existing != null
                && documentRepository.findByIdAndProjectIdAndDeletedAtIsNull(existing, projectId).isPresent()) {
            throw new ApiException(ErrorCode.MEETING_MINUTES_EXISTS, ErrorCode.MEETING_MINUTES_EXISTS.getMessage(),
                    Map.of("documentId", existing));
        }

        String title = MeetingMinutesTemplate.title(o);
        var doc = documentService.create(projectId, me, new DocumentDto.CreateRequest(title,
                DocumentCategory.MEETING.name(), null, null, MeetingMinutesTemplate.markdown(o, attendeeNames(meeting))));
        setMinutes(meeting, target, doc.id());
        flush();
        notifier.updated(meeting, target, List.of(), false, me);
        return MeetingDetailResponse.of(meeting, MeetingOccurrence.of(meeting, o.originalStartAt()));
    }

    /** 반복 회의에서 회차를 지정했으면 그 회차, 아니면 null(회의 전체). */
    private LocalDateTime minutesTarget(Meeting meeting, LocalDateTime occurrence) {
        if (occurrence == null || !meeting.isRecurring()) {
            return null;
        }
        requireOccurrence(meeting, occurrence);
        return occurrence;
    }

    private void setMinutes(Meeting meeting, LocalDateTime target, Long documentId) {
        if (target == null) {
            meeting.linkMinutes(documentId);
            return;
        }
        MeetingException ex = meeting.exceptionOrCreate(target);
        ex.linkMinutes(documentId);
        if (!ex.hasOverrides() && ex.getMinutesDocumentId() == null) {
            meeting.getExceptions().remove(ex);
        }
        entityManager.lock(meeting, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
    }

    private List<String> attendeeNames(Meeting meeting) {
        Map<Long, String> names = new HashMap<>();
        userRepository.findAllById(meeting.attendeeIds()).forEach(u -> names.put(u.getId(), u.getName()));
        return meeting.attendeeIds().stream().map(id -> names.getOrDefault(id, "사용자 " + id)).toList();
    }

    // ===================== 내부 =====================

    private Meeting find(long projectId, long meetingId) {
        return meetingRepository.findByIdAndProjectId(meetingId, projectId).orElseThrow(() -> new ApiException(ErrorCode.MEETING_NOT_FOUND));
    }

    private void addMovedMeetings(List<Meeting> meetings, List<Long> movedIds) {
        Set<Long> have = new HashSet<>();
        meetings.forEach(m -> have.add(m.getId()));
        List<Long> missing = movedIds.stream().distinct().filter(id -> !have.contains(id)).toList();
        if (!missing.isEmpty()) {
            meetings.addAll(meetingRepository.findAllById(missing));
        }
    }

    /** 회의들을 회차로 펼쳐 [from, to) 와 겹치는 것만 남깁니다 (취소 회차 포함). */
    static List<MeetingOccurrence> expand(Collection<Meeting> meetings, LocalDateTime from, LocalDateTime to) {
        List<MeetingOccurrence> result = new ArrayList<>();
        for (Meeting m : meetings) {
            Map<LocalDateTime, MeetingOccurrence> byOriginal = new LinkedHashMap<>();
            for (LocalDateTime original : m.originalStartsBetween(from.minus(MAX_DURATION), to)) {
                byOriginal.put(original, MeetingOccurrence.of(m, original));
            }
            // 원래 시각은 기간 밖이지만 기간 안으로 옮긴 회차
            for (MeetingException e : m.getExceptions()) {
                if (e.getStartAt() != null && !byOriginal.containsKey(e.getOriginalStartAt())
                        && m.hasOccurrence(e.getOriginalStartAt())) {
                    byOriginal.put(e.getOriginalStartAt(), MeetingOccurrence.of(m, e.getOriginalStartAt()));
                }
            }
            byOriginal.values().stream().filter(o -> o.overlaps(from, to)).forEach(result::add);
        }
        result.sort(Comparator.comparing(MeetingOccurrence::startAt)
                .thenComparing(o -> o.meeting().getId()));
        return result;
    }

    private MeetingOccurrence occurrenceOf(Meeting meeting, LocalDateTime occurrence) {
        requireOccurrence(meeting, occurrence);
        return MeetingOccurrence.of(meeting, occurrence);
    }

    private void requireOccurrence(Meeting meeting, LocalDateTime occurrence) {
        if (occurrence == null) {
            throw new ApiException(ErrorCode.MEETING_OCCURRENCE_REQUIRED,
                    "바꿀 회차(occurrence: 원래 시작 시각)를 알려 주세요.");
        }
        if (!meeting.hasOccurrence(occurrence)) {
            throw new ApiException(ErrorCode.MEETING_OCCURRENCE_NOT_FOUND,
                    "그 시각에 시작하는 회차가 없어요.");
        }
    }

    private static EditScope requireScope(EditScope scope) {
        if (scope == null) {
            throw new ApiException(ErrorCode.MEETING_SCOPE_REQUIRED,
                    "반복 회의는 범위(scope: THIS, FOLLOWING, ALL)를 정해 주세요.");
        }
        return scope;
    }

    /** 저장 시 낙관적 락이 어긋나면 409. */
    private void flush() {
        try {
            meetingRepository.flush();
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new ApiException(ErrorCode.MEETING_CONFLICT);
        }
    }

    private static ApiException conflict(long currentVersion) {
        return new ApiException(ErrorCode.MEETING_CONFLICT, ErrorCode.MEETING_CONFLICT.getMessage(),
                Map.of("currentVersion", currentVersion));
    }

    private static void checkVersion(Meeting meeting, Long version) {
        if (!meeting.getVersion().equals(version)) {
            throw conflict(meeting.getVersion());
        }
    }

    private static void validateRange(LocalDateTime from, LocalDateTime to) {
        if (from == null || to == null || !to.isAfter(from)) {
            throw new ApiException(ErrorCode.MEETING_INVALID_RANGE, "조회 기간(from < to)을 확인해 주세요.");
        }
        if (Duration.between(from, to).toDays() > MAX_RANGE_DAYS) {
            throw new ApiException(ErrorCode.MEETING_INVALID_RANGE, "한 번에 1년까지만 조회할 수 있어요.");
        }
    }

    private static void validateTimes(LocalDateTime start, LocalDateTime end) {
        if (!end.isAfter(start)) {
            throw new ApiException(ErrorCode.MEETING_INVALID_TIME, "끝나는 시각이 시작 시각보다 뒤여야 해요.");
        }
        if (Duration.between(start, end).compareTo(MAX_DURATION) > 0) {
            throw new ApiException(ErrorCode.MEETING_INVALID_TIME, "회의는 24시간을 넘을 수 없어요.");
        }
    }

    private static void validateRecurrence(RecurrenceRule rule, LocalDate until, LocalDateTime start) {
        if (rule == null) {
            return;
        }
        if (until == null) {
            throw invalidRecurrence("반복 끝날을 정해 주세요.");
        }
        if (until.isBefore(start.toLocalDate())) {
            throw invalidRecurrence("반복 끝날이 첫 회의 날짜보다 앞서요.");
        }
        if (until.isAfter(start.toLocalDate().plusYears(MAX_RECURRENCE_YEARS))) {
            throw invalidRecurrence("반복은 최대 " + MAX_RECURRENCE_YEARS + "년까지 정할 수 있어요.");
        }
        if (!rule.acceptsStart(start.toLocalDate())) {
            throw invalidRecurrence("첫 회의 날짜가 반복 요일에 포함되지 않아요.");
        }
    }

    private void validateAttendees(long projectId, Collection<Long> attendeeIds) {
        if (attendeeIds.isEmpty()) {
            return;
        }
        List<Long> nonMembers = new LinkedHashSet<>(attendeeIds).stream()
                .filter(id -> projectAccess.findRole(projectId, id).isEmpty())
                .toList();
        if (!nonMembers.isEmpty()) {
            throw new ApiException(ErrorCode.MEETING_ATTENDEE_NOT_MEMBER,
                    "프로젝트 멤버만 참석자로 넣을 수 있어요.", Map.of("userIds", List.copyOf(nonMembers)));
        }
    }

    private static RecurrenceRule toRule(java.util.function.Supplier<RecurrenceRule> supplier) {
        try {
            return supplier.get();
        } catch (InvalidRecurrenceException e) {
            throw invalidRecurrence(e.getMessage());
        }
    }

    private static ApiException invalidRecurrence(String message) {
        return new ApiException(ErrorCode.MEETING_INVALID_RECURRENCE, message);
    }

    private static String strip(String s) {
        return s == null ? null : s.strip();
    }
}
