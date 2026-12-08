package com.teamboard.domain.notification;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 알림 보내기·알림함.
 * <p>
 * 다른 기능은 {@link #send(NotificationRequest)} 만 부르면 됩니다. 호출한 트랜잭션 안에서 알림함에 저장하고,
 * 커밋된 뒤 받는 사람에게 실시간으로 보냅니다. 롤백되면 저장도 전송도 하지 않습니다.
 */
@Service
public class NotificationService {

    private static final int MAX_MESSAGE_LENGTH = 500;

    private final NotificationRepository repository;
    private final ApplicationEventPublisher events;

    public NotificationService(NotificationRepository repository, ApplicationEventPublisher events) {
        this.repository = repository;
        this.events = events;
    }

    /** 알림을 저장하고 커밋 뒤 실시간 전송. 실제로 만든 알림 수를 돌려줍니다. */
    @Transactional
    public int send(NotificationRequest request) {
        Objects.requireNonNull(request.type(), "type");
        Objects.requireNonNull(request.message(), "message");
        if (request.recipientIds() == null || request.recipientIds().isEmpty()) {
            return 0;
        }
        Set<Long> recipients = new LinkedHashSet<>(request.recipientIds());
        recipients.remove(null);
        if (request.actorId() != null) {
            recipients.remove(request.actorId());
        }
        if (recipients.isEmpty()) {
            return 0;
        }
        String message = truncate(request.message());
        List<Notification> saved = repository.saveAll(recipients.stream()
                .map(userId -> new Notification(userId, request.type(), request.projectId(), request.targetType(),
                        request.targetId(), request.actorId(), message))
                .toList());
        events.publishEvent(new NotificationsCreatedEvent(saved.stream()
                .map(n -> new NotificationsCreatedEvent.Delivery(n.getUserId(), NotificationResponse.from(n)))
                .toList()));
        return saved.size();
    }

    @Transactional(readOnly = true)
    public Page<NotificationResponse> list(Long userId, boolean unreadOnly, Pageable pageable) {
        Page<Notification> page = unreadOnly
                ? repository.findByUserIdAndReadAtIsNullOrderByIdDesc(userId, pageable)
                : repository.findByUserIdOrderByIdDesc(userId, pageable);
        return page.map(NotificationResponse::from);
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        return repository.countByUserIdAndReadAtIsNull(userId);
    }

    /** 내 알림을 읽음 처리. 남의 알림이거나 없으면 false (컨트롤러가 404). */
    @Transactional
    public boolean markRead(Long userId, Long notificationId) {
        return repository.findByIdAndUserId(notificationId, userId)
                .map(n -> {
                    n.markRead(LocalDateTime.now());
                    return true;
                })
                .orElse(false);
    }

    @Transactional
    public int markAllRead(Long userId) {
        return repository.markAllRead(userId, LocalDateTime.now());
    }

    private static String truncate(String message) {
        return message.length() <= MAX_MESSAGE_LENGTH ? message : message.substring(0, MAX_MESSAGE_LENGTH - 1) + "…";
    }
}
