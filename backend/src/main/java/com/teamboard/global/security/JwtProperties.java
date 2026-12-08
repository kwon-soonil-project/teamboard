package com.teamboard.global.security;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** application.yml 의 teamboard.jwt.* */
@ConfigurationProperties("teamboard.jwt")
public record JwtProperties(
        String secret,
        String issuer,
        Duration accessTokenTtl,
        Duration refreshTokenTtl,
        boolean refreshCookieSecure) {
}
