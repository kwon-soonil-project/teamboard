package com.teamboard.domain.agent;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AgentApiKeyRepository extends JpaRepository<AgentApiKey, Long> {

    Optional<AgentApiKey> findByKeyHash(String keyHash);

    Optional<AgentApiKey> findByIdAndAgentId(Long id, Long agentId);

    List<AgentApiKey> findAllByAgentIdOrderById(Long agentId);

    List<AgentApiKey> findAllByAgentIdIn(List<Long> agentIds);

    boolean existsByPrefix(String prefix);

    /** 마지막 사용 시각은 1분에 한 번만 씁니다(요청마다 쓰지 않도록). */
    @Modifying
    @Query("update AgentApiKey k set k.lastUsedAt = :now where k.id = :id"
            + " and (k.lastUsedAt is null or k.lastUsedAt < :threshold)")
    int touch(@Param("id") Long id, @Param("now") LocalDateTime now, @Param("threshold") LocalDateTime threshold);
}
