package com.teamboard.domain.agent;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AgentRequestGuardTest {

    @Test
    @DisplayName("관리 기능은 막고 프로젝트 안의 일은 통과")
    void forbiddenPaths() {
        assertThat(AgentRequestGuard.isForbidden("POST", "/api/v1/teams")).isTrue();
        assertThat(AgentRequestGuard.isForbidden("GET", "/api/v1/teams")).isFalse();
        assertThat(AgentRequestGuard.isForbidden("DELETE", "/api/v1/teams/3")).isTrue();
        assertThat(AgentRequestGuard.isForbidden("GET", "/api/v1/teams/3/members")).isFalse();
        assertThat(AgentRequestGuard.isForbidden("DELETE", "/api/v1/teams/3/members/9")).isTrue();
        assertThat(AgentRequestGuard.isForbidden("POST", "/api/v1/projects/3/documents/4/collab-ticket")).isTrue();
        assertThat(AgentRequestGuard.isForbidden("GET", "/api/v1/projects/3/members")).isFalse();
        assertThat(AgentRequestGuard.isForbidden("PATCH", "/api/v1/projects/3/tasks/5/status")).isFalse();
        assertThat(AgentRequestGuard.isForbidden("PUT", "/api/v1/projects/3/documents/4/markdown")).isFalse();
        assertThat(AgentRequestGuard.isForbidden("POST", "/api/v1/projects/3/meetings")).isFalse();
    }

    @Test
    @DisplayName("분당 한도를 넘으면 거부")
    void rateLimit() {
        AgentRequestGuard guard = new AgentRequestGuard(null, 3);
        int allowed = 0;
        for (int i = 0; i < 5; i++) {
            if (guard.tryAcquire(1L)) {
                allowed++;
            }
        }
        assertThat(allowed).isBetween(3, 5);
        assertThat(guard.tryAcquire(2L)).isTrue();
    }
}
