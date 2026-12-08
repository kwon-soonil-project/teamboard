package com.teamboard.global.realtime;

import java.time.Instant;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * 다른 기능이 "프로젝트 안에서 무언가 바뀌었다"를 알릴 때 쓰는 진입점.
 * <p>
 * 서비스의 @Transactional 메서드 안에서 부르면 <b>커밋된 뒤에만</b> 전송되고, 롤백되면 보내지 않습니다.
 * 트랜잭션 밖에서 부르면 바로 보냅니다.
 *
 * <pre>{@code
 * projectEvents.publish(projectId, ProjectEventTypes.TASK_UPDATED, task.getId(), task.getVersion(),
 *         CurrentUser.id(), TaskResponse.from(task));
 * }</pre>
 */
@Component
public class ProjectEventPublisher {

    private final ApplicationEventPublisher publisher;

    public ProjectEventPublisher(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    public void publish(Long projectId, String type, Long targetId, Long version, Long actorId, Object payload) {
        publish(new ProjectEvent(type, projectId, targetId, version, actorId, payload, Instant.now()));
    }

    public void publish(ProjectEvent event) {
        if (event.projectId() == null || event.type() == null) {
            throw new IllegalArgumentException("projectId 와 type 은 필수입니다.");
        }
        publisher.publishEvent(event);
    }
}
