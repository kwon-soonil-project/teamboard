package com.teamboard.global.realtime;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.user.SimpSession;
import org.springframework.messaging.simp.user.SimpSubscription;
import org.springframework.messaging.simp.user.SimpUser;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

/**
 * 서버 쪽에서 구독을 끊습니다. 프로젝트에서 빠진 사람이 열어 둔 화면으로 계속 변경을 받지 않게 합니다.
 * (Simple Broker 에 UNSUBSCRIBE 메시지를 직접 넣는 방식이라 연결 자체는 유지됩니다.)
 */
@Component
public class RealtimeSubscriptions {

    private final SimpUserRegistry userRegistry;
    private final MessageChannel brokerChannel;

    public RealtimeSubscriptions(SimpUserRegistry userRegistry,
            @Qualifier("brokerChannel") MessageChannel brokerChannel) {
        this.userRegistry = userRegistry;
        this.brokerChannel = brokerChannel;
    }

    /** 사용자의 모든 세션에서 이 프로젝트의 토픽(변경·접속자) 구독을 해제하고, 해제한 수를 돌려줍니다. */
    public int unsubscribeFromProject(Long userId, Long projectId) {
        SimpUser user = userRegistry.getUser(String.valueOf(userId));
        if (user == null) {
            return 0;
        }
        int count = 0;
        for (SimpSession session : user.getSessions()) {
            for (SimpSubscription sub : session.getSubscriptions()) {
                if (projectId.equals(RealtimeDestinations.projectIdOfTopic(sub.getDestination()))) {
                    SimpMessageHeaderAccessor headers = SimpMessageHeaderAccessor.create(SimpMessageType.UNSUBSCRIBE);
                    headers.setSessionId(session.getId());
                    headers.setSubscriptionId(sub.getId());
                    headers.setLeaveMutable(true);
                    brokerChannel.send(MessageBuilder.createMessage(new byte[0], headers.getMessageHeaders()));
                    count++;
                }
            }
        }
        return count;
    }
}
