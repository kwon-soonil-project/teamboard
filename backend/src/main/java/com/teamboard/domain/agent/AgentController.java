package com.teamboard.domain.agent;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.teamboard.domain.agent.AgentDtos.AgentResponse;
import com.teamboard.domain.agent.AgentDtos.ApiKeyResponse;
import com.teamboard.domain.agent.AgentDtos.CreateAgentRequest;
import com.teamboard.domain.agent.AgentDtos.CreateApiKeyRequest;
import com.teamboard.domain.agent.AgentDtos.IssuedApiKeyResponse;
import com.teamboard.domain.agent.AgentDtos.UpdateAgentRequest;
import com.teamboard.global.security.CurrentUser;

/** 팀 설정 > 에이전트. 팀 OWNER·ADMIN 전용이고, 에이전트 키로는 부를 수 없습니다. */
@RestController
@RequestMapping("/api/v1/teams/{teamId}/agents")
public class AgentController {

    private final AgentService agentService;

    public AgentController(AgentService agentService) {
        this.agentService = agentService;
    }

    @GetMapping
    public List<AgentResponse> list(@PathVariable Long teamId) {
        return agentService.list(teamId, CurrentUser.id());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AgentResponse create(@PathVariable Long teamId, @Valid @RequestBody CreateAgentRequest request) {
        return agentService.create(teamId, CurrentUser.id(), request);
    }

    @PatchMapping("/{agentId}")
    public AgentResponse update(@PathVariable Long teamId, @PathVariable Long agentId,
            @Valid @RequestBody UpdateAgentRequest request) {
        return agentService.update(teamId, agentId, CurrentUser.id(), request);
    }

    @DeleteMapping("/{agentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable Long teamId, @PathVariable Long agentId) {
        agentService.remove(teamId, agentId, CurrentUser.id());
    }

    @GetMapping("/{agentId}/keys")
    public List<ApiKeyResponse> keys(@PathVariable Long teamId, @PathVariable Long agentId) {
        return agentService.keys(teamId, agentId, CurrentUser.id());
    }

    @PostMapping("/{agentId}/keys")
    @ResponseStatus(HttpStatus.CREATED)
    public IssuedApiKeyResponse issueKey(@PathVariable Long teamId, @PathVariable Long agentId,
            @Valid @RequestBody CreateApiKeyRequest request) {
        return agentService.issueKey(teamId, agentId, CurrentUser.id(), request);
    }

    @DeleteMapping("/{agentId}/keys/{keyId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeKey(@PathVariable Long teamId, @PathVariable Long agentId, @PathVariable Long keyId) {
        agentService.revokeKey(teamId, agentId, keyId, CurrentUser.id());
    }
}
