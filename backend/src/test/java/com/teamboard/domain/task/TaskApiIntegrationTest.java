package com.teamboard.domain.task;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.clearInvocations;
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
import com.teamboard.domain.milestone.MilestoneRepository;
import com.teamboard.domain.notification.NotificationService;
import com.teamboard.domain.notification.NotificationType;
import com.teamboard.domain.project.ProjectRole;
import com.teamboard.domain.project.permission.ProjectAccess;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;
import com.teamboard.global.realtime.ProjectEventPublisher;
import com.teamboard.global.realtime.ProjectEventTypes;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class TaskApiIntegrationTest {

    static final long PROJECT = 10L;
    static final long MANAGER = 1L;
    static final long EDITOR = 2L;
    static final long VIEWER = 3L;
    static final long OTHER_EDITOR = 4L;
    static final long OUTSIDER = 99L;

    @Autowired
    MockMvc mvc;
    @Autowired
    TaskRepository taskRepository;
    @Autowired
    MilestoneRepository milestoneRepository;

    @MockitoBean
    ProjectAccess projectAccess;
    @MockitoBean
    ProjectEventPublisher eventPublisher;
    @MockitoBean
    NotificationService notificationService;
    @Autowired
    JdbcTemplate jdbc;

    final Map<Long, ProjectRole> roles = new HashMap<>();

    @BeforeEach
    void setUp() {
        // FK와 이름 표시를 위해 고정 id 사용자 1~4, 팀 1, 프로젝트 PROJECT를 둡니다. (권한은 ProjectAccess 목으로 정합니다)
        for (long id = 1; id <= 4; id++) {
            jdbc.update("""
                    INSERT IGNORE INTO users (id, email, name, status, created_at, updated_at)
                    VALUES (?, ?, ?, 'ACTIVE', NOW(6), NOW(6))
                    """, id, "user" + id + "@test.local", "사용자" + id);
        }
        jdbc.update("""
                INSERT IGNORE INTO teams (id, name, owner_id, created_at, updated_at)
                VALUES (1, '테스트 팀', 1, NOW(6), NOW(6))
                """);
        jdbc.update("""
                INSERT IGNORE INTO projects (id, team_id, name, status, created_by, created_at, updated_at)
                VALUES (?, 1, '테스트 프로젝트', 'IN_PROGRESS', 1, NOW(6), NOW(6))
                """, PROJECT);
        taskRepository.deleteAll();
        milestoneRepository.deleteAll();
        jdbc.update("DELETE FROM labels");
        jdbc.update("DELETE FROM documents");
        roles.clear();
        roles.put(MANAGER, ProjectRole.MANAGER);
        roles.put(EDITOR, ProjectRole.EDITOR);
        roles.put(VIEWER, ProjectRole.VIEWER);
        roles.put(OTHER_EDITOR, ProjectRole.EDITOR);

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

    ResultActions call(long userId, MockHttpServletRequestBuilder req, String json) throws Exception {
        return call(userId, req.contentType(MediaType.APPLICATION_JSON).content(json));
    }

    long createTask(long userId, String json) throws Exception {
        String body = call(userId, post("/api/v1/projects/{p}/tasks", PROJECT), json)
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    @Test
    @DisplayName("작업을 담당자 여러 명과 함께 만들고, 새 담당자에게 알림·변경 이벤트를 보낸다")
    void createWithAssignees() throws Exception {
        call(EDITOR, post("/api/v1/projects/{p}/tasks", PROJECT), """
                {"title":"  API 설계  ","startDate":"2026-12-01","dueDate":"2026-12-05","assigneeIds":[1,2,2]}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("API 설계"))
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.priority").value("MEDIUM"))
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.createdBy").value((int) EDITOR))
                .andExpect(jsonPath("$.assigneeIds", contains(1, 2)))
                .andExpect(jsonPath("$.assignees[*].name", contains("사용자1", "사용자2")));

        verify(eventPublisher).publish(eq(PROJECT), eq(ProjectEventTypes.TASK_CREATED), anyLong(), eq(0L),
                eq(EDITOR), any());
        verify(notificationService).send(argThat(r -> r.recipientIds().size() == 2 && r.actorId() == EDITOR));
    }

    @Test
    @DisplayName("입력 검증: 제목 없음, 마감일 < 시작일, 멤버가 아닌 담당자는 400")
    void validation() throws Exception {
        call(EDITOR, post("/api/v1/projects/{p}/tasks", PROJECT), "{\"title\":\" \"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        call(EDITOR, post("/api/v1/projects/{p}/tasks", PROJECT),
                "{\"title\":\"a\",\"startDate\":\"2026-12-05\",\"dueDate\":\"2026-12-01\"}")
                .andExpect(status().isBadRequest());
        call(EDITOR, post("/api/v1/projects/{p}/tasks", PROJECT), "{\"title\":\"a\",\"assigneeIds\":[99]}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.field").value("assigneeIds"));
    }

    @Test
    @DisplayName("권한: VIEWER는 생성 403, 멤버가 아니면 404")
    void permissions() throws Exception {
        call(VIEWER, post("/api/v1/projects/{p}/tasks", PROJECT), "{\"title\":\"a\"}")
                .andExpect(status().isForbidden());
        call(OUTSIDER, get("/api/v1/projects/{p}/tasks", PROJECT)).andExpect(status().isNotFound());
        call(VIEWER, get("/api/v1/projects/{p}/tasks", PROJECT)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("옛 version으로 수정하면 409와 최신 작업을 돌려준다")
    void optimisticLock() throws Exception {
        long id = createTask(EDITOR, "{\"title\":\"a\"}");
        call(EDITOR, patch("/api/v1/projects/{p}/tasks/{t}", PROJECT, id), "{\"version\":0,\"title\":\"b\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));

        call(OTHER_EDITOR, patch("/api/v1/projects/{p}/tasks/{t}", PROJECT, id), "{\"version\":0,\"title\":\"c\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TASK_CONFLICT"))
                .andExpect(jsonPath("$.details.current.title").value("b"))
                .andExpect(jsonPath("$.details.current.version").value(1));

        call(EDITOR, patch("/api/v1/projects/{p}/tasks/{t}", PROJECT, id), "{\"title\":\"d\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("PATCH: 빠진 필드는 그대로, null을 보낸 필드는 비운다. 담당자만 바꿔도 version이 오른다")
    void partialUpdate() throws Exception {
        long id = createTask(EDITOR, """
                {"title":"a","description":"설명","startDate":"2026-12-01","dueDate":"2026-12-05","assigneeIds":[1]}
                """);
        call(EDITOR, patch("/api/v1/projects/{p}/tasks/{t}", PROJECT, id), "{\"version\":0,\"dueDate\":null}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueDate").value(nullValue()))
                .andExpect(jsonPath("$.startDate").value("2026-12-01"))
                .andExpect(jsonPath("$.description").value("설명"));

        call(EDITOR, patch("/api/v1/projects/{p}/tasks/{t}", PROJECT, id), "{\"version\":1,\"assigneeIds\":[2,3]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(2))
                .andExpect(jsonPath("$.assigneeIds", containsInAnyOrder(2, 3)));
    }

    @Test
    @DisplayName("칸반 이동: DONE이면 진행률 100")
    void move() throws Exception {
        long id = createTask(EDITOR, "{\"title\":\"a\"}");
        call(EDITOR, patch("/api/v1/projects/{p}/tasks/{t}/status", PROJECT, id),
                "{\"version\":0,\"status\":\"DONE\",\"sortOrder\":1.5}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"))
                .andExpect(jsonPath("$.progress").value(100))
                .andExpect(jsonPath("$.sortOrder").value(1.5));
        verify(eventPublisher).publish(eq(PROJECT), eq(ProjectEventTypes.TASK_MOVED), eq(id), eq(1L), eq(EDITOR),
                any());
    }

    @Test
    @DisplayName("담당한 작업의 상태를 다른 사람이 바꾸면 담당자에게 알린다 (바꾼 본인 제외)")
    void statusChangeNotifiesAssignees() throws Exception {
        long id = createTask(EDITOR, "{\"title\":\"보고서\",\"assigneeIds\":[1,3]}");
        clearInvocations(notificationService);

        call(MANAGER, patch("/api/v1/projects/{p}/tasks/{t}/status", PROJECT, id),
                "{\"version\":0,\"status\":\"IN_PROGRESS\"}").andExpect(status().isOk());
        verify(notificationService).send(argThat(r -> r.type() == NotificationType.TASK_STATUS_CHANGED
                && r.recipientIds().equals(java.util.Set.of(3L)) && r.actorId() == MANAGER
                && r.message().equals("'보고서' 작업 상태가 '진행 중'으로 바뀌었습니다.")));

        clearInvocations(notificationService);
        call(MANAGER, patch("/api/v1/projects/{p}/tasks/{t}/status", PROJECT, id),
                "{\"version\":1,\"status\":\"IN_PROGRESS\",\"sortOrder\":3}").andExpect(status().isOk());
        verify(notificationService, never()).send(any()); // 같은 칸 안 이동은 알리지 않음
    }

    @Test
    @DisplayName("삭제: EDITOR는 본인 작업만, MANAGER는 모두. 하위 작업도 함께 지운다")
    void deleteRules() throws Exception {
        long parent = createTask(EDITOR, "{\"title\":\"상위\"}");
        long child = createTask(EDITOR, "{\"title\":\"하위\",\"parentId\":" + parent + "}");
        call(EDITOR, post("/api/v1/projects/{p}/tasks", PROJECT), "{\"title\":\"손자\",\"parentId\":" + child + "}")
                .andExpect(status().isBadRequest());

        call(OTHER_EDITOR, delete("/api/v1/projects/{p}/tasks/{t}", PROJECT, parent))
                .andExpect(status().isForbidden());
        call(MANAGER, delete("/api/v1/projects/{p}/tasks/{t}", PROJECT, parent))
                .andExpect(status().isNoContent());
        call(EDITOR, get("/api/v1/projects/{p}/tasks/{t}", PROJECT, child)).andExpect(status().isNotFound());
        verify(eventPublisher).publish(eq(PROJECT), eq(ProjectEventTypes.TASK_DELETED), eq(parent), eq(null),
                eq(MANAGER), eq(Map.of("deletedIds", java.util.List.of(parent, child))));
    }

    @Test
    @DisplayName("목록 필터: 담당자·상태·기간")
    void listFilters() throws Exception {
        createTask(EDITOR, "{\"title\":\"12월 초\",\"startDate\":\"2026-12-01\",\"dueDate\":\"2026-12-03\",\"assigneeIds\":[1]}");
        createTask(EDITOR, "{\"title\":\"12월 말\",\"dueDate\":\"2026-12-28\",\"assigneeIds\":[1,2]}");
        createTask(EDITOR, "{\"title\":\"날짜 없음\",\"status\":\"DONE\"}");

        call(VIEWER, get("/api/v1/projects/{p}/tasks?assigneeId=1", PROJECT)).andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[1].assignees[*].name", contains("사용자1", "사용자2")));
        call(VIEWER, get("/api/v1/projects/{p}/tasks?status=DONE", PROJECT))
                .andExpect(jsonPath("$[0].title").value("날짜 없음"));
        call(VIEWER, get("/api/v1/projects/{p}/tasks?from=2026-12-02&to=2026-12-10", PROJECT))
                .andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].title").value("12월 초"));
        call(VIEWER, get("/api/v1/projects/{p}/tasks", PROJECT))
                .andExpect(jsonPath("$[*].title", contains("12월 초", "12월 말", "날짜 없음")));

        call(MANAGER, get("/api/v1/users/me/tasks")).andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    @DisplayName("마일스톤: 진행률 계산, 409, 삭제하면 작업은 남고 연결만 끊긴다(작업 version 증가)")
    void milestones() throws Exception {
        String body = call(EDITOR, post("/api/v1/projects/{p}/milestones", PROJECT),
                "{\"name\":\"1차 발표\",\"dueDate\":\"2026-12-20\"}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long ms = ((Number) JsonPath.read(body, "$.id")).longValue();

        long t1 = createTask(EDITOR, "{\"title\":\"a\",\"milestoneId\":" + ms + ",\"status\":\"DONE\"}");
        createTask(EDITOR, "{\"title\":\"b\",\"milestoneId\":" + ms + "}");
        call(EDITOR, post("/api/v1/projects/{p}/tasks", PROJECT), "{\"title\":\"c\",\"milestoneId\":12345}")
                .andExpect(status().isBadRequest()); // 없는 마일스톤
        call(VIEWER, get("/api/v1/projects/{p}/milestones", PROJECT))
                .andExpect(jsonPath("$[0].taskCount").value(2))
                .andExpect(jsonPath("$[0].doneTaskCount").value(1))
                .andExpect(jsonPath("$[0].progress").value(50));

        call(EDITOR, patch("/api/v1/projects/{p}/milestones/{m}", PROJECT, ms), "{\"version\":0,\"status\":\"CLOSED\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CLOSED"));
        call(EDITOR, patch("/api/v1/projects/{p}/milestones/{m}", PROJECT, ms), "{\"version\":0,\"name\":\"x\"}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("MILESTONE_CONFLICT"));

        call(EDITOR, delete("/api/v1/projects/{p}/milestones/{m}", PROJECT, ms)).andExpect(status().isForbidden());
        call(MANAGER, delete("/api/v1/projects/{p}/milestones/{m}", PROJECT, ms)).andExpect(status().isNoContent());
        call(VIEWER, get("/api/v1/projects/{p}/tasks/{t}", PROJECT, t1))
                .andExpect(jsonPath("$.milestoneId").value(nullValue()))
                .andExpect(jsonPath("$.version").value(1));
    }

    @Test
    @DisplayName("일정 조회(캘린더·간트): 기간과 겹치는 작업 + 기간 안 마일스톤")
    void calendar() throws Exception {
        call(EDITOR, post("/api/v1/projects/{p}/milestones", PROJECT), "{\"name\":\"중간\",\"dueDate\":\"2026-12-15\"}")
                .andExpect(status().isCreated());
        call(EDITOR, post("/api/v1/projects/{p}/milestones", PROJECT), "{\"name\":\"다음 달\",\"dueDate\":\"2027-01-15\"}")
                .andExpect(status().isCreated());
        createTask(EDITOR, "{\"title\":\"걸침\",\"startDate\":\"2026-11-25\",\"dueDate\":\"2026-12-02\"}");
        createTask(EDITOR, "{\"title\":\"밖\",\"startDate\":\"2027-01-02\",\"dueDate\":\"2027-01-05\"}");

        call(VIEWER, get("/api/v1/projects/{p}/calendar?from=2026-12-01&to=2026-12-31", PROJECT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tasks[*].title", contains("걸침")))
                .andExpect(jsonPath("$.milestones[*].name", contains("중간")));
        call(VIEWER, get("/api/v1/projects/{p}/calendar?from=2026-12-31&to=2026-12-01", PROJECT))
                .andExpect(status().isBadRequest());
        call(OUTSIDER, get("/api/v1/projects/{p}/calendar?from=2026-12-01&to=2026-12-31", PROJECT))
                .andExpect(status().isNotFound());
        verify(notificationService, never()).send(any());
    }

    long createLabel(String name, String color) throws Exception {
        String body = call(EDITOR, post("/api/v1/projects/{p}/labels", PROJECT),
                "{\"name\":\"" + name + "\",\"color\":\"" + color + "\"}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    long insertDocument(String title, boolean deleted) {
        jdbc.update("""
                INSERT INTO documents (project_id, title, category, author_id, version, deleted_at, created_at, updated_at)
                VALUES (?, ?, 'PLAN', 1, 0, ?, NOW(6), NOW(6))
                """, PROJECT, title, deleted ? java.sql.Timestamp.valueOf("2026-12-01 00:00:00") : null);
        return jdbc.queryForObject("SELECT MAX(id) FROM documents", Long.class);
    }

    @Test
    @DisplayName("라벨: 만들기·이름 중복 409·VIEWER 403, 작업에 붙이고 라벨로 거르기, 라벨만 바꿔도 version 증가")
    void labels() throws Exception {
        long bug = createLabel("버그", "#E5484D");
        long design = createLabel("디자인", "#3e63dd");
        call(EDITOR, post("/api/v1/projects/{p}/labels", PROJECT), "{\"name\":\"버그\",\"color\":\"#000000\"}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LABEL_DUPLICATE"));
        call(EDITOR, post("/api/v1/projects/{p}/labels", PROJECT), "{\"name\":\"x\",\"color\":\"red\"}")
                .andExpect(status().isBadRequest());
        call(VIEWER, post("/api/v1/projects/{p}/labels", PROJECT), "{\"name\":\"y\",\"color\":\"#000000\"}")
                .andExpect(status().isForbidden());
        call(VIEWER, get("/api/v1/projects/{p}/labels", PROJECT))
                .andExpect(jsonPath("$[*].name", contains("디자인", "버그")))
                .andExpect(jsonPath("$[1].color").value("#e5484d"));

        long id = createTask(EDITOR, "{\"title\":\"a\",\"labelIds\":[" + bug + "]}");
        createTask(EDITOR, "{\"title\":\"b\"}");
        call(EDITOR, post("/api/v1/projects/{p}/tasks", PROJECT), "{\"title\":\"c\",\"labelIds\":[999999]}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.field").value("labelIds"));

        call(EDITOR, patch("/api/v1/projects/{p}/tasks/{t}", PROJECT, id),
                "{\"version\":0,\"labelIds\":[" + bug + "," + design + "]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.labels[*].name", contains("디자인", "버그")));
        call(VIEWER, get("/api/v1/projects/{p}/tasks?labelId=" + design, PROJECT))
                .andExpect(jsonPath("$[*].title", contains("a")));

        call(EDITOR, delete("/api/v1/projects/{p}/labels/{l}", PROJECT, design)).andExpect(status().isNoContent());
        call(VIEWER, get("/api/v1/projects/{p}/tasks/{t}", PROJECT, id))
                .andExpect(jsonPath("$.labels[*].name", contains("버그")));
    }

    @Test
    @DisplayName("문서 연결: 같은 프로젝트 문서만, 문서로 작업 거르기, 휴지통 문서는 응답에서 빠짐")
    void documents() throws Exception {
        long spec = insertDocument("요구사항 정의서", false);
        long trashed = insertDocument("지운 문서", true);
        call(EDITOR, post("/api/v1/projects/{p}/tasks", PROJECT), "{\"title\":\"x\",\"documentIds\":[" + trashed + "]}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.field").value("documentIds"));

        long id = createTask(EDITOR, "{\"title\":\"API 개발\",\"documentIds\":[" + spec + "]}");
        call(VIEWER, get("/api/v1/projects/{p}/tasks/{t}", PROJECT, id))
                .andExpect(jsonPath("$.documents[0].title").value("요구사항 정의서"));
        call(VIEWER, get("/api/v1/projects/{p}/tasks?documentId=" + spec, PROJECT))
                .andExpect(jsonPath("$[*].title", contains("API 개발")));

        jdbc.update("UPDATE documents SET deleted_at = NOW(6) WHERE id = ?", spec);
        call(VIEWER, get("/api/v1/projects/{p}/tasks/{t}", PROJECT, id))
                .andExpect(jsonPath("$.documents", hasSize(0)));
    }

    @Test
    @DisplayName("선후 관계: 같은 프로젝트만, 자기 자신·순환 400, 바꾸면 version 증가, 선행 작업 삭제 시 함께 빠짐")
    void dependencies() throws Exception {
        long design = createTask(EDITOR, "{\"title\":\"설계\"}");
        long api = createTask(EDITOR, "{\"title\":\"API\",\"predecessorIds\":[" + design + "]}");
        long ui = createTask(EDITOR, "{\"title\":\"화면\"}");
        call(VIEWER, get("/api/v1/projects/{p}/tasks/{t}", PROJECT, api))
                .andExpect(jsonPath("$.predecessorIds", contains((int) design)));

        call(EDITOR, patch("/api/v1/projects/{p}/tasks/{t}", PROJECT, ui),
                "{\"version\":0,\"predecessorIds\":[" + api + "," + design + "]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.predecessorIds", containsInAnyOrder((int) design, (int) api)));

        // 자기 자신, 없는 작업, 순환(설계 ← 화면 ← API ← 설계)
        call(EDITOR, patch("/api/v1/projects/{p}/tasks/{t}", PROJECT, design),
                "{\"version\":0,\"predecessorIds\":[" + design + "]}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.field").value("predecessorIds"));
        call(EDITOR, patch("/api/v1/projects/{p}/tasks/{t}", PROJECT, design),
                "{\"version\":0,\"predecessorIds\":[999999]}")
                .andExpect(status().isBadRequest());
        call(EDITOR, patch("/api/v1/projects/{p}/tasks/{t}", PROJECT, design),
                "{\"version\":0,\"predecessorIds\":[" + ui + "]}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.field").value("predecessorIds"));

        // 순환이 아닌 변경은 기존 관계를 바꿔도 됩니다: API 의 선행을 비우면 설계 ← API 도 가능
        call(EDITOR, patch("/api/v1/projects/{p}/tasks/{t}", PROJECT, api), "{\"version\":0,\"predecessorIds\":[]}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.predecessorIds", hasSize(0)));
        call(EDITOR, patch("/api/v1/projects/{p}/tasks/{t}", PROJECT, design),
                "{\"version\":0,\"predecessorIds\":[" + api + "]}")
                .andExpect(status().isOk());

        call(MANAGER, delete("/api/v1/projects/{p}/tasks/{t}", PROJECT, api)).andExpect(status().isNoContent());
        call(VIEWER, get("/api/v1/projects/{p}/tasks/{t}", PROJECT, ui))
                .andExpect(jsonPath("$.predecessorIds", contains((int) design)));
    }
}
