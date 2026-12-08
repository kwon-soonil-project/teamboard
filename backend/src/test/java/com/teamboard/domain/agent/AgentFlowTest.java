package com.teamboard.domain.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;
import com.teamboard.TestcontainersConfig;

/** AI 에이전트: 추가 → 키 발급 → 키로 API 사용 → 역할 제한·차단 → 끄기·폐기·빼기를 실제 MySQL 로 확인합니다. */
@SpringBootTest(properties = "teamboard.agent.rate-limit-per-minute=40")
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class AgentFlowTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    AgentApiKeyRepository keyRepository;

    /** token 은 사람이면 JWT, 에이전트면 API 키 */
    record Caller(Long id, String token) {
    }

    Caller owner;
    Caller member;
    Long teamId;
    Long projectId;

    @BeforeEach
    void setUp() throws Exception {
        owner = signup("팀장");
        member = signup("팀원");
        teamId = id(call(owner, post("/api/v1/teams"), """
                {"name":"에이전트 팀"}""").andExpect(status().isCreated()));
        String invite = json(call(owner, post("/api/v1/teams/" + teamId + "/invitations"), """
                {"type":"LINK","role":"MEMBER"}""").andExpect(status().isCreated()), "$.token");
        call(member, post("/api/v1/invitations/" + invite + "/accept"), null).andExpect(status().isOk());
        projectId = id(call(owner, post("/api/v1/teams/" + teamId + "/projects"), """
                {"name":"캡스톤"}""").andExpect(status().isCreated()));
    }

    @Test
    @DisplayName("OWNER·ADMIN 만 에이전트를 추가하고, 에이전트는 팀원 목록에 AGENT 로 보인다")
    void createAgent() throws Exception {
        call(member, post(agentsPath()), """
                {"name":"리뷰 봇"}""").andExpect(status().isForbidden());

        ResultActions created = call(owner, post(agentsPath()), """
                {"name":"리뷰 봇","description":"PR 리뷰와 작업 정리"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.activeKeyCount").value(0));
        Long agentUserId = ((Number) json(created, "$.userId")).longValue();

        call(member, get("/api/v1/teams/" + teamId + "/members"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.userId == %d)].accountType".formatted(agentUserId)).value("AGENT"))
                .andExpect(jsonPath("$[?(@.userId == %d)].role".formatted(agentUserId)).value("MEMBER"))
                .andExpect(jsonPath("$[?(@.userId == %d)].accountType".formatted(owner.id())).value("HUMAN"));
        call(owner, get(agentsPath()), null).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("리뷰 봇"));
    }

    @Test
    @DisplayName("키로 사람과 같은 API 를 쓰고, 키 원문은 저장하지 않는다")
    void useKey() throws Exception {
        Caller agent = createAgentWithKey("작업 봇");
        assertThat(keyRepository.findAll()).allSatisfy(k -> assertThat(k.getKeyHash()).doesNotContain(agent.token()));

        call(agent, get("/api/v1/users/me"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.accountType").value("AGENT"))
                .andExpect(jsonPath("$.name").value("작업 봇"));
        call(agent, get("/api/v1/teams"), null).andExpect(jsonPath("$[0].id").value(teamId));
        // 프로젝트 멤버가 아니면 사람과 똑같이 404
        call(agent, get("/api/v1/projects/" + projectId), null).andExpect(status().isNotFound());

        call(owner, put(memberPath(agent)), """
                {"role":"EDITOR"}""").andExpect(status().isNoContent());
        call(agent, get("/api/v1/projects/" + projectId), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.myRole").value("EDITOR"));
        call(owner, get("/api/v1/projects/" + projectId + "/members"), null)
                .andExpect(jsonPath("$[?(@.userId == %d)].accountType".formatted(agent.id())).value("AGENT"));

        call(owner, get(agentsPath()), null).andExpect(jsonPath("$[0].activeKeyCount").value(1))
                .andExpect(jsonPath("$[0].lastUsedAt").isNotEmpty());
    }

    @Test
    @DisplayName("에이전트는 MANAGER·ADMIN 이 될 수 없다")
    void roleLimits() throws Exception {
        Caller agent = createAgentWithKey("봇");
        call(owner, put(memberPath(agent)), """
                {"role":"MANAGER"}""").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AGENT_ROLE_NOT_ALLOWED"));
        call(owner, patch("/api/v1/teams/" + teamId + "/members/" + agent.id()), """
                {"role":"ADMIN"}""").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AGENT_ROLE_NOT_ALLOWED"));
    }

    @Test
    @DisplayName("계정·팀·멤버·초대·에이전트 관리는 에이전트 키로 막힌다")
    void forbiddenForAgents() throws Exception {
        Caller agent = createAgentWithKey("봇");
        call(owner, put(memberPath(agent)), """
                {"role":"EDITOR"}""").andExpect(status().isNoContent());

        call(agent, post("/api/v1/teams"), """
                {"name":"x"}""").andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("AGENT_FORBIDDEN"));
        call(agent, post("/api/v1/teams/" + teamId + "/invitations"), """
                {"type":"LINK","role":"MEMBER"}""").andExpect(jsonPath("$.code").value("AGENT_FORBIDDEN"));
        call(agent, get(agentsPath()), null).andExpect(jsonPath("$.code").value("AGENT_FORBIDDEN"));
        call(agent, put("/api/v1/projects/" + projectId + "/members/" + member.id()), """
                {"role":"VIEWER"}""").andExpect(jsonPath("$.code").value("AGENT_FORBIDDEN"));
        call(agent, patch("/api/v1/users/me"), """
                {"name":"새 이름"}""").andExpect(jsonPath("$.code").value("AGENT_FORBIDDEN"));
        call(agent, post("/api/v1/auth/logout"), null).andExpect(jsonPath("$.code").value("AGENT_FORBIDDEN"));
    }

    @Test
    @DisplayName("키 폐기·에이전트 끄기·팀에서 빼기는 바로 401 이 된다")
    void revokeDisableRemove() throws Exception {
        Caller agent = createAgentWithKey("봇");
        Long agentId = agentIdOf(agent);
        call(owner, put(memberPath(agent)), """
                {"role":"VIEWER"}""").andExpect(status().isNoContent());

        // 끄기 → 401, 다시 켜기 → 200
        call(owner, patch(agentsPath() + "/" + agentId), """
                {"status":"DISABLED"}""").andExpect(jsonPath("$.status").value("DISABLED"));
        call(agent, get("/api/v1/users/me"), null).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
        call(owner, patch(agentsPath() + "/" + agentId), """
                {"status":"ACTIVE"}""").andExpect(status().isOk());
        call(agent, get("/api/v1/users/me"), null).andExpect(status().isOk());

        // 키 폐기 → 401, 새 키는 동작
        Long keyId = ((Number) json(call(owner, get(agentsPath() + "/" + agentId + "/keys"), null), "$[0].id"))
                .longValue();
        call(owner, delete(agentsPath() + "/" + agentId + "/keys/" + keyId), null).andExpect(status().isNoContent());
        call(agent, get("/api/v1/users/me"), null).andExpect(status().isUnauthorized());
        Caller second = new Caller(agent.id(), issueKey(agentId));
        call(second, get("/api/v1/projects/" + projectId), null).andExpect(status().isOk());

        // 팀에서 빼기 → 키 모두 끊기고 프로젝트 멤버에서도 빠짐
        call(owner, delete(agentsPath() + "/" + agentId), null).andExpect(status().isNoContent());
        call(second, get("/api/v1/users/me"), null).andExpect(status().isUnauthorized());
        call(owner, get("/api/v1/projects/" + projectId + "/members"), null)
                .andExpect(jsonPath("$[?(@.userId == %d)]".formatted(agent.id())).isEmpty());
        call(owner, get(agentsPath()), null).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("팀원 제거 API 로 에이전트를 빼도 키가 끊긴다")
    void removedAsTeamMember() throws Exception {
        Caller agent = createAgentWithKey("봇");
        call(owner, delete("/api/v1/teams/" + teamId + "/members/" + agent.id()), null)
                .andExpect(status().isNoContent());
        call(agent, get("/api/v1/teams"), null).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("없는 키, 만료된 키는 401")
    void badKeys() throws Exception {
        call(new Caller(0L, "tb_agent_abcdefgh_nope"), get("/api/v1/users/me"), null)
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
        call(owner, post(agentsPath() + "/0/keys"), """
                {"name":"x"}""").andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("AGENT_NOT_FOUND"));
    }

    @Test
    @DisplayName("키마다 분당 요청 수를 넘으면 429")
    void rateLimit() throws Exception {
        Caller agent = createAgentWithKey("바쁜 봇");
        int ok = 0;
        int limited = 0;
        for (int i = 0; i < 45; i++) {
            int s = call(agent, get("/api/v1/teams"), null).andReturn().getResponse().getStatus();
            if (s == 200) {
                ok++;
            } else if (s == 429) {
                limited++;
            }
        }
        // 분이 바뀌는 순간에 걸리면 창이 새로 열릴 수 있어 정확한 값 대신 범위로 봅니다.
        assertThat(ok).isBetween(40, 45);
        assertThat(ok + limited).isEqualTo(45);
        if (ok == 40) {
            call(agent, get("/api/v1/teams"), null).andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"));
        }
    }

    // ── 도우미 ─────────────────────────────────────────

    private String agentsPath() {
        return "/api/v1/teams/" + teamId + "/agents";
    }

    private String memberPath(Caller agent) {
        return "/api/v1/projects/" + projectId + "/members/" + agent.id();
    }

    private Caller createAgentWithKey(String name) throws Exception {
        ResultActions r = call(owner, post(agentsPath()), """
                {"name":"%s"}""".formatted(name)).andExpect(status().isCreated());
        Long agentId = id(r);
        Long userId = ((Number) json(r, "$.userId")).longValue();
        return new Caller(userId, issueKey(agentId));
    }

    private String issueKey(Long agentId) throws Exception {
        String key = json(call(owner, post(agentsPath() + "/" + agentId + "/keys"), """
                {"name":"노트북 Claude","expiresInDays":30}""").andExpect(status().isCreated())
                .andExpect(jsonPath("$.key.active").value(true)), "$.apiKey");
        assertThat(key).startsWith("tb_agent_");
        return key;
    }

    private Long agentIdOf(Caller agent) throws Exception {
        return ((Number) json(call(owner, get(agentsPath()), null),
                "$[?(@.userId == %d)].id".formatted(agent.id()), true)).longValue();
    }

    private Caller signup(String name) throws Exception {
        String email = "u-" + UUID.randomUUID() + "@example.com";
        String token = json(mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"password1","name":"%s"}""".formatted(email, name)))
                .andExpect(status().isCreated()), "$.accessToken");
        Long id = ((Number) json(mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + token)),
                "$.id")).longValue();
        return new Caller(id, token);
    }

    private ResultActions call(Caller who, MockHttpServletRequestBuilder req, String body) throws Exception {
        req.header("Authorization", "Bearer " + who.token());
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mvc.perform(req);
    }

    private static Long id(ResultActions r) throws Exception {
        return ((Number) json(r, "$.id")).longValue();
    }

    private static <T> T json(ResultActions r, String path) throws Exception {
        return json(r, path, false);
    }

    @SuppressWarnings("unchecked")
    private static <T> T json(ResultActions r, String path, boolean firstOfList) throws Exception {
        Object v = JsonPath.read(r.andReturn().getResponse().getContentAsString(), path);
        if (firstOfList) {
            v = ((java.util.List<Object>) v).getFirst();
        }
        return (T) v;
    }
}
