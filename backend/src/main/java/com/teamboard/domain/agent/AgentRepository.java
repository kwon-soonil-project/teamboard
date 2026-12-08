package com.teamboard.domain.agent;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AgentRepository extends JpaRepository<Agent, Long> {

    Optional<Agent> findByIdAndTeamId(Long id, Long teamId);

    Optional<Agent> findByUserId(Long userId);

    List<Agent> findAllByTeamIdAndStatusNotOrderById(Long teamId, AgentStatus status);
}
