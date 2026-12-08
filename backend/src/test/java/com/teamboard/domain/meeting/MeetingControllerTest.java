package com.teamboard.domain.meeting;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.teamboard.TestcontainersConfig;
import com.teamboard.domain.meeting.support.MeetingAccess;
import com.teamboard.domain.meeting.support.MeetingNotifier;
import com.teamboard.domain.meeting.support.MeetingRole;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class MeetingControllerTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    MeetingRepository repository;
    @MockitoBean
    MeetingAccess access;
    @MockitoBean
    MeetingNotifier notifier;

    @BeforeEach
    void setUp() {
        when(access.currentUserId()).thenReturn(1L);
        when(access.require(anyLong(), any())).thenReturn(MeetingRole.EDITOR);
        when(access.nonMembers(anyLong(), anyCollection())).thenReturn(Set.of());
    }

    @AfterEach
    void tearDown() {
        repository.deleteAll();
    }

    @Test
    @DisplayName("로그인하지 않으면 401")
    void requiresAuth() throws Exception {
        mvc.perform(get("/api/v1/projects/1/meetings?from=2026-12-01T00:00:00&to=2027-01-01T00:00:00"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("등록 → 목록 → 응답, 그리고 오류는 {code, message, details} 형식")
    void flow() throws Exception {
        mvc.perform(post("/api/v1/projects/1/meetings").with(user("1")).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"스프린트 회의","startAt":"2026-12-07T10:00:00","endAt":"2026-12-07T10:30:00",
                                 "recurrence":{"frequency":"WEEKLY","daysOfWeek":["MONDAY","THURSDAY"],"until":"2026-12-17"},
                                 "attendeeIds":[1,2]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.recurrence.rrule").value("FREQ=WEEKLY;BYDAY=MO,TH"))
                .andExpect(jsonPath("$.attendees.length()").value(2));

        mvc.perform(get("/api/v1/projects/1/meetings?from=2026-12-01T00:00:00&to=2027-01-01T00:00:00").with(user("1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[1].startAt").value("2026-12-10T10:00:00"))
                .andExpect(jsonPath("$[1].myResponse").value("PENDING"));

        Long id = repository.findAll().getFirst().getId();
        mvc.perform(put("/api/v1/projects/1/meetings/" + id + "/response").with(user("1"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"response\":\"ACCEPTED\"}"))
                .andExpect(status().isOk());

        mvc.perform(patch("/api/v1/projects/1/meetings/" + id + "?scope=ALL").with(user("1"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"x\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.details.version").exists());

        mvc.perform(patch("/api/v1/projects/1/meetings/" + id + "?scope=ALL").with(user("1"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"version\":999,\"title\":\"x\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEETING_CONFLICT"))
                .andExpect(jsonPath("$.details.currentVersion").isNumber());

        mvc.perform(get("/api/v1/projects/1/meetings/9999").with(user("1")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MEETING_NOT_FOUND"));
    }
}
