package com.teamboard.domain.notification.push;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;

/** 브라우저 알림 구독 등록·해제. */
@Service
public class PushSubscriptionService {

    private final PushSubscriptionRepository repository;

    public PushSubscriptionService(PushSubscriptionRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void subscribe(Long userId, String endpoint, String p256dh, String auth, String userAgent) {
        validate(endpoint, p256dh, auth);
        String hash = hash(endpoint);
        repository.findByEndpointHash(hash).ifPresentOrElse(
                s -> s.update(userId, p256dh, auth, userAgent),
                () -> repository.save(new PushSubscription(userId, endpoint, hash, p256dh, auth, userAgent)));
    }

    @Transactional
    public void unsubscribe(Long userId, String endpoint) {
        repository.deleteByEndpointHashAndUserId(hash(endpoint), userId);
    }

    /** 푸시 서비스가 404/410 으로 "더 이상 없는 구독"이라고 알려 줬을 때. */
    void removeExpired(String endpoint) {
        repository.deleteByEndpointHash(hash(endpoint));
    }

    static String hash(String endpoint) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(endpoint.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void validate(String endpoint, String p256dh, String auth) {
        if (endpoint == null || !endpoint.startsWith("https://") || endpoint.length() > 2048) {
            throw new ApiException(ErrorCode.INVALID_INPUT, "알림 구독 주소가 올바르지 않습니다.");
        }
        try {
            WebPushCrypto.decodePublic(WebPushCrypto.unb64(p256dh));
            if (WebPushCrypto.unb64(auth).length != 16) {
                throw new IllegalArgumentException();
            }
        } catch (RuntimeException e) {
            throw new ApiException(ErrorCode.INVALID_INPUT, "알림 구독 키가 올바르지 않습니다.");
        }
    }
}
