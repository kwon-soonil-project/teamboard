package com.teamboard.domain.meeting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.teamboard.TestcontainersConfig;
import com.teamboard.domain.meeting.dto.MeetingCreateRequest;
import com.teamboard.domain.meeting.dto.MeetingDetailResponse;
import com.teamboard.domain.meeting.dto.MeetingOccurrenceResponse;
import com.teamboard.domain.meeting.dto.MeetingUpdateRequest;
import com.teamboard.domain.meeting.dto.RecurrenceDto;
import com.teamboard.domain.meeting.recurrence.RecurrenceRule.Frequency;
import com.teamboard.domain.meeting.support.MeetingNotifier;
import com.teamboard.domain.project.ProjectRole;
import com.teamboard.domain.project.permission.ProjectAccess;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;

@SpringBootTest
@Import(TestcontainersConfig.class)
class MeetingServiceTest {

    long PROJECT;
    long ME;
    long OTHER;
    long OUTSIDER;

    @Autowired
    MeetingService service;
    @Autowired
    MeetingRepository repository;

    @Autowired
    JdbcTemplate jdbc;
    @MockitoBean
    ProjectAccess projectAccess;
    @MockitoBean
    MeetingNotifier notifier;

    ProjectRole currentRole = ProjectRole.EDITOR;

    @BeforeEach
    void setUp() {
        MeetingFixture f = MeetingFixture.create(jdbc);
        PROJECT = f.projectId();
        ME = f.me();
        OTHER = f.other();
        OUTSIDER = f.outsider();
        loginAs(ME);
        when(projectAccess.findRole(anyLong(), anyLong())).thenReturn(java.util.Optional.of(ProjectRole.EDITOR));
        when(projectAccess.require(anyLong(), anyLong(), any())).thenAnswer(i -> {
            ProjectRole min = i.getArgument(2);
            if (!currentRole.atLeast(min)) {
                throw new ApiException(ErrorCode.FORBIDDEN);
            }
            return currentRole;
        });
        org.mockito.Mockito.doAnswer(i -> {
            Long user = i.getArgument(1);
            Long author = i.getArgument(2);
            if (currentRole != ProjectRole.MANAGER && !user.equals(author)) {
                throw new ApiException(ErrorCode.FORBIDDEN);
            }
            return null;
        }).when(projectAccess).requireDelete(anyLong(), anyLong(), anyLong());
    }

    @AfterEach
    void tearDown() {
        repository.deleteAll();
        SecurityContextHolder.clearContext();
    }

    void loginAs(long userId) {
        MeetingFixture.loginAs(userId);
    }

    static LocalDateTime at(String s) {
        return LocalDateTime.parse(s);
    }

    /** 2026-12-01(화)부터 12-29까지 매주 화요일 10~11시 */
    MeetingDetailResponse createWeekly() {
        return service.create(PROJECT, new MeetingCreateRequest("주간 회의", "진행 상황 공유", "회의실 A", null,
                at("2026-12-01T10:00"), at("2026-12-01T11:00"),
                new RecurrenceDto(Frequency.WEEKLY, 1, List.of(DayOfWeek.TUESDAY), LocalDate.parse("2026-12-29"), null),
                List.of(ME, OTHER)));
    }

    List<MeetingOccurrenceResponse> december() {
        return service.list(PROJECT, at("2026-12-01T00:00"), at("2027-01-01T00:00"));
    }

    MeetingUpdateRequest update(long version) {
        return new MeetingUpdateRequest(version, null, null, null, null, null, null, null, null, null);
    }

    @Test
    @DisplayName("반복 회의를 등록하면 기간 안 회차가 펼쳐지고, 만든 사람은 참석·다른 참석자는 응답 대기 상태입니다")
    void createAndList() {
        MeetingDetailResponse created = createWeekly();
        assertThat(created.recurrence().rrule()).isEqualTo("FREQ=WEEKLY;BYDAY=TU");
        assertThat(created.attendees()).extracting(MeetingDetailResponse.Attendee::userId,
                MeetingDetailResponse.Attendee::response).containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(ME, AttendeeResponse.ACCEPTED),
                        org.assertj.core.groups.Tuple.tuple(OTHER, AttendeeResponse.PENDING));

