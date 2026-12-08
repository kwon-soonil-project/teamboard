package com.teamboard.domain.agent;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * 에이전트 API 키 형식: {@code tb_agent_{접두어 8자}_{무작위 32바이트 base64url}}.
 * 접두어는 목록에서 키를 알아보는 용도이고, 인증은 키 전체의 SHA-256 해시로 합니다.
 */
public final class AgentKeys {

    public static final String PREFIX = "tb_agent_";
    private static final String PREFIX_CHARS = "abcdefghijkmnpqrstuvwxyz23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private AgentKeys() {
    }

    public record Generated(String plain, String prefix, String hash) {
    }

    public static boolean looksLikeKey(String token) {
        return token != null && token.startsWith(PREFIX);
    }

    public static Generated generate() {
        StringBuilder prefix = new StringBuilder(8);
        for (int i = 0; i < 8; i++) {
            prefix.append(PREFIX_CHARS.charAt(RANDOM.nextInt(PREFIX_CHARS.length())));
        }
        byte[] secret = new byte[32];
        RANDOM.nextBytes(secret);
        String plain = PREFIX + prefix + "_" + Base64.getUrlEncoder().withoutPadding().encodeToString(secret);
        return new Generated(plain, prefix.toString(), hash(plain));
    }

    public static String hash(String plain) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(plain.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
