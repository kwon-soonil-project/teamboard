package com.teamboard.domain.comment;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;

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
import com.teamboard.domain.notification.NotificationRequest;
import com.teamboard.domain.notification.NotificationService;
import com.teamboard.domain.notification.NotificationType;
import com.teamboard.global.realtime.ProjectEventPublisher;
import com.teamboard.global.realtime.ProjectEventTypes;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class CommentApiTest {

    static final long PROJECT = 700L;
    static final long OTHER_PROJECT = 701L;
    static final long MANAGER = 701L;
    static final long EDITOR = 702L;
    static final long VIEWER = 703L;
    static final long EDITOR2 = 704L;
    static final long OUTSIDER = 705L;
    static final long TASK = 7000L;
    static final long DOC = 7100L;

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;
    @MockitoBean
    ProjectEventPublisher eventPublisher;
    @MockitoBean
    NotificationService notificationService;

    @BeforeEach
    void setUp() {
        jdbc.update("DELETE FROM comments WHERE project_id IN (?, ?)", PROJECT, OTHER_PROJECT);
        for (long id = MANAGER; id <= OUTSIDER; id++) {
            jdbc.update("""
                    INSERT IGNORE INTO users (id, email, name, status, created_at, updated_at)
                    VALUES (?, ?, ?, 'ACTIVE', NOW(6), NOW(6))
                    """, id, "c" + id + "@test.local", "멤버" + id);
        }
        jdbc.update("""
                INSERT IGNORE INTO teams (id, name, owner_id, created_at, updated_at)
                VALUES (70, '댓글 팀', ?, NOW(6), NOW(6))
                """, MANAGER);
        for (long p : new long[] { PROJECT, OTHER_PROJECT }) {
            jdbc.update("""
                    INSERT IGNORE INTO projects (id, team_id, name, status, created_by, created_at, updated_at)
                    VALUES (?, 70, '댓글 프로젝트', 'IN_PROGRESS', ?, NOW(6), NOW(6))
                    """, p, MANAGER);
        }
        member(MANAGER, "MANAGER");
        member(EDITOR, "EDITOR");
        member(VIEWER, "VIEWER");
        member(EDITOR2, "EDITOR");
        jdbc.update("""
                INSERT IGNORE INTO tasks (id, project_id, title, created_by, created_at, updated_at)
                VALUES (?, ?, 'API 설계', ?, NOW(6), NOW(6))
                """, TASK, PROJECT, EDITOR);
        jdbc.update("""
                INSERT IGNORE INTO documents (id, project_id, title, category, author_id, created_at, updated_at)
                VALUES (?, ?, '기획서', 'PLAN', ?, NOW(6), NOW(6))
                """, DOC, PROJECT, MANAGER);
    }

    void member(long userId, String role) {
        jdbc.update("""
                INSERT IGNORE INTO project_members (project_id, user_id, role, created_at, updated_at)
                VALUES (?, ?, ?, NOW(6), NOW(6))
                """, PROJECT, userId, role);
    }

    ResultActions call(long userId, MockHttpServletRequestBuilder req) throws Exception {
        return mvc.perform(req.with(user(String.valueOf(userId))));
    }

    ResultActions call(long userId, MockHttpServletRequestBuilder req, String json) throws Exception {
        return call(userId, req.contentType(MediaType.APPLICATION_JSON).content(json));
    }

    long write(long userId, String json) throws Exception {
        String body = call(userId, post("/api/v1/projects/{p}/comments", PROJECT), json)
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    @Test
    @DisplayName("뷰어도 작업에 댓글을 쓰고, 멘션된 사람은 MENTION, 작업 관련자는 COMMENT_ADDED 알림을 받는다")
    void viewerCommentsWithMention() throws Exception {
        call(VIEWER, post("/api/v1/projects/{p}/comments", PROJECT), """
                {"targetType":"TASK","targetId":%d,"content":"  @멤버704 확인 부탁해요  ","mentionIds":[%d]}
                """.formatted(TASK, EDITOR2))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.content").value("@멤버704 확인 부탁해요"))
                .andExpect(jsonPath("$.author.userId").value(VIEWER))
                .andExpect(jsonPath("$.author.name").value("멤버703"))
                .andExpect(jsonPath("$.author.accountType").value("HUMAN"))
                .andExpect(jsonPath("$.mentions[0].userId").value(EDITOR2))
                .andExpect(jsonPath("$.edited").value(false));

        verify(eventPublisher).publish(eq(PROJECT), eq(ProjectEventTypes.COMMENT_CREATED), anyLong(), eq(null),
                eq(VIEWER), any());
        verify(notificationService).send(argThat((NotificationRequest r) -> r.type() == NotificationType.MENTION
                && Set.copyOf(r.recipientIds()).equals(Set.of(EDITOR2)) && "TASK".equals(r.targetType())
                && r.targetId() == TASK && r.message().contains("'API 설계'")));
        // 작업 만든 사람(EDITOR)에게 새 댓글 알림. 멘션된 사람은 중복으로 받지 않음.
        verify(notificationService).send(argThat((NotificationRequest r) -> r.type() == NotificationType.COMMENT_ADDED
                && Set.copyOf(r.recipientIds()).equals(Set.of(EDITOR))));
    }

    @Test
    @DisplayName("답글은 한 단계로 모이고, 답글의 답글은 원 댓글에 붙으며 원 댓글 작성자에게 알림이 간다")
    void replies() throws Exception {
        long root = write(EDITOR, """
                {"targetType":"DOCUMENT","targetId":%d,"content":"첫 댓글"}""".formatted(DOC));
        long reply = write(VIEWER, """
                {"targetType":"DOCUMENT","targetId":%d,"parentId":%d,"content":"답글"}""".formatted(DOC, root));
        clearInvocations(notificationService);
        call(MANAGER, post("/api/v1/projects/{p}/comments", PROJECT), """
                {"targetType":"DOCUMENT","targetId":%d,"parentId":%d,"content":"답글의 답글"}
                """.formatted(DOC, reply))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.parentId").value(root));
        // 문서 작성자(MANAGER)는 본인이라 빠지고, 원 댓글 작성자 EDITOR가 받음
        verify(notificationService).send(argThat((NotificationRequest r) -> r.type() == NotificationType.COMMENT_ADDED
                && Set.copyOf(r.recipientIds()).equals(Set.of(EDITOR)) && r.message().contains("답글을")));

        call(VIEWER, get("/api/v1/projects/{p}/comments", PROJECT).param("targetType", "DOCUMENT")
                .param("targetId", String.valueOf(DOC)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].content").value("첫 댓글"))
                .andExpect(jsonPath("$[0].replies[*].content").value(contains("답글", "답글의 답글")));
    }

    @Test
    @DisplayName("고치기는 작성자만, 삭제는 작성자나 MANAGER만. 답글이 남은 댓글은 '삭제된 댓글'로 남는다")
    void editAndDelete() throws Exception {
        long root = write(EDITOR, """
                {"targetType":"TASK","targetId":%d,"content":"원래 내용"}""".formatted(TASK));
        write(VIEWER, """
                {"targetType":"TASK","targetId":%d,"parentId":%d,"content":"답글"}""".formatted(TASK, root));

        call(EDITOR2, patch("/api/v1/projects/{p}/comments/{c}", PROJECT, root), """
                {"content":"남이 고침"}""").andExpect(status().isForbidden());
        clearInvocations(notificationService);
        call(EDITOR, patch("/api/v1/projects/{p}/comments/{c}", PROJECT, root), """
                {"content":"고친 내용","mentionIds":[%d]}""".formatted(VIEWER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("고친 내용"))
                .andExpect(jsonPath("$.edited").value(true));
        verify(notificationService).send(argThat((NotificationRequest r) -> r.type() == NotificationType.MENTION
                && Set.copyOf(r.recipientIds()).equals(Set.of(VIEWER))));

        // 같은 멘션으로 다시 고치면 알림을 또 보내지 않음
        clearInvocations(notificationService);
        call(EDITOR, patch("/api/v1/projects/{p}/comments/{c}", PROJECT, root), """
                {"content":"또 고침","mentionIds":[%d]}""".formatted(VIEWER)).andExpect(status().isOk());
        verify(notificationService, never()).send(any());

        call(EDITOR2, delete("/api/v1/projects/{p}/comments/{c}", PROJECT, root)).andExpect(status().isForbidden());
        call(EDITOR, delete("/api/v1/projects/{p}/comments/{c}", PROJECT, root)).andExpect(status().isNoContent());
        call(EDITOR, delete("/api/v1/projects/{p}/comments/{c}", PROJECT, root)).andExpect(status().isNotFound());

        call(VIEWER, get("/api/v1/projects/{p}/comments", PROJECT).param("targetType", "TASK")
                .param("targetId", String.valueOf(TASK)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].deleted").value(true))
                .andExpect(jsonPath("$[0].content").value(nullValue()))
                .andExpect(jsonPath("$[0].replies", hasSize(1)));

        // MANAGER는 남의 답글도 지울 수 있고, 답글이 모두 사라지면 지운 댓글도 목록에서 빠짐
        String list = call(VIEWER, get("/api/v1/projects/{p}/comments", PROJECT).param("targetType", "TASK")
                .param("targetId", String.valueOf(TASK))).andReturn().getResponse().getContentAsString();
        long replyId = ((Number) JsonPath.read(list, "$[0].replies[0].id")).longValue();
        call(MANAGER, delete("/api/v1/projects/{p}/comments/{c}", PROJECT, replyId)).andExpect(status().isNoContent());
        call(VIEWER, get("/api/v1/projects/{p}/comments", PROJECT).param("targetType", "TASK")
                .param("targetId", String.valueOf(TASK)))
                .andExpect(jsonPath("$", hasSize(0)));
        call(VIEWER, get("/api/v1/projects/{p}/comments/counts", PROJECT).param("targetType", "TASK"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("멤버가 아니면 404, 멤버 아닌 사람 멘션·다른 프로젝트 대상·빈 내용은 400·404")
    void validation() throws Exception {
        call(OUTSIDER, get("/api/v1/projects/{p}/comments", PROJECT).param("targetType", "TASK")
                .param("targetId", String.valueOf(TASK))).andExpect(status().isNotFound());
        call(EDITOR, post("/api/v1/projects/{p}/comments", PROJECT), """
                {"targetType":"TASK","targetId":%d,"content":"hi","mentionIds":[%d]}""".formatted(TASK, OUTSIDER))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.field").value("mentionIds"));
        call(EDITOR, post("/api/v1/projects/{p}/comments", PROJECT), """
                {"targetType":"TASK","targetId":999999,"content":"hi"}""")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TASK_NOT_FOUND"));
        call(EDITOR, post("/api/v1/projects/{p}/comments", PROJECT), """
                {"targetType":"TASK","targetId":%d,"content":"   "}""".formatted(TASK))
                .andExpect(status().isBadRequest());
        call(EDITOR, post("/api/v1/projects/{p}/comments", PROJECT), """
                {"targetType":"MEETING","targetId":1,"content":"hi"}""")
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("대상별 댓글 수")
    void counts() throws Exception {
        write(EDITOR, """
                {"targetType":"TASK","targetId":%d,"content":"하나"}""".formatted(TASK));
        write(VIEWER, """
                {"targetType":"TASK","targetId":%d,"content":"둘"}""".formatted(TASK));
        call(VIEWER, get("/api/v1/projects/{p}/comments/counts", PROJECT).param("targetType", "TASK"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$['" + TASK + "']").value(2));
    }
}
