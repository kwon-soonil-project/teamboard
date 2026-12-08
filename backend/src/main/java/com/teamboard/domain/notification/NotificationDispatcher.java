package com.teamboard.domain.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.teamboard.domain.notification.push.WebPushSender;
import com.teamboard.global.realtime.RealtimeDestinations;

/**
 * 커밋된 알림을 받는 사람에게 전달합니다.
 * <ul>
 *   <li>사이트가 열려 있으면(STOMP 연결 중): /user/queue/notifications 로 실시간 전송. 탭이 가려져 있으면 프론트가 브라우저 알림을 띄웁니다.</li>
 *   <li>사이트가 닫혀 있으면: 등록된 기기로 Web Push (탭이 닫혀 있어도 OS 알림)</li>
 * </ul>
 * 어느 쪽이든 알림함에는 이미 저장돼 있습니다.
 */
@Component
class NotificationDispatcher {

    private static final Logger log = LoggerFactory.getLogger(NotificationDispatcher.class);

    private final SimpMessagingTemplate messaging;
    private final SimpUserRegistry onlineUsers;
    private final WebPushSender webPush;

    NotificationDispatcher(SimpMessagingTemplate messaging, SimpUserRegistry onlineUsers, WebPushSender webPush) {
        this.messaging = messaging;
        this.onlineUsers = onlineUsers;
        this.webPush = webPush;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    void dispatch(NotificationsCreatedEvent event) {
        for (NotificationsCreatedEvent.Delivery d : event.deliveries()) {
            String user = String.valueOf(d.userId());
            NotificationResponse n = d.notification();
            try {
                if (onlineUsers.getUser(user) != null) {
                    messaging.convertAndSendToUser(user, RealtimeDestinations.NOTIFICATION_QUEUE, n);
                } else {
                    webPush.send(d.userId(), new WebPushSender.PushMessage("TeamBoard", n.message(), n.link(),
                            "teamboard-" + n.id()));
                }
            } catch (RuntimeException e) {
                log.warn("알림 전달 실패: userId={}, notificationId={}", d.userId(), n.id(), e);
            }
        }
    }
}
