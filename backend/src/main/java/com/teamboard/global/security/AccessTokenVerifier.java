package com.teamboard.global.security;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;

import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * HTTP 필터 밖에서 액세스 토큰을 직접 검증할 때 씁니다.
 * (STOMP CONNECT 인터셉터, Hocuspocus 용 /internal/collab/auth 등)
 * <pre>Long userId = accessTokenVerifier.verify(token);</pre>
 */
@Component
@RequiredArgsConstructor
public class AccessTokenVerifier {

    private final JwtDecoder jwtDecoder;

    /** 유효하면 userId, 아니면 ApiException(INVALID_TOKEN). "Bearer " 접두사는 있어도 됩니다. */
    public Long verify(String token) {
        if (token == null || token.isBlank()) {
            throw new ApiException(ErrorCode.INVALID_TOKEN);
        }
        String raw = token.regionMatches(true, 0, "Bearer ", 0, 7) ? token.substring(7) : token;
        try {
            Jwt jwt = jwtDecoder.decode(raw.trim());
            return Long.valueOf(jwt.getSubject());
        } catch (JwtException | NumberFormatException e) {
            throw new ApiException(ErrorCode.INVALID_TOKEN);
        }
    }
}
