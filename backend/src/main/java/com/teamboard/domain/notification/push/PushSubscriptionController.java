package com.teamboard.domain.notification.push;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.teamboard.global.security.CurrentUser;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 브라우저 알림(Web Push) 구독.
 * 프론트는 public-key 로 pushManager.subscribe 를 한 뒤 그 결과(subscription.toJSON())를 그대로 POST 합니다.
 */
@RestController
@RequestMapping("/api/v1/push-subscriptions")
public class PushSubscriptionController {

    private final PushSubscriptionService service;
    private final VapidKeys vapidKeys;
    private final WebPushProperties properties;

    public PushSubscriptionController(PushSubscriptionService service, VapidKeys vapidKeys,
            WebPushProperties properties) {
        this.service = service;
        this.vapidKeys = vapidKeys;
        this.properties = properties;
    }

    @GetMapping("/public-key")
    public PublicKeyResponse publicKey() {
        return new PublicKeyResponse(properties.isEnabled(), properties.isEnabled() ? vapidKeys.publicKeyBase64() : null);
    }

    @PostMapping
    public ResponseEntity<Void> subscribe(@Valid @RequestBody SubscribeRequest request,
            @RequestHeader(value = "User-Agent", required = false) String userAgent) {
        service.subscribe(CurrentUser.id(), request.endpoint(), request.keys().p256dh(), request.keys().auth(),
                userAgent);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    public ResponseEntity<Void> unsubscribe(@Valid @RequestBody UnsubscribeRequest request) {
        service.unsubscribe(CurrentUser.id(), request.endpoint());
        return ResponseEntity.noContent().build();
    }

    public record PublicKeyResponse(boolean enabled, String publicKey) {
    }

    public record SubscribeRequest(@NotBlank String endpoint, @NotNull @Valid Keys keys) {
        public record Keys(@NotBlank String p256dh, @NotBlank String auth) {
        }
    }

    public record UnsubscribeRequest(@NotBlank String endpoint) {
    }
}
