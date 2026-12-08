package com.teamboard.global.realtime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** 커밋이 끝난 {@link ProjectEvent} 를 STOMP 프로젝트 토픽으로 보냅니다. */
@Component
public class ProjectEventRelay {

    private static final Logger log = LoggerFactory.getLogger(ProjectEventRelay.class);

    private final SimpMessagingTemplate messaging;

    public ProjectEventRelay(SimpMessagingTemplate messaging) {
        this.messaging = messaging;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void relay(ProjectEvent event) {
        try {
            messaging.convertAndSend(RealtimeDestinations.projectTopic(event.projectId()), event);
        } catch (RuntimeException e) {
            // 실시간 전송 실패가 이미 커밋된 요청을 실패로 만들지 않도록 기록만 합니다.
            log.warn("실시간 이벤트 전송 실패: type={}, projectId={}", event.type(), event.projectId(), e);
        }
    }
}
