package com.teamboard.domain.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.jayway.jsonpath.JsonPath;
import com.teamboard.TestcontainersConfig;
import com.teamboard.domain.document.collab.CollabClient;
import com.teamboard.domain.document.revision.DocumentRevisionRepository;
import com.teamboard.domain.project.ProjectRole;
import com.teamboard.domain.project.permission.ProjectAccess;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;

import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.AbortableInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class DocumentApiTest {

    static final long PROJECT = 100L;
    static final long OTHER_PROJECT = 200L;
    static final long EDITOR = 9001L;
    static final long EDITOR2 = 9002L;
    static final long VIEWER = 9003L;
    static final long MANAGER = 9004L;
    static final String SECRET = "local-dev-secret";

    @Autowired
    MockMvc mvc;

    @Autowired
    DocumentRevisionRepository revisionRepository;

    @MockitoBean
    ProjectAccess projectAccess;

    @MockitoBean
    CollabClient collabClient;

    @MockitoBean
    S3Client s3Client;

    @Autowired
    JdbcTemplate jdbc;

    /** FK 를 맞추기 위한 사용자·팀·프로젝트 행 (권한 판단은 ProjectAccess 목으로) */
    @BeforeEach
    void seed() {
        for (long id : new long[] {EDITOR, EDITOR2, VIEWER, MANAGER}) {
            jdbc.update("INSERT IGNORE INTO users (id, email, name, status, created_at, updated_at) "
                    + "VALUES (?, ?, ?, 'ACTIVE', NOW(6), NOW(6))", id, "u" + id + "@test.local", "사용자" + id);
        }
        jdbc.update("INSERT IGNORE INTO teams (id, name, owner_id, created_at, updated_at) "
                + "VALUES (9001, '문서팀', ?, NOW(6), NOW(6))", MANAGER);
        jdbc.update("INSERT IGNORE INTO team_members (team_id, user_id, role, joined_at, created_at, updated_at) "
                + "VALUES (9001, ?, 'ADMIN', NOW(6), NOW(6), NOW(6))", MANAGER);
        jdbc.update("INSERT IGNORE INTO team_members (team_id, user_id, role, joined_at, created_at, updated_at) "
                + "VALUES (9001, ?, 'MEMBER', NOW(6), NOW(6), NOW(6))", EDITOR);
        for (long id : new long[] {PROJECT, OTHER_PROJECT}) {
            jdbc.update("INSERT IGNORE INTO projects (id, team_id, name, status, created_by, created_at, updated_at) "
                    + "VALUES (?, 9001, '문서 프로젝트', 'IN_PROGRESS', ?, NOW(6), NOW(6))", id, MANAGER);
        }
    }

    @BeforeEach
    void setUpRoles() {
        givenRole(EDITOR, ProjectRole.EDITOR);
        givenRole(EDITOR2, ProjectRole.EDITOR);
        givenRole(VIEWER, ProjectRole.VIEWER);
        givenRole(MANAGER, ProjectRole.MANAGER);
    }

    void givenRole(long userId, ProjectRole role) {
        given(projectAccess.findRole(PROJECT, userId)).willReturn(Optional.of(role));
        given(projectAccess.findRole(OTHER_PROJECT, userId)).willReturn(Optional.empty());
        for (ProjectRole required : ProjectRole.values()) {
            if (role.atLeast(required)) {
                given(projectAccess.require(PROJECT, userId, required)).willReturn(role);
            } else {
                given(projectAccess.require(PROJECT, userId, required))
                        .willThrow(new ApiException(ErrorCode.FORBIDDEN, "권한이 없습니다."));
            }
            given(projectAccess.require(OTHER_PROJECT, userId, required))
                    .willThrow(new ApiException(ErrorCode.PROJECT_NOT_FOUND, "프로젝트를 찾을 수 없습니다."));
        }
    }

    long createDoc(long userId, String body) throws Exception {
        MvcResult res = mvc.perform(post("/api/v1/projects/{p}/documents", PROJECT).with(user(String.valueOf(userId)))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return ((Number) JsonPath.read(res.getResponse().getContentAsString(), "$.id")).longValue();
    }

    String ticket(long userId, long docId) throws Exception {
        MvcResult res = mvc.perform(post("/api/v1/projects/{p}/documents/{d}/collab-ticket", PROJECT, docId)
                        .with(user(String.valueOf(userId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documentName").value("doc-" + docId))
                .andReturn();
        return JsonPath.read(res.getResponse().getContentAsString(), "$.token");
    }

    void store(long docId, String markdown, long editorId) throws Exception {
        String state = Base64.getEncoder().encodeToString(markdown.getBytes(StandardCharsets.UTF_8));
        mvc.perform(put("/internal/documents/{d}/state", docId).header("X-Internal-Secret", SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"state":"%s","markdown":"%s","editorIds":[%d]}""".formatted(state, markdown, editorId)))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("문서를 만들고 목록·상세를 보고, 제목은 version 이 맞을 때만 바뀐다")
    void createListUpdate() throws Exception {
        long id = createDoc(EDITOR, """
                {"title":"요구사항 정리","category":"PLAN"}""");

        mvc.perform(get("/api/v1/projects/{p}/documents", PROJECT).with(user(String.valueOf(VIEWER))).param("category", "PLAN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == %d)].title".formatted(id)).value("요구사항 정리"));

        MvcResult detail = mvc.perform(get("/api/v1/projects/{p}/documents/{d}", PROJECT, id).with(user(String.valueOf(VIEWER))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canEdit").value(false))
                .andReturn();
        int version = JsonPath.read(detail.getResponse().getContentAsString(), "$.version");

        mvc.perform(patch("/api/v1/projects/{p}/documents/{d}", PROJECT, id).with(user(String.valueOf(EDITOR2)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"요구사항 v2\",\"version\":%d}".formatted(version)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("요구사항 v2"))
                .andExpect(jsonPath("$.version").value(version + 1));

        // 옛 version 으로 다시 고치면 409
        mvc.perform(patch("/api/v1/projects/{p}/documents/{d}", PROJECT, id).with(user(String.valueOf(EDITOR)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"다른 제목\",\"version\":%d}".formatted(version)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DOCUMENT_CONFLICT"));

        // VIEWER 는 만들 수 없음
        mvc.perform(post("/api/v1/projects/{p}/documents", PROJECT).with(user(String.valueOf(VIEWER)))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"x\",\"category\":\"ETC\"}"))
                .andExpect(status().isForbidden());

        // 멤버가 아닌 프로젝트는 404
        mvc.perform(get("/api/v1/projects/{p}/documents", OTHER_PROJECT).with(user(String.valueOf(EDITOR))))
                .andExpect(status().isNotFound());

        // 로그인 안 하면 401
        mvc.perform(get("/api/v1/projects/{p}/documents", PROJECT)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("하위 문서는 한 단계만 만들 수 있다")
    void oneLevelChildren() throws Exception {
        long parent = createDoc(EDITOR, "{\"title\":\"설계\",\"category\":\"DESIGN\"}");
        long child = createDoc(EDITOR, "{\"title\":\"API\",\"category\":\"DESIGN\",\"parentId\":%d}".formatted(parent));

        mvc.perform(post("/api/v1/projects/{p}/documents", PROJECT).with(user(String.valueOf(EDITOR)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"손자\",\"category\":\"DESIGN\",\"parentId\":%d}".formatted(child)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_DOCUMENT_PARENT"));

        long other = createDoc(EDITOR, "{\"title\":\"다른 문서\",\"category\":\"ETC\"}");
        // 하위 문서가 있는 문서는 다른 문서 밑으로 못 감
        mvc.perform(patch("/api/v1/projects/{p}/documents/{d}/move", PROJECT, parent).with(user(String.valueOf(EDITOR)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentId\":%d,\"sortOrder\":0}".formatted(other)))
                .andExpect(status().isBadRequest());
        // 하위 문서를 최상위로 꺼내기
        mvc.perform(patch("/api/v1/projects/{p}/documents/{d}/move", PROJECT, child).with(user(String.valueOf(EDITOR)))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"parentId\":null,\"sortOrder\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parentId").doesNotExist())
                .andExpect(jsonPath("$.sortOrder").value(3));
    }

    @Test
    @DisplayName("EDITOR 는 본인 문서만, MANAGER 는 모두 지울 수 있고 하위 문서도 함께 지워진다")
    void deleteRules() throws Exception {
        long parent = createDoc(EDITOR, "{\"title\":\"지울 문서\",\"category\":\"ETC\"}");
        long child = createDoc(EDITOR2, "{\"title\":\"하위\",\"category\":\"ETC\",\"parentId\":%d}".formatted(parent));

        mvc.perform(delete("/api/v1/projects/{p}/documents/{d}", PROJECT, parent).with(user(String.valueOf(EDITOR2))))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/projects/{p}/documents/{d}", PROJECT, parent).with(user(String.valueOf(MANAGER))))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/projects/{p}/documents/{d}", PROJECT, child).with(user(String.valueOf(EDITOR))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DOCUMENT_NOT_FOUND"));
    }

    @Test
    @DisplayName("템플릿으로 만든 문서는 템플릿 Markdown 으로 시작하고, 문서를 템플릿으로 저장할 수 있다")
    void templates() throws Exception {
        MvcResult res = mvc.perform(get("/api/v1/projects/{p}/document-templates", PROJECT).with(user(String.valueOf(VIEWER))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].builtIn").value(true))
                .andReturn();
        java.util.List<Number> ids = JsonPath.read(res.getResponse().getContentAsString(), "$[?(@.name == '회의록')].id");
        long meetingTemplate = ids.getFirst().longValue();

        long doc = createDoc(EDITOR, "{\"title\":\"12/8 회의\",\"category\":\"MEETING\",\"templateId\":%d}"
                .formatted(meetingTemplate));
        mvc.perform(get("/internal/documents/{d}/state", doc).header("X-Internal-Secret", SECRET))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").doesNotExist())
                .andExpect(jsonPath("$.markdown").value(org.hamcrest.Matchers.startsWith("# 회의록\n")));

        mvc.perform(post("/api/v1/projects/{p}/document-templates", PROJECT).with(user(String.valueOf(EDITOR)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"우리 회의록\",\"category\":\"MEETING\",\"sourceDocumentId\":%d}"
                                .formatted(doc)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.builtIn").value(false))
                .andExpect(jsonPath("$.content").value(org.hamcrest.Matchers.startsWith("# 회의록")));
    }

    @Test
    @DisplayName("collab 접속권: 서명·문서·역할을 확인하고 VIEWER 는 읽기 전용")
    void collabAuth() throws Exception {
        long doc = createDoc(EDITOR, "{\"title\":\"동시 편집\",\"category\":\"DEV\"}");
        String editorTicket = ticket(EDITOR, doc);
        String viewerTicket = ticket(VIEWER, doc);
        String editor2Ticket = ticket(EDITOR2, doc);

        String authUrl = "/internal/collab/auth";
        mvc.perform(post(authUrl).header("X-Internal-Secret", SECRET).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"%s\",\"documentName\":\"doc-%d\"}".formatted(editorTicket, doc)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(EDITOR))
                .andExpect(jsonPath("$.readOnly").value(false));
        mvc.perform(post(authUrl).header("X-Internal-Secret", SECRET).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"%s\",\"documentName\":\"doc-%d\"}".formatted(viewerTicket, doc)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.readOnly").value(true));
        // 다른 문서 이름으로는 못 씀
        mvc.perform(post(authUrl).header("X-Internal-Secret", SECRET).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"%s\",\"documentName\":\"doc-%d\"}".formatted(editorTicket, doc + 1)))
                .andExpect(status().isForbidden());
        // 위조된 접속권
        mvc.perform(post(authUrl).header("X-Internal-Secret", SECRET).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"%sx\",\"documentName\":\"doc-%d\"}".formatted(editorTicket, doc)))
                .andExpect(status().isForbidden());
        // 접속권을 받은 뒤 프로젝트에서 빠진 사람은 거부
        given(projectAccess.findRole(PROJECT, EDITOR2)).willReturn(Optional.empty());
        mvc.perform(post(authUrl).header("X-Internal-Secret", SECRET).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"%s\",\"documentName\":\"doc-%d\"}".formatted(editor2Ticket, doc)))
                .andExpect(status().isForbidden());
        // 비밀값이 틀리면 내부 API 전체가 401
        mvc.perform(post(authUrl).header("X-Internal-Secret", "wrong").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"%s\",\"documentName\":\"doc-%d\"}".formatted(editorTicket, doc)))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/internal/documents/{d}/state", doc)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("본문 저장 → 첫 자동 버전, 버전 저장 버튼, 복원")
    void storeAndRevisions() throws Exception {
        long doc = createDoc(EDITOR, "{\"title\":\"버전 문서\",\"category\":\"DEV\"}");

        store(doc, "# 첫 내용", EDITOR2);
        store(doc, "# 두 번째 내용", EDITOR2); // 10분 안이라 자동 버전 없음

        mvc.perform(get("/api/v1/projects/{p}/documents/{d}", PROJECT, doc).with(user(String.valueOf(EDITOR))))
                .andExpect(jsonPath("$.content").value("# 두 번째 내용"))
                .andExpect(jsonPath("$.lastEditorId").value(EDITOR2));
        mvc.perform(get("/api/v1/projects/{p}/documents/{d}/revisions", PROJECT, doc).with(user(String.valueOf(VIEWER))))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].revisionNo").value(1))
                .andExpect(jsonPath("$[0].autoSaved").value(true));

        given(collabClient.flush(doc)).willReturn(true);
        mvc.perform(post("/api/v1/projects/{p}/documents/{d}/revisions", PROJECT, doc).with(user(String.valueOf(EDITOR)))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"changeNote\":\"리뷰 전\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.revisionNo").value(2))
                .andExpect(jsonPath("$.changeNote").value("리뷰 전"));
        verify(collabClient).flush(doc);

        mvc.perform(get("/api/v1/projects/{p}/documents/{d}/revisions/1", PROJECT, doc).with(user(String.valueOf(VIEWER))))
                .andExpect(jsonPath("$.content").value("# 첫 내용"));

        // VIEWER 는 복원 불가
        mvc.perform(post("/api/v1/projects/{p}/documents/{d}/revisions/1/restore", PROJECT, doc).with(user(String.valueOf(VIEWER))))
                .andExpect(status().isForbidden());

        // collab 서버가 꺼져 있으면 DB 를 직접 바꿈
        given(collabClient.replace(eq(doc), any(), any(), any())).willReturn(false);
        mvc.perform(post("/api/v1/projects/{p}/documents/{d}/revisions/1/restore", PROJECT, doc).with(user(String.valueOf(EDITOR))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revisionNo").value(3))
                .andExpect(jsonPath("$.changeNote").value("버전 1 복원"));
        mvc.perform(get("/api/v1/projects/{p}/documents/{d}", PROJECT, doc).with(user(String.valueOf(EDITOR))))
                .andExpect(jsonPath("$.content").value("# 첫 내용"));
        assertThat(revisionRepository.findByDocumentIdAndRevisionNo(doc, 3)).isPresent();

        mvc.perform(get("/api/v1/projects/{p}/documents/{d}/export", PROJECT, doc).with(user(String.valueOf(VIEWER))))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.startsWith("text/markdown")));
    }

    @Test
    @DisplayName("첨부파일 올리기·목록·내려받기·삭제 (EDITOR 는 본인 것만)")
    void attachments() throws Exception {
        long doc = createDoc(EDITOR, "{\"title\":\"첨부 문서\",\"category\":\"ETC\"}");
        byte[] bytes = "hello".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile("file", "회의 자료.txt", "text/plain", bytes);

        MvcResult res = mvc.perform(multipart("/api/v1/projects/{p}/documents/{d}/attachments", PROJECT, doc)
                        .file(file).with(user(String.valueOf(EDITOR))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fileName").value("회의 자료.txt"))
                .andExpect(jsonPath("$.size").value(5))
                .andReturn();
        long attachmentId = ((Number) JsonPath.read(res.getResponse().getContentAsString(), "$.id")).longValue();
        verify(s3Client).putObject(any(PutObjectRequest.class), any(RequestBody.class));

        // VIEWER 는 못 올림
        mvc.perform(multipart("/api/v1/projects/{p}/documents/{d}/attachments", PROJECT, doc).file(file)
                        .with(user(String.valueOf(VIEWER))))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/v1/projects/{p}/documents/{d}/attachments", PROJECT, doc).with(user(String.valueOf(VIEWER))))
                .andExpect(jsonPath("$.length()").value(1));

        given(s3Client.getObject(any(GetObjectRequest.class))).willReturn(new ResponseInputStream<>(
                GetObjectResponse.builder().build(), AbortableInputStream.create(new ByteArrayInputStream(bytes))));
        mvc.perform(get("/api/v1/projects/{p}/attachments/{a}/download", PROJECT, attachmentId).with(user(String.valueOf(VIEWER))))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("attachment")));

        mvc.perform(delete("/api/v1/projects/{p}/attachments/{a}", PROJECT, attachmentId).with(user(String.valueOf(EDITOR2))))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/projects/{p}/attachments/{a}", PROJECT, attachmentId).with(user(String.valueOf(EDITOR))))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/projects/{p}/documents/{d}/attachments", PROJECT, doc).with(user(String.valueOf(EDITOR))))
                .andExpect(jsonPath("$.length()").value(0));
        verify(projectAccess, org.mockito.Mockito.atLeastOnce()).require(eq(PROJECT), anyLong(), any());
    }

    @Test
    @DisplayName("팀 문서 카테고리: 기본 이름 바꾸기, 새 카테고리 추가, 없는 카테고리는 거부")
    void teamCategories() throws Exception {
        String base = "/api/v1/teams/9001/document-categories";
        // 팀 MEMBER 는 추가·이름 변경 불가
        mvc.perform(post(base).with(user(String.valueOf(EDITOR))).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"디자인\"}"))
                .andExpect(status().isForbidden());

        mvc.perform(patch(base + "/DEV").with(user(String.valueOf(MANAGER))).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"백엔드\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("DEV"))
                .andExpect(jsonPath("$.name").value("백엔드"));
        MvcResult created = mvc.perform(post(base).with(user(String.valueOf(MANAGER)))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"디자인 시안\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.builtIn").value(false))
                .andReturn();
        String code = JsonPath.read(created.getResponse().getContentAsString(), "$.code");
        // 같은 이름은 409
        mvc.perform(post(base).with(user(String.valueOf(MANAGER))).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"백엔드\"}"))
                .andExpect(status().isConflict());

        // 프로젝트 화면용 목록: 기본 5개 + 추가 1개, 바뀐 이름
        mvc.perform(get("/api/v1/projects/{p}/document-categories", PROJECT).with(user(String.valueOf(VIEWER))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.code == 'DEV')].name").value("백엔드"))
                .andExpect(jsonPath("$[?(@.code == '%s')].name".formatted(code)).value("디자인 시안"));

        long doc = createDoc(EDITOR, "{\"title\":\"시안 모음\",\"category\":\"%s\"}".formatted(code));
        mvc.perform(get("/api/v1/projects/{p}/documents", PROJECT).with(user(String.valueOf(VIEWER)))
                        .param("category", code))
                .andExpect(jsonPath("$[?(@.id == %d)].category".formatted(doc)).value(code));
        mvc.perform(post("/api/v1/projects/{p}/documents", PROJECT).with(user(String.valueOf(EDITOR)))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"x\",\"category\":\"C999\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DOCUMENT_CATEGORY_NOT_FOUND"));
    }

    @Test
    @DisplayName("문서 목록에 댓글 수가 나온다 (삭제된 댓글 제외)")
    void commentCount() throws Exception {
        long doc = createDoc(EDITOR, "{\"title\":\"댓글 문서\",\"category\":\"ETC\"}");
        for (int i = 0; i < 3; i++) {
            jdbc.update("INSERT INTO comments (project_id, target_type, target_id, author_id, content, deleted_at, "
                    + "created_at, updated_at) VALUES (?, 'DOCUMENT', ?, ?, '댓글', ?, NOW(6), NOW(6))",
                    PROJECT, doc, EDITOR, i == 2 ? java.sql.Timestamp.valueOf(java.time.LocalDateTime.now()) : null);
        }
        mvc.perform(get("/api/v1/projects/{p}/documents", PROJECT).with(user(String.valueOf(VIEWER))))
                .andExpect(jsonPath("$[?(@.id == %d)].commentCount".formatted(doc)).value(2));
    }
}
