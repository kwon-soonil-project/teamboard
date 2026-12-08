package com.teamboard.global.realtime.auth;

/**
 * 프로젝트 토픽 구독·접속자 발행 권한 검사 (VIEWER 이상이면 허용).
 * <p>
 * 팀·프로젝트 권한 코드(ProjectAccess)로 구현한 빈을 하나 등록하면 그 빈을 씁니다.
 * 빈이 없으면 거부합니다. (개발용 {@code teamboard.realtime.dev-auth=true} 예외)
 */
public interface RealtimeProjectAccessChecker {

    boolean canView(Long userId, Long projectId);
}
