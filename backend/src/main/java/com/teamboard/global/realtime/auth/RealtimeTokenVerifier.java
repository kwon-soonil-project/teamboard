package com.teamboard.global.realtime.auth;

import java.util.Optional;

/**
 * STOMP CONNECT 때 받은 액세스 토큰(JWT)을 검증해 사용자 id 를 돌려줍니다.
 * <p>
 * 로그인 기능의 JWT 검증 코드로 구현한 빈을 하나 등록하면 그 빈을 씁니다.
 * 빈이 없으면 연결을 거부합니다. (개발용 {@code teamboard.realtime.dev-auth=true} 예외)
 */
public interface RealtimeTokenVerifier {

    /** 유효하면 사용자 id, 아니면 빈 값. */
    Optional<Long> verify(String accessToken);
}
