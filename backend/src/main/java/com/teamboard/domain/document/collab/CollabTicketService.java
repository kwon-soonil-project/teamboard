package com.teamboard.domain.document.collab;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Base64;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.teamboard.domain.document.DocumentDto;
import com.teamboard.domain.document.DocumentRepository;
import com.teamboard.domain.project.ProjectRole;
import com.teamboard.domain.project.permission.ProjectAccess;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 동시 편집 서버 접속권.
 * <p>
 * 로그인한 사용자가 REST 로 받아 Hocuspocus 접속 때 token 으로 넘기고, Hocuspocus 는 이를 그대로
 * {@code POST /internal/collab/auth} 로 보내 확인받습니다. 형식: base64url("userId:documentId:만료epochSec").base64url(HMAC-SHA256).
 * 로그인 토큰(JWT)을 협업 서버로 넘기지 않아도 되고, 짧게 만료됩니다. 권한은 확인할 때 다시 봅니다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CollabTicketService {

    public record Claims(Long userId, Long documentId) {
    }

    private final CollabProperties props;
    private final DocumentRepository documentRepository;
    private final ProjectAccess projectAccess;

    public DocumentDto.CollabTicket issue(Long projectId, Long docId, Long userId) {
        ProjectRole role = projectAccess.require(projectId, userId, ProjectRole.VIEWER);
        documentRepository.findByIdAndProjectIdAndDeletedAtIsNull(docId, projectId)
                .orElseThrow(() -> new ApiException(ErrorCode.DOCUMENT_NOT_FOUND, "문서를 찾을 수 없습니다."));
        Instant expiresAt = Instant.now().plus(props.ticketTtl());
        String payload = userId + ":" + docId + ":" + expiresAt.getEpochSecond();
        String token = b64(payload.getBytes(StandardCharsets.UTF_8)) + "." + b64(sign(payload));
        return new DocumentDto.CollabTicket(token, CollabProperties.documentName(docId),
                !role.atLeast(ProjectRole.EDITOR), LocalDateTime.ofInstant(expiresAt, ZoneId.systemDefault()));
    }

    /** 서명·만료를 확인합니다. 잘못된 접속권이면 null. */
    public Claims verify(String token) {
        if (token == null) {
            return null;
        }
        int dot = token.indexOf('.');
        if (dot <= 0) {
            return null;
        }
        try {
            byte[] payloadBytes = Base64.getUrlDecoder().decode(token.substring(0, dot));
            byte[] sig = Base64.getUrlDecoder().decode(token.substring(dot + 1));
            String payload = new String(payloadBytes, StandardCharsets.UTF_8);
            if (!MessageDigest.isEqual(sign(payload), sig)) {
                return null;
            }
            String[] parts = payload.split(":");
            if (parts.length != 3 || Instant.now().getEpochSecond() > Long.parseLong(parts[2])) {
                return null;
            }
            return new Claims(Long.valueOf(parts[0]), Long.valueOf(parts[1]));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private byte[] sign(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(("collab-ticket:" + props.internalSecret()).getBytes(StandardCharsets.UTF_8),
                    "HmacSHA256"));
            return mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String b64(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
