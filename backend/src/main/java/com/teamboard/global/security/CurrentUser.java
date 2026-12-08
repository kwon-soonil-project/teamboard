package com.teamboard.global.security;

import java.util.Optional;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;

/**
 * 현재 로그인한 사용자의 id(users.id)를 얻는 유일한 진입점입니다.
 * <pre>
 * Long userId = CurrentUser.id();          // 로그인 필수 (없으면 401)
 * Optional&lt;Long&gt; maybe = CurrentUser.findId(); // 로그인 선택
 * </pre>
 * JWT 의 subject 가 userId 이므로 {@code Authentication.getName()} 도 userId 문자열입니다.
 * STOMP 메시지 핸들러에서는 {@code Principal.getName()} 을 같은 방식으로 Long 으로 바꿔 쓰면 됩니다.
 */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static Long id() {
        return findId().orElseThrow(() -> new ApiException(ErrorCode.UNAUTHORIZED));
    }

    public static Optional<Long> findId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return Optional.empty();
        }
        try {
            return Optional.of(Long.valueOf(auth.getName()));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
