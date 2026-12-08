package com.teamboard.domain.agent;

import java.util.List;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * API 키로 인증된 에이전트. {@link #getName()} 은 사람 JWT 와 같이 users.id 문자열이라
 * {@code CurrentUser.id()} 와 프로젝트 권한 확인이 그대로 동작합니다.
 */
public class AgentAuthenticationToken extends AbstractAuthenticationToken {

    public static final String AUTHORITY = "AGENT";

    private final Long userId;
    private final Long agentId;
    private final Long keyId;

    public AgentAuthenticationToken(Long userId, Long agentId, Long keyId) {
        super(List.of(new SimpleGrantedAuthority(AUTHORITY)));
        this.userId = userId;
        this.agentId = agentId;
        this.keyId = keyId;
        setAuthenticated(true);
    }

    @Override
    public Object getCredentials() {
        return "";
    }

    @Override
    public Object getPrincipal() {
        return String.valueOf(userId);
    }

    @Override
    public String getName() {
        return String.valueOf(userId);
    }

    public Long getUserId() {
        return userId;
    }

    public Long getAgentId() {
        return agentId;
    }

    public Long getKeyId() {
        return keyId;
    }
}