        assertThat(december()).extracting(MeetingOccurrenceResponse::startAt).containsExactly(
                at("2026-12-01T10:00"), at("2026-12-08T10:00"), at("2026-12-15T10:00"),
                at("2026-12-22T10:00"), at("2026-12-29T10:00"));
        assertThat(service.list(PROJECT, at("2026-12-08T10:30"), at("2026-12-09T00:00")))
                .as("진행 중인 회차도 겹치면 나옵니다").hasSize(1);
        verify(notifier).created(any(), eq(ME));
    }

    @Test
    @DisplayName("한 회차만 시간을 옮기거나 취소하면 그 회차에만 반영됩니다")
    void changeAndCancelOneOccurrence() {
        MeetingDetailResponse m = createWeekly();
        MeetingDetailResponse moved = service.update(PROJECT, m.id(), EditScope.THIS, at("2026-12-08T10:00"),
                new MeetingUpdateRequest(m.version(), null, null, "회의실 B", null,
                        at("2026-12-09T15:00"), null, null, null, null));
        assertThat(moved.occurrence().startAt()).isEqualTo(at("2026-12-09T15:00"));
        assertThat(moved.occurrence().endAt()).isEqualTo(at("2026-12-09T16:00"));
        assertThat(moved.version()).isGreaterThan(m.version());

        service.delete(PROJECT, m.id(), EditScope.THIS, at("2026-12-15T10:00"));

        var list = december();
        assertThat(list).extracting(MeetingOccurrenceResponse::startAt).containsExactly(
                at("2026-12-01T10:00"), at("2026-12-09T15:00"), at("2026-12-22T10:00"), at("2026-12-29T10:00"));
        assertThat(list.get(1).location()).isEqualTo("회의실 B");
        assertThat(list.get(1).originalStartAt()).isEqualTo(at("2026-12-08T10:00"));
        assertThat(list.get(1).modified()).isTrue();
        assertThat(list.get(0).location()).isEqualTo("회의실 A");

        // 원래 시각은 기간 밖이지만 옮긴 시각이 기간 안이면 나옵니다.
        assertThat(service.list(PROJECT, at("2026-12-09T00:00"), at("2026-12-10T00:00")))
                .extracting(MeetingOccurrenceResponse::originalStartAt).containsExactly(at("2026-12-08T10:00"));
        assertThat(service.list(PROJECT, at("2026-12-08T00:00"), at("2026-12-09T00:00"))).isEmpty();
    }

    @Test
    @DisplayName("이후 회차 모두 변경: 기존 반복은 전날까지로 잘리고 새 반복이 생깁니다")
    void splitFollowing() {
        MeetingDetailResponse m = createWeekly();
        service.update(PROJECT, m.id(), EditScope.THIS, at("2026-12-22T10:00"),
                new MeetingUpdateRequest(m.version(), "송년 회의", null, null, null, null, null, null, null, null));
        service.respond(PROJECT, m.id(), AttendeeResponse.ACCEPTED);
        long version = service.get(PROJECT, m.id(), null).version();

        MeetingDetailResponse next = service.update(PROJECT, m.id(), EditScope.FOLLOWING, at("2026-12-15T10:00"),
                update(version));
        // 시간 변경 없이 나눴으므로 예외(12-22 제목 변경)와 응답이 새 반복으로 넘어갑니다.
        MeetingDetailResponse original = service.get(PROJECT, m.id(), null);
        assertThat(original.recurrence().until()).isEqualTo(LocalDate.parse("2026-12-14"));
        assertThat(original.exceptions()).isEmpty();
        assertThat(next.id()).isNotEqualTo(m.id());
        assertThat(next.startAt()).isEqualTo(at("2026-12-15T10:00"));
        assertThat(next.exceptions()).extracting(MeetingDetailResponse.Exception::title).containsExactly("송년 회의");
        assertThat(next.attendees()).filteredOn(a -> a.userId() == ME)
                .extracting(MeetingDetailResponse.Attendee::response).containsExactly(AttendeeResponse.ACCEPTED);

        // 시간을 바꿔 다시 나누면 바뀐 시각으로 이어지고, 맞지 않는 예외는 사라집니다.
        MeetingDetailResponse later = service.update(PROJECT, next.id(), EditScope.FOLLOWING, at("2026-12-22T10:00"),
                new MeetingUpdateRequest(next.version(), null, null, null, null,
                        at("2026-12-22T14:00"), at("2026-12-22T15:30"), null, null, null));
        assertThat(later.exceptions()).isEmpty();

        assertThat(december()).extracting(MeetingOccurrenceResponse::startAt).containsExactly(
                at("2026-12-01T10:00"), at("2026-12-08T10:00"), at("2026-12-15T10:00"),
                at("2026-12-22T14:00"), at("2026-12-29T14:00"));
    }

    @Test
    @DisplayName("전체 변경으로 시간을 바꾸면 더 이상 맞지 않는 회차 예외는 지워집니다")
    void updateAllClearsStaleExceptions() {
        MeetingDetailResponse m = createWeekly();
        MeetingDetailResponse afterThis = service.update(PROJECT, m.id(), EditScope.THIS, at("2026-12-08T10:00"),
                new MeetingUpdateRequest(m.version(), "특별 회의", null, null, null, null, null, null, null, null));
        MeetingDetailResponse all = service.update(PROJECT, m.id(), EditScope.ALL, null,
                new MeetingUpdateRequest(afterThis.version(), null, null, null, null,
                        at("2026-12-01T09:00"), null, null, null, List.of(ME)));
        assertThat(all.exceptions()).isEmpty();
        assertThat(all.endAt()).isEqualTo(at("2026-12-01T10:00"));
        assertThat(all.attendees()).extracting(MeetingDetailResponse.Attendee::userId).containsExactly(ME);
    }

    @Test
    @DisplayName("버전이 다르면 409, 반복 회의는 범위가 필요하고, 없는 회차는 404")
    void validation() {
        MeetingDetailResponse m = createWeekly();
        assertThatThrownBy(() -> service.update(PROJECT, m.id(), EditScope.ALL, null, update(m.version() + 5)))
                .isInstanceOf(ApiException.class).hasFieldOrPropertyWithValue("errorCode", ErrorCode.MEETING_CONFLICT);
        assertThatThrownBy(() -> service.update(PROJECT, m.id(), null, null, update(m.version())))
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.MEETING_SCOPE_REQUIRED);
        assertThatThrownBy(() -> service.update(PROJECT, m.id(), EditScope.THIS, at("2026-12-09T10:00"), update(m.version())))
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.MEETING_OCCURRENCE_NOT_FOUND);
        assertThatThrownBy(() -> service.create(PROJECT, new MeetingCreateRequest("x", null, null, null,
                at("2026-12-02T10:00"), at("2026-12-02T11:00"),
                new RecurrenceDto(Frequency.WEEKLY, 1, List.of(DayOfWeek.TUESDAY), LocalDate.parse("2026-12-29"), null),
                List.of()))).hasFieldOrPropertyWithValue("errorCode", ErrorCode.MEETING_INVALID_RECURRENCE);
        assertThatThrownBy(() -> service.create(PROJECT, new MeetingCreateRequest("x", null, null, null,
                at("2026-12-02T10:00"), at("2026-12-02T09:00"), null, List.of())))
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.MEETING_INVALID_TIME);
    }

    @Test
    @DisplayName("참석 응답은 참석자만, 삭제는 편집자 본인 것 또는 관리자만")
    void respondAndDeletePermissions() {
        MeetingDetailResponse m = createWeekly();
        loginAs(OUTSIDER);
        assertThatThrownBy(() -> service.respond(PROJECT, m.id(), AttendeeResponse.ACCEPTED))
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.MEETING_NOT_ATTENDEE);
        loginAs(OTHER);
        assertThat(service.respond(PROJECT, m.id(), AttendeeResponse.TENTATIVE).attendees())
                .filteredOn(a -> a.userId() == OTHER)
                .extracting(MeetingDetailResponse.Attendee::response).containsExactly(AttendeeResponse.TENTATIVE);
        assertThatThrownBy(() -> service.delete(PROJECT, m.id(), EditScope.ALL, null))
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.FORBIDDEN);
        currentRole = ProjectRole.MANAGER;
        service.delete(PROJECT, m.id(), EditScope.FOLLOWING, at("2026-12-15T10:00"));
        assertThat(december()).hasSize(2);
        service.delete(PROJECT, m.id(), EditScope.ALL, null);
        assertThat(december()).isEmpty();
    }

    @Test
    @DisplayName("회의 시작 알림용 조회: 취소 회차와 불참자는 빠집니다")
    void upcomingForReminders() {
        MeetingDetailResponse m = createWeekly();
        loginAs(OTHER);
        service.respond(PROJECT, m.id(), AttendeeResponse.DECLINED);
        loginAs(ME);
        service.delete(PROJECT, m.id(), EditScope.THIS, at("2026-12-15T10:00"));

        var upcoming = service.findStartingBetween(at("2026-12-08T09:30"), at("2026-12-08T10:00"));
        assertThat(upcoming).hasSize(1);
        assertThat(upcoming.getFirst().attendeeUserIds()).containsExactly(ME);
        assertThat(service.findStartingBetween(at("2026-12-08T10:00"), at("2026-12-08T10:30"))).isEmpty();
        assertThat(service.findStartingBetween(at("2026-12-15T09:30"), at("2026-12-15T10:00"))).isEmpty();
    }
}
