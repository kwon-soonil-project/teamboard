package com.teamboard.global.realtime;

import org.springframework.stereotype.Component;

/**
 * [임시] 실시간·알림 PR이 합쳐지면 그쪽 파일로 바뀝니다.
 * 진짜 구현은 커밋 뒤 /topic/projects/{projectId}로 이벤트를 보냅니다. 이 자리표시는 아무것도 하지 않습니다.
 */
@Component
public class ProjectEventPublisher {

    public void publish(Long projectId, String type, Long targetId, Long version, Long actorId, Object payload) {
        // 실시간·알림 PR에서 구현
    }
}
