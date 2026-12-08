package com.teamboard.global.realtime.presence;

import java.security.Principal;

import org.springframework.context.event.EventListener;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import com.teamboard.global.realtime.RealtimeDestinations;
import com.teamboard.global.realtime.auth.RealtimeUser;

/**
 * 접속자 표시.
 * <p>
 * 클라이언트는 /topic/projects/{id}/presence 를 구독한 뒤 /app/projects/{id}/presence 로 ENTER 를 보냅니다.
 * 목록이 바뀔 때마다 전체 목록({@link PresenceSnapshot})을 토픽으로 보냅니다.
 * 권한 검사는 {@code StompAuthChannelInterceptor} 가 먼저 합니다.
 */
@Controller
public class PresenceController {

    private final PresenceRegistry registry;
    private final SimpMessagingTemplate messaging;

    public PresenceController(PresenceRegistry registry, SimpMessagingTemplate messaging) {
        this.registry = registry;
        this.messaging = messaging;
    }

    @MessageMapping("/projects/{projectId}/presence")
    public void presence(@DestinationVariable Long projectId, @Payload PresenceMessage message,
            Principal principal, SimpMessageHeaderAccessor headers) {
        if (!(principal instanceof RealtimeUser user)) {
            return;
        }
        String sessionId = headers.getSessionId();
        PresenceAction action = message.action() == null ? PresenceAction.ENTER : message.action();
        // ENTER 는 목록이 그대로여도 다시 보냅니다. (새로 들어온 사람이 현재 목록을 받아야 하므로)
        if (action == PresenceAction.ENTER) {
            registry.enter(projectId, sessionId, user.userId(), message.documentId());
            broadcast(projectId);
        } else if (registry.leave(projectId, sessionId)) {
            broadcast(projectId);
        }
    }

    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        registry.leaveAll(event.getSessionId()).forEach(this::broadcast);
    }

    /** 다른 코드(예: 프로젝트에서 제외)가 목록을 바꾼 뒤 부를 수 있습니다. */
    public void broadcast(Long projectId) {
        messaging.convertAndSend(RealtimeDestinations.presenceTopic(projectId), registry.snapshot(projectId));
    }
}
