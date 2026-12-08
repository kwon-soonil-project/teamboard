package com.teamboard.domain.meeting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.teamboard.TestcontainersConfig;

/** 실제 프로젝트 권한(project_members)과 알림 저장까지 거치는 API 테스트. */
@SpringBootTest(properties = "teamboard.notification.meeting-reminder.enabled=false")
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class MeetingControllerTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    MeetingRepository repository;
    @Autowired
    JdbcTemplate jdbc;

    MeetingFixture f;
    String base;

    @BeforeEach
    void setUp() {
        f = MeetingFixture.create(jdbc);
        member(f.me(), "EDITOR");
        member(f.other(), "VIEWER");
        base = "/api/v1/projects/" + f.projectId() + "/meetings";
    }

    @AfterEach
    void tearDown() {
        repository.deleteAll();
    }

    void member(long userId, String role) {
        jdbc.update("""
                insert into project_members (project_id, user_id, role, created_at, updated_at)
                values (?, ?, ?, now(6), now(6))""", f.projectId(), userId, role);
    }

    static RequestPostProcessor as(long userId) {
        return user(String.valueOf(userId));
    }

    String createBody(long... attendees) {
        StringBuilder ids = new StringBuilder();
        for (long id : attendees) {
            ids.append(ids.isEmpty() ? "" : ",").append(id);
        }
        return """
                {"title":"스프린트 회의","startAt":"2026-12-07T10:00:00","endAt":"2026-12-07T10:30:00",
                 "recurrence":{"frequency":"WEEKLY","daysOfWeek":["MONDAY","THURSDAY"],"until":"2026-12-17"},
                 "attendeeIds":[%s]}""".formatted(ids);
    }

    long notifications(long userId, String type) {
        return jdbc.queryForObject("select count(*) from notifications where user_id = ? and type = ?",
                Long.class, userId, type);
    }

    @Test
    @DisplayName("로그인하지 않으면 401, 프로젝트 멤버가 아니면 404, 뷰어는 등록 불가(403)")
    void permissions() throws Exception {
        mvc.perform(get(base + "?from=2026-12-01T00:00:00&to=2027-01-01T00:00:00"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(base + "?from=2026-12-01T00:00:00&to=2027-01-01T00:00:00").with(as(f.outsider())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROJECT_NOT_FOUND"));
        mvc.perform(post(base).with(as(f.other())).contentType(MediaType.APPLICATION_JSON).content(createBody()))
                .andExpect(status().isForbidden());
        mvc.perform(post(base).with(as(f.me())).contentType(MediaType.APPLICATION_JSON)
                        .content(createBody(f.me(), f.outsider())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MEETING_ATTENDEE_NOT_MEMBER"));
    }

    @Test
    @DisplayName("등록 → 초대 알림 → 목록 → 응답 → 회차 취소 알림, 오류는 {code, message, details}")
    void flow() throws Exception {
        mvc.perform(post(base).with(as(f.me())).contentType(MediaType.APPLICATION_JSON)
                        .content(createBody(f.me(), f.other())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.recurrence.rrule").value("FREQ=WEEKLY;BYDAY=MO,TH"))
                .andExpect(jsonPath("$.attendees.length()").value(2));
        assertThat(notifications(f.other(), "MEETING_INVITED")).isEqualTo(1);
        assertThat(notifications(f.me(), "MEETING_INVITED")).as("만든 사람은 빠짐").isZero();

        mvc.perform(get(base + "?from=2026-12-01T00:00:00&to=2027-01-01T00:00:00").with(as(f.other())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[1].startAt").value("2026-12-10T10:00:00"))
                .andExpect(jsonPath("$[1].myResponse").value("PENDING"));

        Long id = repository.findAll().getFirst().getId();
        mvc.perform(put(base + "/" + id + "/response").with(as(f.other()))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"response\":\"ACCEPTED\"}"))
                .andExpect(status().isOk());

        mvc.perform(delete(base + "/" + id + "?scope=THIS&occurrence=2026-12-10T10:00:00").with(as(f.me())))
                .andExpect(status().isNoContent());
        assertThat(notifications(f.other(), "MEETING_CANCELLED")).isEqualTo(1);

        mvc.perform(patch(base + "/" + id + "?scope=ALL").with(as(f.me()))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"x\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.details.fields.version").exists());

        mvc.perform(patch(base + "/" + id + "?scope=ALL").with(as(f.me()))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"version\":999,\"title\":\"x\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEETING_CONFLICT"))
                .andExpect(jsonPath("$.details.currentVersion").isNumber());

        mvc.perform(get(base + "/9999").with(as(f.me())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MEETING_NOT_FOUND"));
    }
}
