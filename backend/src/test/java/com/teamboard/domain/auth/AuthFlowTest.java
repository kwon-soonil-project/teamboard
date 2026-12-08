package com.teamboard.domain.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.jayway.jsonpath.JsonPath;
import com.teamboard.TestcontainersConfig;
import com.teamboard.domain.user.AuthProvider;
import com.teamboard.domain.user.UserIdentityRepository;
import com.teamboard.global.security.AccessTokenVerifier;

import jakarta.servlet.http.Cookie;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class AuthFlowTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    UserIdentityRepository identityRepository;

    @Autowired
    AccessTokenVerifier accessTokenVerifier;

    private static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    private MvcResult signup(String email, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s","name":"홍길동"}""".formatted(email, password)))
                .andReturn();
    }

    private static String accessToken(MvcResult r) throws Exception {
        return JsonPath.read(r.getResponse().getContentAsString(), "$.accessToken");
    }

    @Test
    @DisplayName("회원가입 → 내 정보 → 갱신(회전) → 로그아웃 흐름")
    void fullFlow() throws Exception {
        String email = uniqueEmail();
        MvcResult signup = signup(email.toUpperCase(), "password1");
        assertThat(signup.getResponse().getStatus()).isEqualTo(201);
        Cookie refresh1 = signup.getResponse().getCookie(AuthController.REFRESH_COOKIE);
        assertThat(refresh1).isNotNull();
        assertThat(refresh1.isHttpOnly()).isTrue();
        assertThat(refresh1.getPath()).isEqualTo("/api/v1/auth");

        String token = accessToken(signup);
        Long userId = accessTokenVerifier.verify("Bearer " + token);
        assertThat(identityRepository.findByProviderAndProviderUserId(AuthProvider.LOCAL, email)).isPresent();

        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId))
                .andExpect(jsonPath("$.email").value(email)) // 소문자로 저장
                .andExpect(jsonPath("$.name").value("홍길동"));

        mvc.perform(patch("/api/v1/users/me").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"김철수\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("김철수"));

        // 갱신: 새 토큰 한 쌍
        MvcResult refreshed = mvc.perform(post("/api/v1/auth/refresh").cookie(refresh1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.id").value(userId))
                .andReturn();
        Cookie refresh2 = refreshed.getResponse().getCookie(AuthController.REFRESH_COOKIE);
        assertThat(refresh2.getValue()).isNotEqualTo(refresh1.getValue());

        // 이전 리프레시 토큰 재사용 → 거부 + 그 사용자의 토큰 전부 폐기
        mvc.perform(post("/api/v1/auth/refresh").cookie(refresh1))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
        mvc.perform(post("/api/v1/auth/refresh").cookie(refresh2))
                .andExpect(status().isUnauthorized());

        // 다시 로그인 → 로그아웃 → 그 리프레시 토큰은 무효
        MvcResult login = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"password1\"}".formatted(email)))
                .andExpect(status().isOk())
                .andReturn();
        Cookie refresh3 = login.getResponse().getCookie(AuthController.REFRESH_COOKIE);
        mvc.perform(post("/api/v1/auth/logout").cookie(refresh3))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge(AuthController.REFRESH_COOKIE, 0));
        mvc.perform(post("/api/v1/auth/refresh").cookie(refresh3))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("같은 이메일로 다시 가입하면 409")
    void duplicateEmail() throws Exception {
        String email = uniqueEmail();
        signup(email, "password1");
        MvcResult again = signup(email, "password2");
        assertThat(again.getResponse().getStatus()).isEqualTo(409);
        assertThat(again.getResponse().getContentAsString()).contains("EMAIL_ALREADY_EXISTS");
    }

    @Test
    @DisplayName("잘못된 비밀번호·없는 이메일은 같은 401")
    void badCredentials() throws Exception {
        String email = uniqueEmail();
        signup(email, "password1");
        for (String body : new String[] {
                "{\"email\":\"%s\",\"password\":\"wrong-pass1\"}".formatted(email),
                "{\"email\":\"nobody@example.com\",\"password\":\"password1\"}" }) {
            mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        }
    }

    @Test
    @DisplayName("입력 검증 실패는 400 + 필드별 메시지")
    void validation() throws Exception {
        mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"not-an-email\",\"password\":\"short\",\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.details.fields.email").exists())
                .andExpect(jsonPath("$.details.fields.password").exists())
                .andExpect(jsonPath("$.details.fields.name").exists());
    }

    @Test
    @DisplayName("토큰 없이·잘못된 토큰으로 내 정보 요청은 401")
    void meRequiresToken() throws Exception {
        mvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer abc.def.ghi"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }
}
