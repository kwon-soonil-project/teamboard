package com.teamboard.domain.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import com.teamboard.domain.user.User;
import com.teamboard.domain.user.UserResponse;
import com.teamboard.global.security.JwtProperties;

import lombok.RequiredArgsConstructor;

/**
 * 토큰 발급을 한곳에 모은 컴포넌트. 이메일 로그인·회원가입·갱신·(나중에) 소셜 로그인이 모두
 * {@link #issue(User)} 하나를 거칩니다.
 */
@Component
@RequiredArgsConstructor
class TokenIssuer {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final JwtEncoder jwtEncoder;
    private final JwtProperties props;
    private final RefreshTokenRepository refreshTokenRepository;

    /** 액세스 토큰(JWT) + 리프레시 토큰(랜덤 문자열, 해시 저장)을 발급합니다. 트랜잭션 안에서 부르세요. */
    AuthTokens issue(User user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(props.issuer())
                .subject(String.valueOf(user.getId()))
                .issuedAt(now)
                .expiresAt(now.plus(props.accessTokenTtl()))
                .claim("email", user.getEmail())
                .claim("name", user.getName())
                .build();
        String accessToken = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();

        String refreshToken = newRefreshToken();
        refreshTokenRepository.save(new RefreshToken(user.getId(), hash(refreshToken),
                LocalDateTime.now().plus(props.refreshTokenTtl())));

        return new AuthTokens(accessToken, props.accessTokenTtl().toSeconds(), refreshToken,
                UserResponse.from(user));
    }

    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String newRefreshToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
