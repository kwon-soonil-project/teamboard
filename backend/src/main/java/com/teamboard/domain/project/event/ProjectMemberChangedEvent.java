package com.teamboard.domain.project.event;

import com.teamboard.domain.project.ProjectRole;

/**
 * 프로젝트 멤버의 역할이 바뀌거나(추가 포함) 프로젝트에서 빠졌을 때 발행합니다.
 * 실시간·알림 쪽에서 @TransactionalEventListener(AFTER_COMMIT)로 받아 화면과 알림을 갱신합니다.
 *
 * @param newRole 새 역할. 프로젝트에서 빠졌거나 프로젝트가 삭제됐으면 null
 * @param actorId 변경한 사용자
 */
public record ProjectMemberChangedEvent(Long projectId, Long userId, ProjectRole newRole, Long actorId) {

    public boolean removed() {
        return newRole == null;
    }
}
