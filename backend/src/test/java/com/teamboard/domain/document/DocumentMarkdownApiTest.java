package com.teamboard.domain.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

import com.jayway.jsonpath.JsonPath;
import com.teamboard.TestcontainersConfig;
import com.teamboard.domain.document.collab.CollabClient;
import com.teamboard.domain.document.markdown.DocumentMarkdownService;
import com.teamboard.domain.project.ProjectRole;
import com.teamboard.domain.project.permission.ProjectAccess;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;

import software.amazon.awssdk.services.s3.S3Client;

/** 문서 Markdown 읽기·전체 교체·덧붙이기 (AI 에이전트 경로). collab 서버는 목으로 둡니다. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class DocumentMarkdownApiTest {

    static final long PROJECT = 300L;
    static final long EDITOR = 9101L;
    static final long VIEWER = 9102L;

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @MockitoBean
    ProjectAccess projectAccess;

    @MockitoBean
    CollabClient collabClient;

    @MockitoBean
    S3Client s3Client;

    @BeforeEach
    void seed() {
        for (long id : new long[] {EDITOR, VIEWER}) {
            jdbc.update("INSERT IGNORE INTO users (id, email, name, status, created_at, updated_at) "
                    + "VALUES (?, ?, ?, 'ACTIVE', NOW(6), NOW(6))", id, "m" + id + "@test.local", "사용자" + id);
        }
        jdbc.update("INSERT IGNORE INTO teams (id, name, owner_id, created_at, updated_at) "
                + "VALUES (9101, '마크다운팀', ?, NOW(6), NOW(6))", EDITOR);
        jdbc.update("INSERT IGNORE INTO projects (id, team_id, name, status, created_by, created_at, updated_at) "
                + "VALUES (?, 9101, '마크다운 프로젝트', 'IN_PROGRESS', ?, NOW(6), NOW(6))", PROJECT, EDITOR);
        givenRole(EDITOR, ProjectRole.EDITOR);
        givenRole(VIEWER, ProjectRole.VIEWER);
    }

    void givenRole(long userId, ProjectRole role) {
        given(projectAccess.findRole(PROJECT, userId)).willReturn(Optional.of(role));
        for (ProjectRole required : ProjectRole.values()) {
            if (role.atLeast(required)) {
                given(projectAccess.require(PROJECT, userId, required)).willReturn(role);
            } else {
                given(projectAccess.require(PROJECT, userId, required))
                        .willThrow(new ApiException(ErrorCode.FORBIDDEN, "권한이 없습니다."));
            }
        }
    }

    @Test
    @DisplayName("Markdown 으로 만든 문서를 읽으면 본문과 지문을 돌려주고, 먼저 collab 에 flush 를 요청한다")
    void createAndRead() throws Exception {
        long docId = createDoc("# 회의록\n\n- 안건 1");
        markdown(VIEWER, docId).andExpect(status().isOk())
                .andExpect(jsonPath("$.markdown").value("# 회의록\n\n- 안건 1"))
                .andExpect(jsonPath("$.revision").value(DocumentMarkdownService.revisionOf("# 회의록\n\n- 안건 1")))
                .andExpect(jsonPath("$.title").value("에이전트 문서"));
        verify(collabClient).flush(docId);
    }

    @Test
    @DisplayName("지문이 맞으면 바꾸고 버전을 남기며, 그 사이 바뀌었으면 409 와 최신 지문")
    void replaceWithRevision() throws Exception {
        long docId = createDoc("처음");
        String rev = JsonPath.read(markdown(EDITOR, docId).andReturn().getResponse().getContentAsString(), "$.revision");

        // collab 서버가 꺼져 있는 경우(목이 false) → DB 를 직접 바꿈
        ResultActions r = mvc.perform(put(path(docId)).with(user(String.valueOf(EDITOR)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"markdown\":\"# 고친 내용\",\"baseRevision\":\"%s\"}".formatted(rev)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.markdown").value("# 고친 내용"))
                .andExpect(jsonPath("$.lastEditorId").value(EDITOR));
        assertThat((String) JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.revision"))
                .isNotEqualTo(rev);
        assertThat(jdbc.queryForObject("SELECT change_note FROM document_revisions WHERE document_id = ? "
                + "ORDER BY revision_no DESC LIMIT 1", String.class, docId)).isEqualTo("Markdown 으로 수정");

        // 예전 지문으로 다시 고치려 하면 409
        mvc.perform(put(path(docId)).with(user(String.valueOf(EDITOR))).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"markdown\":\"덮어쓰기\",\"baseRevision\":\"%s\"}".formatted(rev)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DOCUMENT_CONFLICT"))
                .andExpect(jsonPath("$.details.markdown").value("# 고친 내용"))
                .andExpect(jsonPath("$.details.revision").value(DocumentMarkdownService.revisionOf("# 고친 내용")));
    }

    @Test
    @DisplayName("덧붙이기는 빈 줄 하나를 두고 끝에 붙인다")
    void append() throws Exception {
        long docId = createDoc("# 작업 일지\n\n");
        mvc.perform(post(path(docId) + "/append").with(user(String.valueOf(EDITOR)))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"markdown\":\"- 12/08 MCP 서버 완료\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.markdown").value("# 작업 일지\n\n- 12/08 MCP 서버 완료"));
    }

    @Test
    @DisplayName("VIEWER 는 읽기만, 고치기는 403")
    void viewerCannotWrite() throws Exception {
        long docId = createDoc("내용");
        String rev = JsonPath.read(markdown(VIEWER, docId).andReturn().getResponse().getContentAsString(), "$.revision");
        mvc.perform(put(path(docId)).with(user(String.valueOf(VIEWER))).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"markdown\":\"x\",\"baseRevision\":\"%s\"}".formatted(rev)))
                .andExpect(status().isForbidden());
        mvc.perform(post(path(docId) + "/append").with(user(String.valueOf(VIEWER)))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"markdown\":\"x\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("collab 서버가 켜져 있으면 replace 로 보내 편집 중인 화면에 반영하고 DB 는 직접 건드리지 않는다")
    void replaceGoesThroughCollab() throws Exception {
        long docId = createDoc("원래");
        given(collabClient.replace(anyLong(), any(), any(), any())).willReturn(true);
        String rev = DocumentMarkdownService.revisionOf("원래");
        mvc.perform(put(path(docId)).with(user(String.valueOf(EDITOR))).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"markdown\":\"새 내용\",\"baseRevision\":\"%s\"}".formatted(rev)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.markdown").value("원래")); // 실제 저장은 collab 이 Spring 에 돌려줌
        verify(collabClient).replace(eq(docId), isNull(), eq("새 내용"), eq(EDITOR));
    }

    private long createDoc(String markdown) throws Exception {
        String body = "{\"title\":\"에이전트 문서\",\"category\":\"DEV\",\"markdown\":%s}"
                .formatted(new tools.jackson.databind.ObjectMapper().writeValueAsString(markdown));
        ResultActions r = mvc.perform(post("/api/v1/projects/{p}/documents", PROJECT)
                        .with(user(String.valueOf(EDITOR))).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        return ((Number) JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    private ResultActions markdown(long userId, long docId) throws Exception {
        return mvc.perform(get(path(docId)).with(user(String.valueOf(userId))));
    }

    private static String path(long docId) {
        return "/api/v1/projects/" + PROJECT + "/documents/" + docId + "/markdown";
    }
}
