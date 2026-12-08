package com.teamboard.domain.agent;

import java.time.LocalDateTime;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AgentDtos {

    private AgentDtos() {
    }

    public record CreateAgentRequest(
            @NotBlank @Size(max = 50) String name,
            @Size(max = 300) String description) {
    }

    /** 준 필드만 바꿉니다. status 는 ACTIVE(켜기)·DISABLED(끄기)만 받습니다. 팀에서 빼려면 DELETE. */
    public record UpdateAgentRequest(
            @Size(min = 1, max = 50) String name,
            @Size(max = 300) String description,
            AgentStatus status) {
    }

    public record AgentResponse(
            Long id,
            Long userId,
            String name,
            String description,
            AgentStatus status,
            Long createdBy,
            LocalDateTime createdAt,
            long activeKeyCount,
            LocalDateTime lastUsedAt) {
    }

    public record CreateApiKeyRequest(
            @NotBlank @Size(max = 100) String name,
            @Min(1) @Max(3650) Integer expiresInDays) {
    }

    public record ApiKeyResponse(
            Long id,
            String name,
            String prefix,
            LocalDateTime expiresAt,
            LocalDateTime lastUsedAt,
            LocalDateTime revokedAt,
            Long createdBy,
            LocalDateTime createdAt,
            boolean active) {

        static ApiKeyResponse of(AgentApiKey k, LocalDateTime now) {
            return new ApiKeyResponse(k.getId(), k.getName(), k.getPrefix(), k.getExpiresAt(), k.getLastUsedAt(),
                    k.getRevokedAt(), k.getCreatedBy(), k.getCreatedAt(), k.isUsable(now));
        }
    }

    /** 발급 직후 한 번만 키 원문(apiKey)을 돌려줍니다. 다시 볼 수 없습니다. */
    public record IssuedApiKeyResponse(ApiKeyResponse key, String apiKey) {
    }
}
