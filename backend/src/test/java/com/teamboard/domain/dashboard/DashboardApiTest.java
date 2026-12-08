package com.teamboard.domain.dashboard;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import com.teamboard.TestcontainersConfig;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class DashboardApiTest {

    /** 2026-12-09 수요일 → 이번 주 12-07(월) ~ 12-13(일) */
    static final String TODAY = "2026-12-09";

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    long manager;
    long editor;
    long viewer;
    long outsider;
    long project;

    @BeforeEach
    void setUp() {
        manager = newUser("관리자");
        editor = newUser("편집자");
        viewer = newUser("뷰어");
        outsider = newUser("외부인");
        jdbc.update("insert into teams (name, owner_id, created_at, updated_at) values ('팀', ?, now(6), now(6))",
                manager);
        long team = lastId();
        jdbc.update("""
                insert into projects (team_id, name, status, created_by, created_at, updated_at)
                values (?, '대시보드 프로젝트', 'IN_PROGRESS', ?, now(6), now(6))""", team, manager);
        project = lastId();
        member(manager, "MANAGER");
        member(editor, "EDITOR");
        member(viewer, "VIEWER");
    }

    @Test
    @DisplayName("진척률·이번 주 마감·지연·멤버별 작업 수를 집계한다")
    void taskSummary() throws Exception {
        task("이번 주 A", "TODO", "2026-12-10", manager);
        task("이번 주 B", "IN_PROGRESS", "2026-12-13", manager, editor);
        task("다음 주", "TODO", "2026-12-14");
        task("지연", "TODO", "2026-12-05", editor);
        task("끝난 지난 작업", "DONE", "2026-12-08", manager);
        task("마감 없음", "TODO", null);

        mvc.perform(get("/api/v1/projects/{p}/dashboard", project).param("date", TODAY)
                .with(user(String.valueOf(viewer))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weekStart").value("2026-12-07"))
                .andExpect(jsonPath("$.weekEnd").value("2026-12-13"))
                .andExpect(jsonPath("$.progress.total").value(6))
                .andExpect(jsonPath("$.progress.done").value(1))
                .andExpect(jsonPath("$.progress.percent").value(17))
                .andExpect(jsonPath("$.progress.byStatus.TODO").value(4))
                .andExpect(jsonPath("$.progress.byStatus.REVIEW").value(0))
                .andExpect(jsonPath("$.dueThisWeek.total").value(2))
                .andExpect(jsonPath("$.dueThisWeek.items[*].title", contains("이번 주 A", "이번 주 B")))
                .andExpect(jsonPath("$.dueThisWeek.items[1].assignees", hasSize(2)))
                .andExpect(jsonPath("$.dueThisWeek.items[0].assignees[0].name").value("관리자"))
                .andExpect(jsonPath("$.overdue.total").value(1))
                .andExpect(jsonPath("$.overdue.items[0].title").value("지연"))
                .andExpect(jsonPath("$.unassignedOpenTasks").value(2))
                .andExpect(jsonPath("$.members", hasSize(3)))
                .andExpect(jsonPath("$.members[0].name").value("관리자"))
                .andExpect(jsonPath("$.members[0].todo").value(1))
                .andExpect(jsonPath("$.members[0].inProgress").value(1))
                .andExpect(jsonPath("$.members[0].done").value(1))
                .andExpect(jsonPath("$.members[0].overdue").value(0))
                .andExpect(jsonPath("$.members[0].open").value(2))
                .andExpect(jsonPath("$.members[1].overdue").value(1))
                .andExpect(jsonPath("$.members[2].open").value(0))
                .andExpect(jsonPath("$.nextMilestone").value(nullValue()));
    }

    @Test
    @DisplayName("최근 문서(삭제 제외)와 앞으로 2주 안의 회의를 보여 준다")
    void documentsAndMeetings() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        doc("오래된 문서", now.minusDays(3), null);
        doc("지운 문서", now.minusMinutes(1), now);
        doc("최근 문서", now.minusHours(1), null);
        meeting("지난 회의", now.minusDays(2));
        meeting("다음 회의", now.plusDays(2));
        meeting("먼 회의", now.plusDays(20));
        jdbc.update("""
                insert into milestones (project_id, name, due_date, status, created_by, created_at, updated_at)
                values (?, '베타', ?, 'OPEN', ?, now(6), now(6))""", project, LocalDate.of(2026, 12, 20), manager);

        mvc.perform(get("/api/v1/projects/{p}/dashboard", project).param("date", TODAY)
                .with(user(String.valueOf(editor))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recentDocuments[*].title", contains("최근 문서", "오래된 문서")))
                .andExpect(jsonPath("$.recentDocuments[0].lastEditorName").value("편집자"))
                .andExpect(jsonPath("$.upcomingMeetings[*].title", contains("다음 회의")))
                .andExpect(jsonPath("$.nextMilestone.name").value("베타"));
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 404")
    void outsiderCannotSee() throws Exception {
        mvc.perform(get("/api/v1/projects/{p}/dashboard", project).with(user(String.valueOf(outsider))))
                .andExpect(status().isNotFound());
    }

    private long newUser(String name) {
        jdbc.update("""
                insert into users (email, name, status, created_at, updated_at)
                values (?, ?, 'ACTIVE', now(6), now(6))""", UUID.randomUUID() + "@test.local", name);
        return lastId();
    }

    private void member(long userId, String role) {
        jdbc.update("""
                insert into project_members (project_id, user_id, role, created_at, updated_at)
                values (?, ?, ?, now(6), now(6))""", project, userId, role);
    }

    private void task(String title, String status, String due, long... assignees) {
        jdbc.update("""
                insert into tasks (project_id, title, status, due_date, created_by, created_at, updated_at)
                values (?, ?, ?, ?, ?, now(6), now(6))""", project, title, status,
                due == null ? null : LocalDate.parse(due), manager);
        long taskId = lastId();
        for (long a : assignees) {
            jdbc.update("""
                    insert into task_assignees (task_id, user_id, assigned_at, created_at, updated_at)
                    values (?, ?, now(6), now(6), now(6))""", taskId, a);
        }
    }

    private void doc(String title, LocalDateTime contentUpdatedAt, LocalDateTime deletedAt) {
        jdbc.update("""
                insert into documents (project_id, title, category, author_id, last_editor_id, content_updated_at,
                                       deleted_at, created_at, updated_at)
                values (?, ?, 'PLAN', ?, ?, ?, ?, now(6), now(6))""", project, title, manager, editor,
                Timestamp.valueOf(contentUpdatedAt), deletedAt == null ? null : Timestamp.valueOf(deletedAt));
    }

    private void meeting(String title, LocalDateTime startAt) {
        jdbc.update("""
                insert into meetings (project_id, title, start_at, end_at, created_by, created_at, updated_at)
                values (?, ?, ?, ?, ?, now(6), now(6))""", project, title, Timestamp.valueOf(startAt),
                Timestamp.valueOf(startAt.plusHours(1)), manager);
    }

    private long lastId() {
        return jdbc.queryForObject("select last_insert_id()", Long.class);
    }
}
