package com.teamboard.global.realtime.presence;

import java.util.List;

/**
 * 서버 → 클라이언트. /topic/projects/{id}/presence 로 매번 전체 목록을 보냅니다.
 * 이름·프로필은 프론트가 프로젝트 멤버 목록에서 userId 로 찾아 씁니다.
 */
public record PresenceSnapshot(Long projectId, List<Viewer> viewers) {

    /**
     * @param userId      접속 중인 사용자
     * @param documentIds 그 사용자가 열어 둔 문서 id (여러 탭이면 여러 개)
     */
    public record Viewer(Long userId, List<Long> documentIds) {
    }
}
