package com.teamboard.domain.project;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;
import com.teamboard.TestcontainersConfig;
import com.teamboard.domain.project.event.ProjectMemberChangedEvent;
import com.teamboard.domain.project.permission.ProjectAccess;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;

/** 팀·초대·프로젝트·권한 확인을 실제 로그인 토큰과 MySQL로 끝까지 확인합니다. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfig.class, TeamProjectPermissionTest.EventCollector.class})
class TeamProjectPermissionTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ProjectAccess projectAccess;

    @Autowired
    EventCollector events;

    record Login(Long id, String email, String token) {
    }

    @TestConfiguration
    static class EventCollector {
        final List<ProjectMemberChangedEvent> received = new ArrayList<>();

        @EventListener
        void on(ProjectMemberChangedEvent e) {
            received.add(e);
        }
    }

    Login owner;
    Login admin;
    Login member;
    Login outsider;
    Long teamId;

    @BeforeEach
    void setUp() throws Exception {
        owner = signup("팀장");
        admin = signup("관리자");
        member = signup("팀원");
        outsider = signup("외부인");
        teamId = ((Number) json(call(owner, post("/api/v1/teams"), """
                {"name":"캡스톤 팀","description":"설명"}""").andExpect(status().isCreated()), "$.id")).longValue();
        joinByLink(admin, "ADMIN");
        joinByLink(member, "MEMBER");
        events.received.clear();
    }

    @Test
    @DisplayName("팀: 만든 사람은 OWNER, 팀원이 아니면 404, MEMBER는 프로젝트를 만들 수 없음")
    void teamBasics() throws Exception {
        call(owner, get("/api/v1/teams"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].myRole").value("OWNER"));
        call(member, get("/api/v1/teams/" + teamId + "/members"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].name").value("팀장"));
        call(outsider, get("/api/v1/teams/" + teamId), null).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TEAM_NOT_FOUND"));
        call(member, post("/api/v1/teams/" + teamId + "/projects"), """
                {"name":"x"}""").andExpect(status().isForbidden());
        call(outsider, post("/api/v1/teams/" + teamId + "/projects"), """
                {"name":"x"}""").andExpect(status().isNotFound());
        call(admin, post("/api/v1/teams/" + teamId + "/projects"), """
                {"name":"관리자 프로젝트"}""").andExpect(status().isCreated())
                .andExpect(jsonPath("$.myRole").value("MANAGER"));
        // OWNER는 떠날 수 없고, ADMIN은 다른 ADMIN을 제거할 수 없음
        call(owner, delete("/api/v1/teams/" + teamId + "/members/" + owner.id()), null)
                .andExpect(status().isConflict());
        call(admin, delete("/api/v1/teams/" + teamId + "/members/" + member.id()), null)
                .andExpect(status().isNoContent());
        call(member, get("/api/v1/teams/" + teamId), null).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("소유권 이전: 새 OWNER, 이전 OWNER는 ADMIN")
    void transferOwnership() throws Exception {
        call(owner, patch("/api/v1/teams/" + teamId + "/members/" + member.id()), """
                {"role":"OWNER"}""").andExpect(status().isNoContent());
        call(owner, get("/api/v1/teams/" + teamId), null).andExpect(jsonPath("$.myRole").value("ADMIN"));
        call(member, get("/api/v1/teams/" + teamId), null).andExpect(jsonPath("$.myRole").value("OWNER"))
                .andExpect(jsonPath("$.ownerId").value(member.id()));
        call(admin, patch("/api/v1/teams/" + teamId + "/members/" + owner.id()), """
                {"role":"MEMBER"}""").andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("링크 초대: 최대 사용 횟수를 넘으면 410, 이미 팀원이면 그대로 성공")
    void linkInvitation() throws Exception {
        String token = json(call(owner, post("/api/v1/teams/" + teamId + "/invitations"), """
                {"type":"LINK","maxUses":1}""").andExpect(status().isCreated()), "$.token");
        call(outsider, get("/api/v1/invitations/" + token), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.teamName").value("캡스톤 팀"))
                .andExpect(jsonPath("$.usable").value(true));
        call(outsider, post("/api/v1/invitations/" + token + "/accept"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("MEMBER"));
        call(outsider, post("/api/v1/invitations/" + token + "/accept"), null).andExpect(status().isOk());
        Login late = signup("늦은 사람");
        call(late, post("/api/v1/invitations/" + token + "/accept"), null).andExpect(status().isGone())
                .andExpect(jsonPath("$.code").value("INVITATION_EXPIRED"));
        // MEMBER는 초대를 만들 수 없고, ADMIN은 ADMIN 초대를 만들 수 없음
        call(member, post("/api/v1/teams/" + teamId + "/invitations"), """
                {"type":"LINK"}""").andExpect(status().isForbidden());
        call(admin, post("/api/v1/teams/" + teamId + "/invitations"), """
                {"type":"LINK","role":"ADMIN"}""").andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("이메일 초대: 다른 계정은 수락 불가, 본인은 내 초대에서 보고 수락")
    void emailInvitation() throws Exception {
        String token = json(call(admin, post("/api/v1/teams/" + teamId + "/invitations"), """
                {"type":"EMAIL","email":"%s"}""".formatted(outsider.email().toUpperCase()))
                .andExpect(status().isCreated()), "$.token");
        call(admin, get("/api/v1/teams/" + teamId + "/invitations"), null)
                .andExpect(jsonPath("$[?(@.type == 'EMAIL')].token").value(org.hamcrest.Matchers.contains(token)));
        Login other = signup("다른 사람");
        call(other, post("/api/v1/invitations/" + token + "/accept"), null).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("INVITATION_EMAIL_MISMATCH"));
        call(outsider, get("/api/v1/invitations/me"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].teamName").value("캡스톤 팀"))
                .andExpect(jsonPath("$[0].inviterName").value("관리자"));
        call(outsider, post("/api/v1/invitations/" + token + "/accept"), null).andExpect(status().isOk());
        call(outsider, get("/api/v1/invitations/me"), null).andExpect(jsonPath("$.length()").value(0));
        call(admin, post("/api/v1/teams/" + teamId + "/invitations"), """
                {"type":"EMAIL","email":"%s"}""".formatted(member.email()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ALREADY_TEAM_MEMBER"));
    }

    @Test
    @DisplayName("프로젝트 권한: 멤버가 아니면 404, VIEWER는 수정 403, EDITOR는 수정 가능하나 관리 불가")
    void projectPermissions() throws Exception {
        Long projectId = createProject(owner, "졸업 작품");

        // 팀원이지만 프로젝트 멤버가 아니면 목록에도 없고 상세는 404
        call(member, get("/api/v1/teams/" + teamId + "/projects"), null).andExpect(jsonPath("$.length()").value(0));
        call(member, get("/api/v1/projects/" + projectId), null).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROJECT_NOT_FOUND"));
        call(member, get("/api/v1/projects/999999"), null).andExpect(status().isNotFound());

        putMember(owner, projectId, member, "VIEWER").andExpect(status().isNoContent());
        call(member, get("/api/v1/projects/" + projectId), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.myRole").value("VIEWER"));
        call(member, patch("/api/v1/projects/" + projectId), """
                {"name":"바꿈"}""").andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        assertThat(projectAccess.findRole(projectId, member.id())).contains(ProjectRole.VIEWER);
        assertThatThrownBy(() -> projectAccess.require(projectId, member.id(), ProjectRole.EDITOR))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);

        putMember(owner, projectId, member, "EDITOR").andExpect(status().isNoContent());
        projectAccess.require(projectId, member.id(), ProjectRole.EDITOR);
        // EDITOR는 본인 작성분만 삭제
        projectAccess.requireDelete(projectId, member.id(), member.id());
        assertThatThrownBy(() -> projectAccess.requireDelete(projectId, member.id(), owner.id()))
                .isInstanceOf(ApiException.class);
        projectAccess.requireDelete(projectId, owner.id(), member.id());
        call(member, delete("/api/v1/projects/" + projectId), null).andExpect(status().isForbidden());
        putMember(member, projectId, admin, "VIEWER").andExpect(status().isForbidden());

        // 팀원이 아닌 사람은 넣을 수 없음
        putMember(owner, projectId, outsider, "VIEWER").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("NOT_TEAM_MEMBER"));

        // MANAGER 수정
        call(owner, patch("/api/v1/projects/" + projectId), """
                {"name":"졸업 작품 v2","status":"IN_PROGRESS","startDate":"2026-12-01","endDate":"2027-02-28"}""")
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("졸업 작품 v2"))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        call(owner, patch("/api/v1/projects/" + projectId), """
                {"endDate":"2026-11-01"}""").andExpect(status().isBadRequest());

        assertThat(events.received).extracting(ProjectMemberChangedEvent::newRole)
                .containsExactly(ProjectRole.VIEWER, ProjectRole.EDITOR);
    }

    @Test
    @DisplayName("마지막 MANAGER는 빠지거나 강등될 수 없음, 본인은 나갈 수 있음")
    void lastManager() throws Exception {
        Long projectId = createProject(owner, "p");
        putMember(owner, projectId, owner, "EDITOR").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LAST_PROJECT_MANAGER"));
        call(owner, delete("/api/v1/projects/" + projectId + "/members/" + owner.id()), null)
                .andExpect(status().isConflict());
        putMember(owner, projectId, member, "VIEWER");
        call(member, delete("/api/v1/projects/" + projectId + "/members/" + member.id()), null)
                .andExpect(status().isNoContent());
        call(member, get("/api/v1/projects/" + projectId), null).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("팀에서 빠지면 프로젝트 접근도 사라지고, MANAGER가 없어진 프로젝트는 팀 OWNER가 새로 지정")
    void teamRemovalAndManagerless() throws Exception {
        Long projectId = createProject(admin, "관리자 프로젝트");
        putMember(admin, projectId, member, "EDITOR");
        events.received.clear();

        call(owner, delete("/api/v1/teams/" + teamId + "/members/" + admin.id()), null)
                .andExpect(status().isNoContent());
        assertThat(projectAccess.findRole(projectId, admin.id())).isEmpty();
        assertThat(events.received).singleElement()
                .satisfies(e -> assertThat(e.removed()).isTrue());

        // OWNER는 멤버가 아니라 프로젝트를 볼 수 없지만, MANAGER 없는 프로젝트 목록에서 찾아 지정할 수 있음
        call(owner, get("/api/v1/projects/" + projectId), null).andExpect(status().isNotFound());
        call(owner, get("/api/v1/teams/" + teamId + "/managerless-projects"), null)
                .andExpect(jsonPath("$[0].id").value(projectId));
        call(member, get("/api/v1/teams/" + teamId + "/managerless-projects"), null)
                .andExpect(status().isForbidden());
        putMember(owner, projectId, owner, "VIEWER").andExpect(status().isNotFound());
        putMember(owner, projectId, member, "MANAGER").andExpect(status().isNoContent());
        call(member, get("/api/v1/projects/" + projectId), null).andExpect(jsonPath("$.myRole").value("MANAGER"));
        // MANAGER가 생겼으니 OWNER 예외는 더 이상 안 됨
        putMember(owner, projectId, owner, "MANAGER").andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("프로젝트 삭제는 MANAGER만, 팀 삭제는 OWNER만")
    void deletes() throws Exception {
        Long projectId = createProject(owner, "지울 프로젝트");
        call(owner, delete("/api/v1/projects/" + projectId), null).andExpect(status().isNoContent());
        call(owner, get("/api/v1/projects/" + projectId), null).andExpect(status().isNotFound());
        createProject(owner, "남은 프로젝트");
        call(admin, delete("/api/v1/teams/" + teamId), null).andExpect(status().isForbidden());
        call(owner, delete("/api/v1/teams/" + teamId), null).andExpect(status().isNoContent());
        call(owner, get("/api/v1/teams/" + teamId), null).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("보관: 읽기 전용(작업·댓글 쓰기 403), 기본 목록에서 빠지고 archived=true로 보임, 보관 해제하면 이전 상태")
    void archive() throws Exception {
        Long projectId = createProject(owner, "보관할 프로젝트");
        putMember(owner, projectId, member, "EDITOR");
        call(owner, patch("/api/v1/projects/" + projectId), """
                {"status":"IN_PROGRESS"}""").andExpect(status().isOk());
        Long taskId = ((Number) json(call(member, post("/api/v1/projects/" + projectId + "/tasks"), """
                {"title":"할 일"}""").andExpect(status().isCreated()), "$.id")).longValue();

        call(member, post("/api/v1/projects/" + projectId + "/archive"), null).andExpect(status().isForbidden());
        call(owner, post("/api/v1/projects/" + projectId + "/archive"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"))
                .andExpect(jsonPath("$.archived").value(true))
                .andExpect(jsonPath("$.myRole").value("VIEWER"))
                .andExpect(jsonPath("$.memberRole").value("MANAGER"));

        // 읽기는 되고 쓰기는 막힘
        call(member, get("/api/v1/projects/" + projectId), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.myRole").value("VIEWER"));
        call(member, get("/api/v1/projects/" + projectId + "/tasks"), null).andExpect(status().isOk());
        call(member, post("/api/v1/projects/" + projectId + "/tasks"), """
                {"title":"새 일"}""").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PROJECT_ARCHIVED"));
        call(member, post("/api/v1/projects/" + projectId + "/comments"), """
                {"targetType":"TASK","targetId":%d,"content":"댓글"}""".formatted(taskId))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("PROJECT_ARCHIVED"));
        call(owner, patch("/api/v1/projects/" + projectId), """
                {"name":"x"}""").andExpect(status().isForbidden());
        assertThat(projectAccess.findRole(projectId, owner.id())).contains(ProjectRole.VIEWER);

        call(member, get("/api/v1/teams/" + teamId + "/projects"), null).andExpect(jsonPath("$.length()").value(0));
        call(member, get("/api/v1/teams/" + teamId + "/projects?archived=true"), null)
                .andExpect(jsonPath("$[0].id").value(projectId));

        call(owner, post("/api/v1/projects/" + projectId + "/unarchive"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.myRole").value("MANAGER"));
        call(member, post("/api/v1/projects/" + projectId + "/tasks"), """
                {"title":"다시 일"}""").andExpect(status().isCreated());
    }

    @Test
    @DisplayName("휴지통: 삭제하면 숨겨지고 복구 가능, 영구 삭제는 휴지통에서 이름을 똑같이 입력해야 함")
    void trash() throws Exception {
        Long projectId = createProject(admin, "휴지통 프로젝트");
        putMember(admin, projectId, member, "EDITOR");

        // 영구 삭제는 휴지통에 있어야 함
        call(admin, post("/api/v1/projects/" + projectId + "/purge"), """
                {"confirmName":"휴지통 프로젝트"}""").andExpect(status().isConflict());

        call(member, delete("/api/v1/projects/" + projectId), null).andExpect(status().isForbidden());
        call(admin, delete("/api/v1/projects/" + projectId), null).andExpect(status().isNoContent());
        call(admin, get("/api/v1/projects/" + projectId), null).andExpect(status().isNotFound());
        call(member, get("/api/v1/teams/" + teamId + "/projects"), null).andExpect(jsonPath("$.length()").value(0));
        assertThat(projectAccess.findRole(projectId, member.id())).isEmpty();

        // 휴지통: MANAGER와 팀 OWNER는 보고, EDITOR는 못 봄
        call(admin, get("/api/v1/teams/" + teamId + "/trash"), null)
                .andExpect(jsonPath("$[0].id").value(projectId))
                .andExpect(jsonPath("$[0].deletedByName").value("관리자"))
                .andExpect(jsonPath("$[0].purgeAt").exists());
        call(owner, get("/api/v1/teams/" + teamId + "/trash"), null).andExpect(jsonPath("$.length()").value(1));
        call(member, get("/api/v1/teams/" + teamId + "/trash"), null).andExpect(jsonPath("$.length()").value(0));
        call(member, post("/api/v1/projects/" + projectId + "/restore"), null).andExpect(status().isNotFound());

        // 복구하면 멤버·역할 그대로
        call(owner, post("/api/v1/projects/" + projectId + "/restore"), null).andExpect(status().isOk());
        call(member, get("/api/v1/projects/" + projectId), null).andExpect(jsonPath("$.myRole").value("EDITOR"));

        // 다시 버리고 영구 삭제: 이름이 다르면 400
        call(admin, delete("/api/v1/projects/" + projectId), null).andExpect(status().isNoContent());
        call(admin, post("/api/v1/projects/" + projectId + "/purge"), """
                {"confirmName":"휴지통"}""").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PROJECT_NAME_MISMATCH"));
        call(admin, post("/api/v1/projects/" + projectId + "/purge"), """
                {"confirmName":" 휴지통 프로젝트 "}""").andExpect(status().isNoContent());
        call(owner, get("/api/v1/teams/" + teamId + "/trash"), null).andExpect(jsonPath("$.length()").value(0));
        call(owner, post("/api/v1/projects/" + projectId + "/restore"), null).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("로그인하지 않으면 401")
    void unauthenticated() throws Exception {
        mvc.perform(get("/api/v1/teams")).andExpect(status().isUnauthorized());
    }

    // ---- helpers ----

    private Login signup(String name) throws Exception {
        String email = "u-" + UUID.randomUUID() + "@example.com";
        ResultActions r = mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"password1","name":"%s"}""".formatted(email, name)))
                .andExpect(status().isCreated());
        String token = json(r, "$.accessToken");
        Long id = ((Number) json(mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + token)),
                "$.id")).longValue();
        return new Login(id, email, token);
    }

    private void joinByLink(Login who, String role) throws Exception {
        String token = json(call(owner, post("/api/v1/teams/" + teamId + "/invitations"), """
                {"type":"LINK","role":"%s"}""".formatted(role)).andExpect(status().isCreated()), "$.token");
        call(who, post("/api/v1/invitations/" + token + "/accept"), null).andExpect(status().isOk());
    }

    private Long createProject(Login who, String name) throws Exception {
        return ((Number) json(call(who, post("/api/v1/teams/" + teamId + "/projects"), """
                {"name":"%s"}""".formatted(name)).andExpect(status().isCreated()), "$.id")).longValue();
    }

    private ResultActions putMember(Login actor, Long projectId, Login target, String role) throws Exception {
        return call(actor, put("/api/v1/projects/" + projectId + "/members/" + target.id()), """
                {"role":"%s"}""".formatted(role));
    }

    private ResultActions call(Login who, MockHttpServletRequestBuilder req, String body) throws Exception {
        req.header("Authorization", "Bearer " + who.token());
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mvc.perform(req);
    }

    @SuppressWarnings("unchecked")
    private static <T> T json(ResultActions r, String path) throws Exception {
        return (T) JsonPath.read(r.andReturn().getResponse().getContentAsString(), path);
    }
}
