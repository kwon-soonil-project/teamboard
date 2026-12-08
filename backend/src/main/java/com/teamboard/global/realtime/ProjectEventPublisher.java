package com.teamboard.global.realtime;

import org.springframework.stereotype.Component;

/**
 * [임시] 실시간·알림 PR이 합쳐지면 그쪽 구현(커밋 뒤 /topic/projects/{projectId} 발행)으로 대체됩니다.
 * 지금은 아무 일도 하지 않습니다.
 */
@Component
public class ProjectEventPublisher {

    public void publish(Long projectId, String type, Long targetId, Long version, Long actorId, Object payload) {
        // 실시간·알림 PR 에서 구현
    }
}
