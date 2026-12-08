package com.teamboard.domain.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import com.teamboard.TestcontainersConfig;
import com.teamboard.domain.notification.reminder.MeetingReminderService;
import com.teamboard.domain.notification.reminder.TaskDueReminderService;
import com.teamboard.domain.notification.reminder.MeetingReminderSource;
import com.teamboard.domain.notification.reminder.UpcomingMeeting;

@SpringBootTest(properties = "teamboard.notification.meeting-reminder.enabled=false")
@AutoConfigureMockMvc
@Import({TestcontainersConfig.class, NotificationApiTest.Fakes.class})
class NotificationApiTest {

    static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 8, 14, 0);

    /** 회의 기능 대신 테스트가 정한 회차를 돌려줍니다. */
    static final List<UpcomingMeeting> MEETINGS = new ArrayList<>();

    @TestConfiguration
    static class Fakes {
        @Bean
        Clock clock() {
            return Clock.fixed(NOW.atZone(SEOUL).toInstant(), SEOUL);
        }

        /** 실제 회의 기능의 MeetingReminders 대신 이 빈을 씁니다. */
        @Bean
        @Primary
        MeetingReminderSource meetingReminderSource() {
            return (from, to) -> MEETINGS.stream()
                    .filter(m -> m.startAt().isAfter(from) && !m.startAt().isAfter(to))
                    .toList();
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    NotificationService service;

    @Autowired
    MeetingReminderService reminders;

    @Autowired
    TaskDueReminderService taskDue;

    @Autowired
    NotificationRepository repository;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void clean() {
        jdbc.update("delete from notifications");
        jdbc.update("delete from meeting_reminder_logs");
        MEETINGS.clear();
    }

    @Test
    @WithMockUser(username = "1")
    @DisplayName("알림함: 목록, 안 읽은 수, 읽음, 모두 읽음")
    void inbox() throws Exception {
        service.send(new NotificationRequest(List.of(1L, 2L), NotificationType.TASK_ASSIGNED, 10L, "TASK", 5L,
                "작업 A에 배정되었습니다.", null));
        service.send(new NotificationRequest(List.of(1L), NotificationType.MEETING_INVITED, 10L, "MEETING", 3L,
                "주간 회의에 초대되었습니다.", null));

        mvc.perform(get("/api/v1/notifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].type").value("MEETING_INVITED"))
                .andExpect(jsonPath("$.content[0].read").value(false));
        mvc.perform(get("/api/v1/notifications/unread-count"))
                .andExpect(jsonPath("$.count").value(2));

        Long first = repository.findByUserIdOrderByIdDesc(1L, org.springframework.data.domain.Pageable.unpaged())
                .getContent().getLast().getId();
        mvc.perform(patch("/api/v1/notifications/{id}/read", first)).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/notifications").param("unread", "true"))
                .andExpect(jsonPath("$.content.length()").value(1));

        mvc.perform(post("/api/v1/notifications/read-all")).andExpect(jsonPath("$.updated").value(1));
        mvc.perform(get("/api/v1/notifications/unread-count")).andExpect(jsonPath("$.count").value(0));
    }

    @Test
    @WithMockUser(username = "2")
    @DisplayName("남의 알림은 읽음 처리할 수 없다 (404)")
    void cannotReadOthers() throws Exception {
        service.send(new NotificationRequest(List.of(1L), NotificationType.MENTION, 10L, "DOCUMENT", 1L, "멘션", null));
        Long id = repository.findAll().getFirst().getId();
        mvc.perform(patch("/api/v1/notifications/{id}/read", id)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("로그인하지 않으면 401")
    void requiresLogin() throws Exception {
        mvc.perform(get("/api/v1/notifications")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("회의 30분 전 알림은 회차마다 한 번만 간다")
    void meetingReminder() {
        MEETINGS.add(new UpcomingMeeting(3L, 10L, "주간", NOW.plusMinutes(30), List.of(1L, 2L)));
        MEETINGS.add(new UpcomingMeeting(3L, 10L, "주간", NOW.plusDays(7).plusMinutes(30), List.of(1L, 2L)));
        MEETINGS.add(new UpcomingMeeting(4L, 10L, "회고", NOW.plusMinutes(10), List.of(1L)));
        MEETINGS.add(new UpcomingMeeting(5L, 10L, "지난", NOW.minusMinutes(1), List.of(1L)));

        assertThat(reminders.sendDueReminders()).isEqualTo(2);
        assertThat(reminders.sendDueReminders()).isZero();

        List<Notification> all = repository.findAll();
        assertThat(all).hasSize(3).allMatch(n -> n.getType() == NotificationType.MEETING_REMINDER);
        assertThat(all).extracting(Notification::getMessage)
                .contains("주간 회의가 30분 뒤(14:30)에 시작합니다.", "회고 회의가 10분 뒤(14:10)에 시작합니다.");
    }

    @Test
    @DisplayName("작업 마감 하루 전 알림: 내일 마감인 끝나지 않은 작업의 담당자에게 한 번만")
    void taskDueSoon() {
        for (long id = 1; id <= 2; id++) {
            jdbc.update("""
                    INSERT IGNORE INTO users (id, email, name, status, created_at, updated_at)
                    VALUES (?, ?, ?, 'ACTIVE', NOW(6), NOW(6))
                    """, id, "due" + id + "@test.local", "사용자" + id);
        }
        jdbc.update("""
                INSERT IGNORE INTO teams (id, name, owner_id, created_at, updated_at)
                VALUES (77, '알림 팀', 1, NOW(6), NOW(6))
                """);
        jdbc.update("""
                INSERT IGNORE INTO projects (id, team_id, name, status, created_by, created_at, updated_at)
                VALUES (77, 77, '알림 프로젝트', 'IN_PROGRESS', 1, NOW(6), NOW(6))
                """);
        jdbc.update("delete from task_due_reminder_logs");
        jdbc.update("delete from tasks where project_id = 77");
        long due = insertTask("기획서", "2026-12-09", "TODO", 1L, 2L);
        insertTask("이미 끝남", "2026-12-09", "DONE", 1L);
        insertTask("모레 마감", "2026-12-10", "TODO", 1L);
        insertTask("담당자 없음", "2026-12-09", "TODO");

        assertThat(taskDue.sendDueTomorrow()).isEqualTo(1);
        assertThat(taskDue.sendDueTomorrow()).isZero();

        List<Notification> all = repository.findAll();
        assertThat(all).hasSize(2).allSatisfy(n -> {
            assertThat(n.getType()).isEqualTo(NotificationType.DUE_SOON);
            assertThat(n.getTargetId()).isEqualTo(due);
            assertThat(n.getMessage()).isEqualTo("'기획서' 작업 마감이 내일(12/9)입니다.");
        });
        assertThat(NotificationResponse.from(all.getFirst()).link()).isEqualTo("/projects/77/tasks?taskId=" + due);
    }

    private long insertTask(String title, String dueDate, String status, Long... assignees) {
        jdbc.update("""
                INSERT INTO tasks (project_id, title, status, priority, due_date, progress, sort_order, created_by,
                                   version, created_at, updated_at)
                VALUES (77, ?, ?, 'MEDIUM', ?, 0, 0, 1, 0, NOW(6), NOW(6))
                """, title, status, dueDate);
        long id = jdbc.queryForObject("select max(id) from tasks", Long.class);
        for (Long userId : assignees) {
            jdbc.update("""
                    INSERT INTO task_assignees (task_id, user_id, assigned_at, created_at, updated_at)
                    VALUES (?, ?, NOW(6), NOW(6), NOW(6))
                    """, id, userId);
        }
        return id;
    }
}
