package com.teamboard.domain.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.teamboard.global.realtime.RealtimeDestinations;

/**
 * 커밋된 알림을 받는 사람의 WebSocket 세션(/user/queue/notifications)으로 보냅니다.
 * 접속해 있지 않으면 알림함에만 남습니다. (탭이 닫혀 있을 때의 Web Push 는 다음 단계에서 이 자리에 붙입니다.)
 */
@Component
class NotificationDispatcher {

    private static final Logger log = LoggerFactory.getLogger(NotificationDispatcher.class);

    private final SimpMessagingTemplate messaging;

    NotificationDispatcher(SimpMessagingTemplate messaging) {
        this.messaging = messaging;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    void dispatch(NotificationsCreatedEvent event) {
        for (NotificationsCreatedEvent.Delivery d : event.deliveries()) {
            try {
                messaging.convertAndSendToUser(String.valueOf(d.userId()), RealtimeDestinations.NOTIFICATION_QUEUE,
                        d.notification());
            } catch (RuntimeException e) {
                log.warn("알림 실시간 전송 실패: userId={}, notificationId={}", d.userId(), d.notification().id(), e);
            }
        }
    }
}
