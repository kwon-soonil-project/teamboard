package com.teamboard.global.realtime.auth;

import java.util.Optional;

/**
 * STOMP CONNECT 때 받은 액세스 토큰(JWT)을 검증해 사용자 id 를 돌려줍니다.
 * <p>
 * 구현: {@link JwtRealtimeTokenVerifier} (로그인 기능의 AccessTokenVerifier)
 */
public interface RealtimeTokenVerifier {

    /** 유효하면 사용자 id, 아니면 빈 값. */
    Optional<Long> verify(String accessToken);
}
