package com.teamboard.global.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.messaging.converter.JacksonJsonMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import com.teamboard.TestcontainersConfig;
import com.teamboard.domain.notification.NotificationRequest;
import com.teamboard.domain.notification.NotificationService;
import com.teamboard.domain.notification.NotificationType;
import com.teamboard.domain.project.ProjectRole;
import com.teamboard.domain.project.event.ProjectMemberChangedEvent;
import com.teamboard.global.realtime.auth.RealtimeProjectAccessChecker;
import com.teamboard.global.realtime.auth.RealtimeTokenVerifier;

/**
 * 실제 STOMP 클라이언트로 접속해 인증·구독 권한·이벤트 전달·알림 전달·접속자 표시를 확인합니다.
 * JWT·권한 구현 대신 테스트용 빈을 씁니다: 토큰 "user-{id}" 가 유효하고, 프로젝트 1 은 사용자 1·2만 볼 수 있습니다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "teamboard.notification.meeting-reminder.enabled=false")
@Import({TestcontainersConfig.class, RealtimeIntegrationTest.FakeSecurity.class})
class RealtimeIntegrationTest {

    @TestConfiguration
    static class FakeSecurity {
        @Bean
        @Primary
        RealtimeTokenVerifier tokenVerifier() {
            return token -> token.startsWith("user-")
                    ? Optional.of(Long.valueOf(token.substring(5)))
                    : Optional.empty();
        }

        @Bean
        @Primary
        RealtimeProjectAccessChecker accessChecker() {
            return (userId, projectId) -> projectId == 1L && (userId == 1L || userId == 2L);
        }
    }

    @LocalServerPort
    int port;

    @Autowired
    ProjectEventPublisher projectEvents;

    @Autowired
    NotificationService notifications;

    @Autowired
    TransactionTemplate tx;

    @Autowired
    ApplicationEventPublisher springEvents;

    WebSocketStompClient client;

    @AfterEach
    void tearDown() {
        if (client != null) {
            client.stop();
        }
    }

    @Test
    @DisplayName("커밋된 변경 이벤트만 프로젝트 구독자에게 전달된다")
    void projectEventsAfterCommit() throws Exception {
        StompSession session = connect("user-1");
        BlockingQueue<Map<String, Object>> received = subscribe(session, "/topic/projects/1");

        // 롤백된 트랜잭션의 이벤트는 가지 않는다
        tx.executeWithoutResult(status -> {
            projectEvents.publish(1L, ProjectEventTypes.TASK_CREATED, 99L, 0L, 2L, Map.of("title", "롤백"));
            status.setRollbackOnly();
        });
        tx.executeWithoutResult(status ->
                projectEvents.publish(1L, ProjectEventTypes.TASK_UPDATED, 5L, 3L, 2L, Map.of("title", "기획서")));

        Map<String, Object> event = received.poll(5, TimeUnit.SECONDS);
        assertThat(event).isNotNull();
        assertThat(event).containsEntry("type", "TASK_UPDATED").containsEntry("targetId", 5).containsEntry("version", 3);
        assertThat(event.get("payload")).isEqualTo(Map.of("title", "기획서"));
        assertThat(received.poll(500, TimeUnit.MILLISECONDS)).isNull();
    }

    @Test
    @DisplayName("토큰이 없거나 틀리면 연결이 거부된다")
    void rejectsInvalidToken() {
        assertThatThrownBy(() -> connect("wrong")).isInstanceOf(ExecutionException.class);
        assertThatThrownBy(() -> connect(null)).isInstanceOf(ExecutionException.class);
    }

    @Test
    @DisplayName("멤버가 아닌 프로젝트는 구독할 수 없다")
    void rejectsSubscriptionWithoutAccess() throws Exception {
        CompletableFuture<Throwable> error = new CompletableFuture<>();
        StompSession session = connect("user-3", error);
        session.subscribe("/topic/projects/1", new MapHandler(new LinkedBlockingQueue<>()));
        assertThat(error.get(5, TimeUnit.SECONDS)).isNotNull();
    }

    @Test
    @DisplayName("알림은 받는 사람에게만, 행동한 본인은 빼고 전달된다")
    void notificationsToUser() throws Exception {
        StompSession user1 = connect("user-1");
        StompSession user2 = connect("user-2");
        BlockingQueue<Map<String, Object>> inbox1 = subscribe(user1, "/user/queue/notifications");
        BlockingQueue<Map<String, Object>> inbox2 = subscribe(user2, "/user/queue/notifications");

        int created = notifications.send(new NotificationRequest(List.of(1L, 2L), NotificationType.TASK_ASSIGNED,
                1L, "TASK", 5L, "기획서 작성에 배정되었습니다.", 2L));

        assertThat(created).isEqualTo(1);
        Map<String, Object> n = inbox1.poll(5, TimeUnit.SECONDS);
        assertThat(n).isNotNull()
                .containsEntry("type", "TASK_ASSIGNED")
                .containsEntry("message", "기획서 작성에 배정되었습니다.")
                .containsEntry("read", false);
        assertThat(inbox2.poll(500, TimeUnit.MILLISECONDS)).isNull();
    }

    @Test
    @DisplayName("접속자 목록이 들어오고 나갈 때마다 전체로 전달된다")
    @SuppressWarnings("unchecked")
    void presence() throws Exception {
        StompSession user1 = connect("user-1");
        BlockingQueue<Map<String, Object>> presence = subscribe(user1, "/topic/projects/1/presence");
        user1.send("/app/projects/1/presence", Map.of("action", "ENTER"));
        assertThat(viewerIds(presence.poll(5, TimeUnit.SECONDS))).containsExactly(1);

        StompSession user2 = connect("user-2");
        user2.send("/app/projects/1/presence", Map.of("action", "ENTER", "documentId", 7));
        Map<String, Object> snapshot = presence.poll(5, TimeUnit.SECONDS);
        assertThat(viewerIds(snapshot)).containsExactly(1, 2);
        assertThat(((List<Map<String, Object>>) snapshot.get("viewers")).get(1)).containsEntry("documentIds", List.of(7));

        user2.disconnect();
        assertThat(viewerIds(presence.poll(5, TimeUnit.SECONDS))).containsExactly(1);
    }

    @Test
    @DisplayName("프로젝트에서 빠지면 MEMBER_REMOVED·알림을 받고, 그 뒤 변경은 더 받지 않는다")
    void removedMemberIsCutOff() throws Exception {
        StompSession user1 = connect("user-1");
        StompSession user2 = connect("user-2");
        BlockingQueue<Map<String, Object>> events1 = subscribe(user1, "/topic/projects/1");
        BlockingQueue<Map<String, Object>> events2 = subscribe(user2, "/topic/projects/1");
        BlockingQueue<Map<String, Object>> inbox1 = subscribe(user1, "/user/queue/notifications");

        tx.executeWithoutResult(s -> springEvents.publishEvent(
                new ProjectMemberChangedEvent(1L, 2L, ProjectRole.EDITOR, 1L)));
        assertThat(events1.poll(5, TimeUnit.SECONDS)).containsEntry("type", "MEMBER_CHANGED");
        assertThat(events2.poll(5, TimeUnit.SECONDS)).containsEntry("type", "MEMBER_CHANGED");

        tx.executeWithoutResult(s -> springEvents.publishEvent(
                new ProjectMemberChangedEvent(1L, 1L, null, 2L)));
        assertThat(events1.poll(5, TimeUnit.SECONDS)).containsEntry("type", "MEMBER_REMOVED").containsEntry("targetId", 1);
        assertThat(events2.poll(5, TimeUnit.SECONDS)).containsEntry("type", "MEMBER_REMOVED");
        assertThat(inbox1.poll(5, TimeUnit.SECONDS)).containsEntry("type", "PROJECT_REMOVED");

        projectEvents.publish(1L, ProjectEventTypes.TASK_UPDATED, 5L, 4L, 2L, null);
        assertThat(events2.poll(5, TimeUnit.SECONDS)).containsEntry("type", "TASK_UPDATED");
        assertThat(events1.poll(500, TimeUnit.MILLISECONDS)).isNull();
    }

    @SuppressWarnings("unchecked")
    private static List<Object> viewerIds(Map<String, Object> snapshot) {
        assertThat(snapshot).isNotNull();
        return ((List<Map<String, Object>>) snapshot.get("viewers")).stream().map(v -> v.get("userId")).toList();
    }

    private StompSession connect(String token) throws Exception {
        return connect(token, new CompletableFuture<>());
    }

    private StompSession connect(String token, CompletableFuture<Throwable> errors) throws Exception {
        if (client == null) {
            client = new WebSocketStompClient(new StandardWebSocketClient());
            client.setMessageConverter(new JacksonJsonMessageConverter());
        }
        StompHeaders connectHeaders = new StompHeaders();
        if (token != null) {
            connectHeaders.add("Authorization", "Bearer " + token);
        }
        WebSocketHttpHeaders httpHeaders = new WebSocketHttpHeaders();
        httpHeaders.setOrigin("http://localhost:5173");
        return client.connectAsync("ws://localhost:" + port + "/ws", httpHeaders, connectHeaders,
                new StompSessionHandlerAdapter() {
                    @Override
                    public void handleFrame(StompHeaders headers, Object payload) {
                        errors.complete(new IllegalStateException(String.valueOf(headers.get("message"))));
                    }

                    @Override
                    public void handleTransportError(StompSession session, Throwable exception) {
                        errors.complete(exception);
                    }
                }).get(5, TimeUnit.SECONDS);
    }

    private static BlockingQueue<Map<String, Object>> subscribe(StompSession session, String destination)
            throws InterruptedException {
        BlockingQueue<Map<String, Object>> queue = new LinkedBlockingQueue<>();
        session.subscribe(destination, new MapHandler(queue));
        Thread.sleep(300); // SUBSCRIBE 가 서버에 등록될 시간을 줍니다.
        return queue;
    }

    private record MapHandler(BlockingQueue<Map<String, Object>> queue) implements StompFrameHandler {
        @Override
        public Type getPayloadType(StompHeaders headers) {
            return Map.class;
        }

        @Override
        @SuppressWarnings("unchecked")
        public void handleFrame(StompHeaders headers, Object payload) {
            queue.add((Map<String, Object>) payload);
        }
    }
}
