package com.teamboard.domain.agent;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.teamboard.domain.user.User;
import com.teamboard.domain.user.UserRepository;

/** {@code Authorization: Bearer tb_agent_...} 를 확인해 에이전트 인증을 만듭니다. */
@Component
public class AgentKeyAuthenticator {

    private final AgentApiKeyRepository keyRepository;
    private final AgentRepository agentRepository;
    private final UserRepository userRepository;

    public AgentKeyAuthenticator(AgentApiKeyRepository keyRepository, AgentRepository agentRepository,
            UserRepository userRepository) {
        this.keyRepository = keyRepository;
        this.agentRepository = agentRepository;
        this.userRepository = userRepository;
    }

    /** 키가 없거나 끊겼거나 만료됐거나 에이전트가 꺼져 있으면 빈 값. */
    @Transactional
    public Optional<AgentAuthenticationToken> authenticate(String plainKey) {
        if (!AgentKeys.looksLikeKey(plainKey)) {
            return Optional.empty();
        }
        LocalDateTime now = LocalDateTime.now();
        return keyRepository.findByKeyHash(AgentKeys.hash(plainKey))
                .filter(key -> key.isUsable(now))
                .flatMap(key -> agentRepository.findById(key.getAgentId())
                        .filter(Agent::isActive)
                        .filter(agent -> userRepository.findById(agent.getUserId()).map(User::isActive).orElse(false))
                        .map(agent -> {
                            keyRepository.touch(key.getId(), now, now.minusMinutes(1));
                            return new AgentAuthenticationToken(agent.getUserId(), agent.getId(), key.getId());
                        }));
    }
}
