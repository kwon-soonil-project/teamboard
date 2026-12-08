package com.teamboard.domain.notification.push;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import tools.jackson.databind.ObjectMapper;

/**
 * 사용자의 모든 구독 기기로 Web Push 를 보냅니다. 비동기로 보내고 결과를 기다리지 않습니다.
 * 푸시 서비스가 404/410 을 돌려주면 그 구독은 지웁니다.
 */
@Component
public class WebPushSender {

    private static final Logger log = LoggerFactory.getLogger(WebPushSender.class);
    private static final Duration TTL = Duration.ofHours(24);

    private final PushSubscriptionRepository subscriptions;
    private final PushSubscriptionService subscriptionService;
    private final VapidKeys vapidKeys;
    private final WebPushProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public WebPushSender(PushSubscriptionRepository subscriptions, PushSubscriptionService subscriptionService,
            VapidKeys vapidKeys, WebPushProperties properties, ObjectMapper objectMapper) {
        this.subscriptions = subscriptions;
        this.subscriptionService = subscriptionService;
        this.vapidKeys = vapidKeys;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    /** 브라우저 서비스 워커(public/sw.js)가 받는 내용. */
    public record PushMessage(String title, String body, String url, String tag) {
    }

    /** 보낸 요청들의 완료 신호 (테스트에서 기다릴 때 씀). */
    public CompletableFuture<Void> send(Long userId, PushMessage message) {
        if (!properties.isEnabled()) {
            return CompletableFuture.completedFuture(null);
        }
        List<PushSubscription> targets = subscriptions.findAllByUserId(userId);
        if (targets.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }
        byte[] payload = objectMapper.writeValueAsBytes(message);
        VapidKeys.Loaded keys = vapidKeys.get();
        return CompletableFuture.allOf(targets.stream()
                .map(s -> sendOne(s, payload, keys))
                .toArray(CompletableFuture[]::new));
    }

    private CompletableFuture<Void> sendOne(PushSubscription s, byte[] payload, VapidKeys.Loaded keys) {
        try {
            URI endpoint = URI.create(s.getEndpoint());
            String audience = endpoint.getScheme() + "://" + endpoint.getRawAuthority();
            byte[] body = WebPushCrypto.encrypt(payload, WebPushCrypto.unb64(s.getP256dh()),
                    WebPushCrypto.unb64(s.getAuth()));
            HttpRequest request = HttpRequest.newBuilder(endpoint)
                    .timeout(Duration.ofSeconds(15))
                    .header("TTL", String.valueOf(TTL.toSeconds()))
                    .header("Content-Encoding", "aes128gcm")
                    .header("Content-Type", "application/octet-stream")
                    .header("Urgency", "normal")
                    .header("Authorization", WebPushCrypto.vapidAuthorization(audience,
                            properties.subjectOrDefault(), Instant.now().plus(Duration.ofHours(12)).getEpochSecond(),
                            keys.privateKey(), keys.publicKey()))
                    .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                    .build();
            return http.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                    .thenAccept(res -> {
                        int status = res.statusCode();
                        if (status == 404 || status == 410) {
                            subscriptionService.removeExpired(s.getEndpoint());
                        } else if (status >= 400) {
                            log.warn("Web Push 실패: status={}, host={}", status, endpoint.getHost());
                        }
                    })
                    .exceptionally(e -> {
                        log.warn("Web Push 전송 오류: host={}", endpoint.getHost(), e);
                        return null;
                    });
        } catch (RuntimeException e) {
            log.warn("Web Push 준비 실패: subscriptionId={}", s.getId(), e);
            return CompletableFuture.completedFuture(null);
        }
    }
}
