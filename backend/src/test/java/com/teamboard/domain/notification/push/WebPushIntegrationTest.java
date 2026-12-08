package com.teamboard.domain.notification.push;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.interfaces.ECPublicKey;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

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

import com.sun.net.httpserver.HttpServer;
import com.teamboard.TestcontainersConfig;
import com.teamboard.domain.notification.NotificationRequest;
import com.teamboard.domain.notification.NotificationService;
import com.teamboard.domain.notification.NotificationType;

import tools.jackson.databind.ObjectMapper;

/**
 * 가짜 푸시 서비스(로컬 HTTP 서버)를 띄워, 사이트에 접속해 있지 않은 사용자에게 알림이 Web Push 로 가는지 확인합니다.
 */
@SpringBootTest(properties = "teamboard.notification.meeting-reminder.enabled=false")
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class WebPushIntegrationTest {

    record Received(String path, Map<String, List<String>> headers, byte[] body) {
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    PushSubscriptionRepository subscriptions;
    @Autowired
    NotificationService notifications;
    @Autowired
    VapidKeys vapidKeys;
    @Autowired
    ObjectMapper objectMapper;

    HttpServer pushService;
    final BlockingQueue<Received> received = new LinkedBlockingQueue<>();

    @BeforeEach
    void setUp() throws Exception {
        for (long id = 1; id <= 2; id++) {
            jdbc.update("""
                    INSERT IGNORE INTO users (id, email, name, status, created_at, updated_at)
                    VALUES (?, ?, ?, 'ACTIVE', NOW(6), NOW(6))
                    """, id, "push" + id + "@test.local", "사용자" + id);
        }
        jdbc.update("delete from push_subscriptions");
        pushService = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        pushService.createContext("/", exchange -> {
            received.add(new Received(exchange.getRequestURI().getPath(), exchange.getRequestHeaders(),
                    exchange.getRequestBody().readAllBytes()));
            exchange.sendResponseHeaders(exchange.getRequestURI().getPath().startsWith("/gone") ? 410 : 201, -1);
            exchange.close();
        });
        pushService.start();
    }

    @AfterEach
    void tearDown() {
        pushService.stop(0);
    }

    String url(String path) {
        return "http://127.0.0.1:" + pushService.getAddress().getPort() + path;
    }

    @Test
    @DisplayName("구독 API: 공개키 조회, 등록(같은 기기는 갱신), 해제, 잘못된 키는 400")
    void subscriptionApi() throws Exception {
        mvc.perform(get("/api/v1/push-subscriptions/public-key").with(user("1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.publicKey").value(vapidKeys.publicKeyBase64()));

        KeyPair ua = WebPushCrypto.generateKeyPair();
        String body = """
                {"endpoint":"https://push.example.com/abc","keys":{"p256dh":"%s","auth":"%s"}}
                """.formatted(WebPushCrypto.b64(WebPushCrypto.encodePublic((ECPublicKey) ua.getPublic())),
                WebPushCrypto.b64(WebPushCrypto.randomBytes(16)));
        mvc.perform(post("/api/v1/push-subscriptions").with(user("1")).contentType(MediaType.APPLICATION_JSON)
                .content(body)).andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/push-subscriptions").with(user("2")).contentType(MediaType.APPLICATION_JSON)
                .content(body)).andExpect(status().isNoContent());
        assertThat(subscriptions.findAll()).singleElement().extracting(PushSubscription::getUserId).isEqualTo(2L);

        mvc.perform(post("/api/v1/push-subscriptions").with(user("1")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"endpoint\":\"https://push.example.com/x\",\"keys\":{\"p256dh\":\"AAAA\",\"auth\":\"AAAA\"}}"))
                .andExpect(status().isBadRequest());

        mvc.perform(delete("/api/v1/push-subscriptions").with(user("2")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"endpoint\":\"https://push.example.com/abc\"}")).andExpect(status().isNoContent());
        assertThat(subscriptions.findAll()).isEmpty();
    }

    @Test
    @DisplayName("접속해 있지 않은 사용자에게는 등록한 기기로 암호화된 Web Push 가 가고, 410 이면 구독을 지운다")
    @SuppressWarnings("unchecked")
    void pushesToOfflineUser() throws Exception {
        KeyPair ua = WebPushCrypto.generateKeyPair();
        byte[] auth = WebPushCrypto.randomBytes(16);
        String p256dh = WebPushCrypto.b64(WebPushCrypto.encodePublic((ECPublicKey) ua.getPublic()));
        for (String path : List.of("/ok", "/gone")) {
            String endpoint = url(path);
            subscriptions.save(new PushSubscription(1L, endpoint, PushSubscriptionService.hash(endpoint), p256dh,
                    WebPushCrypto.b64(auth), "test"));
        }

        notifications.send(new NotificationRequest(List.of(1L), NotificationType.TASK_ASSIGNED, 10L, "TASK", 7L,
                "'보고서' 작업의 담당자가 되었습니다.", 2L));

        Received first = received.poll(10, TimeUnit.SECONDS);
        Received second = received.poll(10, TimeUnit.SECONDS);
        assertThat(first).isNotNull();
        assertThat(second).isNotNull();
        Received ok = first.path().equals("/ok") ? first : second;

        assertThat(ok.headers().get("Content-encoding")).containsExactly("aes128gcm");
        assertThat(ok.headers().get("Ttl")).containsExactly("86400");
        assertThat(ok.headers().get("Authorization").getFirst())
                .startsWith("vapid t=").endsWith("k=" + vapidKeys.publicKeyBase64());
        Map<String, Object> message = objectMapper.readValue(
                new String(WebPushCryptoTest.decrypt(ok.body(), ua, auth), StandardCharsets.UTF_8), Map.class);
        assertThat(message).containsEntry("title", "TeamBoard")
                .containsEntry("body", "'보고서' 작업의 담당자가 되었습니다.")
                .containsEntry("url", "/projects/10/tasks?taskId=7");

        for (int i = 0; i < 50 && subscriptions.count() > 1; i++) {
            Thread.sleep(100);
        }
        assertThat(subscriptions.findAll()).singleElement()
                .extracting(PushSubscription::getEndpoint).isEqualTo(url("/ok"));
    }
}
