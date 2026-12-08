package com.teamboard.domain.activity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;
import com.teamboard.TestcontainersConfig;
import com.teamboard.domain.notification.NotificationService;
import com.teamboard.domain.project.ProjectRole;
import com.teamboard.domain.project.permission.ProjectAccess;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;
import com.teamboard.global.realtime.ProjectEventPublisher;
import com.teamboard.global.realtime.ProjectEventTypes;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class ActivityApiTest {

    static final long PROJECT = 30L;
    static final long EDITOR = 51L;
    static final long AGENT = 52L;
    static final long OUTSIDER = 53L;

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;
    @MockitoBean
    ProjectAccess projectAccess;
    @MockitoBean
    ProjectEventPublisher eventPublisher;
    @MockitoBean
    NotificationService notificationService;

    final Map<Long, ProjectRole> roles = new HashMap<>();

    @BeforeEach
    void setUp() {
        jdbc.update("""
                INSERT IGNORE INTO users (id, email, name, account_type, status, created_at, updated_at)
                VALUES (51, 'act-editor@test.local', '편집자', 'HUMAN', 'ACTIVE', NOW(6), NOW(6)),
                       (52, 'act-agent@test.local', '정리봇', 'AGENT', 'ACTIVE', NOW(6), NOW(6)),
                       (53, 'act-out@test.local', '외부인', 'HUMAN', 'ACTIVE', NOW(6), NOW(6))
                """);
        jdbc.update("""
                INSERT IGNORE INTO teams (id, name, owner_id, created_at, updated_at)
                VALUES (30, '활동 팀', 51, NOW(6), NOW(6))
                """);
        jdbc.update("""
                INSERT IGNORE INTO projects (id, team_id, name, status, created_by, created_at, updated_at)
                VALUES (30, 30, '활동 프로젝트', 'IN_PROGRESS', 51, NOW(6), NOW(6))
                """);
        jdbc.update("""
                INSERT IGNORE INTO project_members (project_id, user_id, role, created_at, updated_at)
                VALUES (30, 51, 'EDITOR', NOW(6), NOW(6)), (30, 52, 'EDITOR', NOW(6), NOW(6))
                """);
        jdbc.update("DELETE FROM activity_logs WHERE project_id = ?", PROJECT);
        jdbc.update("DELETE FROM comments WHERE project_id = ?", PROJECT);
        jdbc.update("DELETE FROM tasks WHERE project_id = ?", PROJECT);

        roles.clear();
        roles.put(EDITOR, ProjectRole.EDITOR);
        roles.put(AGENT, ProjectRole.EDITOR);
        when(projectAccess.findRole(anyLong(), anyLong())).thenAnswer(inv -> inv.<Long>getArgument(0) == PROJECT
                ? Optional.ofNullable(roles.get(inv.<Long>getArgument(1)))
                : Optional.empty());
        when(projectAccess.require(anyLong(), anyLong(), any())).thenAnswer(inv -> {
            Optional<ProjectRole> role = projectAccess.findRole(inv.getArgument(0), inv.getArgument(1));
            if (role.isEmpty()) {
                throw new ApiException(ErrorCode.PROJECT_NOT_FOUND, "not found");
            }
            if (!role.get().atLeast(inv.getArgument(2))) {
                throw new ApiException(ErrorCode.FORBIDDEN, "forbidden");
            }
            return role.get();
        });
    }

    ResultActions call(long userId, MockHttpServletRequestBuilder req) throws Exception {
        return mvc.perform(req.with(user(String.valueOf(userId))));
    }

    String json(long userId, MockHttpServletRequestBuilder req, String body) throws Exception {
        return call(userId, req.contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString();
    }

    @Test
    @DisplayName("작업 생성·수정·상태 변경·삭제가 최신순 활동으로 남고, 잦은 수정은 한 줄로 합쳐진다")
    void taskLifecycle() throws Exception {
        String created = json(EDITOR, post("/api/v1/projects/{p}/tasks", PROJECT), """
                {"title":"로그인 API"}
                """);
        long taskId = ((Number) JsonPath.read(created, "$.id")).longValue();
        int version = JsonPath.read(created, "$.version");

        String updated = json(EDITOR, patch("/api/v1/projects/{p}/tasks/{t}", PROJECT, taskId),
                "{\"title\":\"로그인 API v2\",\"version\":" + version + "}");
        version = JsonPath.read(updated, "$.version");
        updated = json(EDITOR, patch("/api/v1/projects/{p}/tasks/{t}", PROJECT, taskId),
                "{\"priority\":\"HIGH\",\"version\":" + version + "}");
        version = JsonPath.read(updated, "$.version");
        // 같은 칸 안 순서만 바꾸면 기록하지 않음
        updated = json(EDITOR, patch("/api/v1/projects/{p}/tasks/{t}/status", PROJECT, taskId),
                "{\"status\":\"TODO\",\"sortOrder\":5,\"version\":" + version + "}");
        version = JsonPath.read(updated, "$.version");
        json(EDITOR, patch("/api/v1/projects/{p}/tasks/{t}/status", PROJECT, taskId),
                "{\"status\":\"DONE\",\"version\":" + version + "}");
        call(EDITOR, delete("/api/v1/projects/{p}/tasks/{t}", PROJECT, taskId)).andExpect(status().isNoContent());

        call(EDITOR, get("/api/v1/projects/{p}/activities", PROJECT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(4)))
                .andExpect(jsonPath("$.items[0].action").value("TASK_DELETED"))
                .andExpect(jsonPath("$.items[1].action").value("TASK_STATUS_CHANGED"))
                .andExpect(jsonPath("$.items[1].detail").value("DONE"))
                .andExpect(jsonPath("$.items[1].summary").value("작업 상태를 '완료'로 바꿨습니다"))
                .andExpect(jsonPath("$.items[2].action").value("TASK_UPDATED"))
                .andExpect(jsonPath("$.items[2].targetTitle").value("로그인 API v2"))
                .andExpect(jsonPath("$.items[3].action").value("TASK_CREATED"))
                .andExpect(jsonPath("$.items[3].targetType").value("TASK"))
                .andExpect(jsonPath("$.items[3].targetId").value(taskId))
                .andExpect(jsonPath("$.items[3].actor.name").value("편집자"))
                .andExpect(jsonPath("$.items[3].actor.accountType").value("HUMAN"))
                .andExpect(jsonPath("$.nextCursor").value(nullValue()));

        verify(eventPublisher, atLeastOnce()).publish(eq(PROJECT), eq(ProjectEventTypes.ACTIVITY_CREATED), anyLong(),
                any(), eq(EDITOR), argThat(p -> p instanceof ActivityResponse r && r.summary() != null));
    }

    @Test
    @DisplayName("에이전트가 한 일은 actor.accountType 이 AGENT 로 나온다")
    void agentActor() throws Exception {
        json(AGENT, post("/api/v1/projects/{p}/tasks", PROJECT), "{\"title\":\"회의록 요약\"}");

        call(EDITOR, get("/api/v1/projects/{p}/activities", PROJECT))
                .andExpect(jsonPath("$.items[0].actor.id").value(AGENT))
                .andExpect(jsonPath("$.items[0].actor.name").value("정리봇"))
                .andExpect(jsonPath("$.items[0].actor.accountType").value("AGENT"));
    }

    @Test
    @DisplayName("before 커서로 다음 페이지를 읽고, 대상·사람으로 거를 수 있다")
    void paginationAndFilters() throws Exception {
        for (int i = 1; i <= 3; i++) {
            json(i == 3 ? AGENT : EDITOR, post("/api/v1/projects/{p}/tasks", PROJECT), "{\"title\":\"작업" + i + "\"}");
        }
        String first = call(EDITOR, get("/api/v1/projects/{p}/activities?size=2", PROJECT))
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].targetTitle").value("작업3"))
                .andReturn().getResponse().getContentAsString();
        Number cursor = JsonPath.read(first, "$.nextCursor");
        assertThat(cursor).isNotNull();
        call(EDITOR, get("/api/v1/projects/{p}/activities?size=2&before=" + cursor, PROJECT))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].targetTitle").value("작업1"))
                .andExpect(jsonPath("$.nextCursor").value(nullValue()));

        call(EDITOR, get("/api/v1/projects/{p}/activities?actorId=" + AGENT, PROJECT))
                .andExpect(jsonPath("$.items", hasSize(1)));
        call(EDITOR, get("/api/v1/projects/{p}/activities?targetType=DOCUMENT", PROJECT))
                .andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    @DisplayName("내 모든 프로젝트 활동은 프로젝트 이름과 함께, 멤버가 아니면 프로젝트 활동을 볼 수 없다")
    void myFeedAndPermission() throws Exception {
        json(EDITOR, post("/api/v1/projects/{p}/tasks", PROJECT), "{\"title\":\"대시보드\"}");

        call(EDITOR, get("/api/v1/activities"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].projectName").value("활동 프로젝트"))
                .andExpect(jsonPath("$.items[0].targetTitle").value("대시보드"));
        call(OUTSIDER, get("/api/v1/activities")).andExpect(jsonPath("$.items", hasSize(0)));
        call(OUTSIDER, get("/api/v1/projects/{p}/activities", PROJECT)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("작업에 댓글을 달면 그 작업을 대상으로 한 활동이 남는다")
    void commentOnTask() throws Exception {
        String created = json(EDITOR, post("/api/v1/projects/{p}/tasks", PROJECT), "{\"title\":\"리뷰 대상\"}");
        long taskId = ((Number) JsonPath.read(created, "$.id")).longValue();
        json(AGENT, post("/api/v1/projects/{p}/comments", PROJECT),
                "{\"targetType\":\"TASK\",\"targetId\":" + taskId + ",\"content\":\"확인했습니다\"}");

        call(EDITOR, get("/api/v1/projects/{p}/activities?targetType=TASK&targetId=" + taskId, PROJECT))
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].action").value("TASK_COMMENTED"))
                .andExpect(jsonPath("$.items[0].summary").value("작업에 댓글을 남겼습니다"))
                .andExpect(jsonPath("$.items[0].targetTitle").value("리뷰 대상"))
                .andExpect(jsonPath("$.items[0].actor.accountType").value("AGENT"));
    }
}
