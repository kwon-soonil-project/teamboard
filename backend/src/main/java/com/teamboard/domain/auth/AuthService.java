package com.teamboard.domain.auth;

import java.time.LocalDateTime;
import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.teamboard.domain.auth.oauth.OAuth2UserInfo;
import com.teamboard.domain.user.AuthProvider;
import com.teamboard.domain.user.User;
import com.teamboard.domain.user.UserIdentity;
import com.teamboard.domain.user.UserIdentityRepository;
import com.teamboard.domain.user.UserRepository;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final UserIdentityRepository identityRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenIssuer tokenIssuer;

    /** 회원가입 후 바로 로그인 상태로 토큰을 발급합니다. */
    @Transactional
    public AuthTokens signup(SignupRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new ApiException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }
        User user;
        try {
            user = userRepository.saveAndFlush(
                    User.createLocal(email, passwordEncoder.encode(request.password()), request.name().strip()));
        } catch (DataIntegrityViolationException e) { // 동시에 같은 이메일로 가입
            throw new ApiException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }
        identityRepository.save(new UserIdentity(user, AuthProvider.LOCAL, email, email));
        return issueTokens(user);
    }

    @Transactional
    public AuthTokens login(LoginRequest request) {
        User user = userRepository.findByEmail(normalizeEmail(request.email()))
                .filter(User::isActive)
                .filter(u -> u.getPasswordHash() != null)
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_CREDENTIALS));
        return issueTokens(user);
    }

    /**
     * 리프레시 토큰으로 새 토큰 한 쌍을 발급합니다(기존 토큰은 폐기).
     * 이미 폐기된 토큰이 다시 쓰이면 탈취로 보고 그 사용자의 모든 리프레시 토큰을 폐기합니다.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public AuthTokens refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new ApiException(ErrorCode.INVALID_REFRESH_TOKEN);
        }
        LocalDateTime now = LocalDateTime.now();
        RefreshToken stored = refreshTokenRepository.findByTokenHash(TokenIssuer.hash(refreshToken))
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_REFRESH_TOKEN));
        if (stored.isRevoked()) {
            log.warn("폐기된 리프레시 토큰 재사용 감지: userId={}", stored.getUserId());
            refreshTokenRepository.revokeAllByUserId(stored.getUserId(), now);
            throw new ApiException(ErrorCode.INVALID_REFRESH_TOKEN);
        }
        if (stored.isExpired(now)) {
            throw new ApiException(ErrorCode.INVALID_REFRESH_TOKEN);
        }
        stored.revoke(now);
        User user = userRepository.findById(stored.getUserId())
                .filter(User::isActive)
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_REFRESH_TOKEN));
        return issueTokens(user);
    }

    /** 리프레시 토큰 폐기. 토큰이 없거나 이미 무효여도 조용히 성공합니다. */
    @Transactional
    public void logout(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            return;
        }
        refreshTokenRepository.findByTokenHash(TokenIssuer.hash(refreshToken))
                .ifPresent(t -> t.revoke(LocalDateTime.now()));
    }

    /**
     * 소셜 로그인 성공 후 처리 자리: 로그인 수단으로 사용자를 찾거나 만들고 토큰을 발급합니다.
     * 아직 호출하는 곳은 없고, OAuth2SuccessHandler 를 붙일 때 씁니다.
     */
    @Transactional
    public AuthTokens loginWithIdentity(OAuth2UserInfo info) {
        User user = identityRepository.findByProviderAndProviderUserId(info.provider(), info.providerUserId())
                .map(UserIdentity::getUser)
                .orElseGet(() -> linkOrCreate(info));
        if (!user.isActive()) {
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS);
        }
        return issueTokens(user);
    }

    /** 모든 로그인 경로가 이 메서드로 토큰을 받습니다. */
    public AuthTokens issueTokens(User user) {
        return tokenIssuer.issue(user);
    }

    private User linkOrCreate(OAuth2UserInfo info) {
        String email = info.email() == null ? null : normalizeEmail(info.email());
        if (email == null) {
            throw new ApiException(ErrorCode.INVALID_INPUT, "이메일 제공에 동의해 주세요.");
        }
        User user = userRepository.findByEmail(email)
                .orElseGet(() -> userRepository.save(User.createSocial(email, info.name(), info.profileImageUrl())));
        identityRepository.save(new UserIdentity(user, info.provider(), info.providerUserId(), email));
        return user;
    }

    private static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
