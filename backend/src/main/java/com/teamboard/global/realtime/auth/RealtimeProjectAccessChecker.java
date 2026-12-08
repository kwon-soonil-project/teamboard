package com.teamboard.global.realtime.auth;

/**
 * 프로젝트 토픽 구독·접속자 발행 권한 검사 (VIEWER 이상이면 허용).
 * <p>
 * 구현: {@link ProjectAccessRealtimeChecker} (프로젝트 권한의 ProjectAccess)
 */
public interface RealtimeProjectAccessChecker {

    boolean canView(Long userId, Long projectId);
}
