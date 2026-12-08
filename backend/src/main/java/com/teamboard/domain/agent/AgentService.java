package com.teamboard.domain.agent;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.teamboard.domain.agent.AgentDtos.AgentResponse;
import com.teamboard.domain.agent.AgentDtos.ApiKeyResponse;
import com.teamboard.domain.agent.AgentDtos.CreateAgentRequest;
import com.teamboard.domain.agent.AgentDtos.CreateApiKeyRequest;
import com.teamboard.domain.agent.AgentDtos.IssuedApiKeyResponse;
import com.teamboard.domain.agent.AgentDtos.UpdateAgentRequest;
import com.teamboard.domain.team.TeamAccess;
import com.teamboard.domain.team.TeamMember;
import com.teamboard.domain.team.TeamMemberRemovedEvent;
import com.teamboard.domain.team.TeamMemberRepository;
import com.teamboard.domain.team.TeamRole;
import com.teamboard.domain.team.TeamService;
import com.teamboard.domain.user.User;
import com.teamboard.domain.user.UserRepository;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;

/**
 * 팀의 AI 에이전트 추가·끄기·빼기와 API 키 발급·폐기. 모두 팀 OWNER·ADMIN 만 할 수 있습니다.
 * <ul>
 *   <li>에이전트는 users 행(AGENT) + 팀 MEMBER 로 만들어집니다. 프로젝트에는 기존 프로젝트 멤버 API 로 EDITOR·VIEWER 로 넣습니다.</li>
 *   <li>팀에서 빼면(이 API 든 팀원 제거든) 키가 모두 폐기되고 프로젝트 멤버 행도 지워집니다.</li>
 * </ul>
 */
@Service
@Transactional
public class AgentService {

    static final String EMAIL_DOMAIN = "agents.teamboard.invalid";

    private final AgentRepository agentRepository;
    private final AgentApiKeyRepository keyRepository;
    private final UserRepository userRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final TeamAccess teamAccess;
    private final TeamService teamService;

    public AgentService(AgentRepository agentRepository, AgentApiKeyRepository keyRepository,
            UserRepository userRepository, TeamMemberRepository teamMemberRepository, TeamAccess teamAccess,
            TeamService teamService) {
        this.agentRepository = agentRepository;
        this.keyRepository = keyRepository;
        this.userRepository = userRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.teamAccess = teamAccess;
        this.teamService = teamService;
    }

    @Transactional(readOnly = true)
    public List<AgentResponse> list(Long teamId, Long actorId) {
        teamAccess.require(teamId, actorId, TeamRole.ADMIN);
        List<Agent> agents = agentRepository.findAllByTeamIdAndStatusNotOrderById(teamId, AgentStatus.REMOVED);
        Map<Long, User> users = userRepository.findAllById(agents.stream().map(Agent::getUserId).toList()).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        Map<Long, List<AgentApiKey>> keys = keyRepository.findAllByAgentIdIn(agents.stream().map(Agent::getId).toList())
                .stream().collect(Collectors.groupingBy(AgentApiKey::getAgentId));
        return agents.stream().map(a -> toResponse(a, users.get(a.getUserId()), keys.getOrDefault(a.getId(), List.of())))
                .toList();
    }

    public AgentResponse create(Long teamId, Long actorId, CreateAgentRequest req) {
        teamAccess.require(teamId, actorId, TeamRole.ADMIN);
        String email = "agent-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16) + "@" + EMAIL_DOMAIN;
        User user = userRepository.save(User.createAgent(email, req.name().strip()));
        teamMemberRepository.save(new TeamMember(teamId, user.getId(), TeamRole.MEMBER));
        Agent agent = new Agent(user.getId(), teamId, null, actorId);
        agent.updateDescription(req.description());
        agentRepository.save(agent);
        return toResponse(agent, user, List.of());
    }

    public AgentResponse update(Long teamId, Long agentId, Long actorId, UpdateAgentRequest req) {
        teamAccess.require(teamId, actorId, TeamRole.ADMIN);
        Agent agent = loadLive(teamId, agentId);
        User user = userRepository.findById(agent.getUserId()).orElseThrow();
        if (req.name() != null) {
            if (req.name().isBlank()) {
                throw new ApiException(ErrorCode.INVALID_INPUT, "이름을 입력해 주세요.");
            }
            user.updateProfile(req.name().strip(), null);
        }
        if (req.description() != null) {
            agent.updateDescription(req.description());
        }
        if (req.status() != null) {
            if (req.status() == AgentStatus.REMOVED) {
                throw new ApiException(ErrorCode.INVALID_INPUT, "팀에서 빼려면 삭제 요청을 보내 주세요.");
            }
            agent.changeStatus(req.status());
        }
        return toResponse(agent, user, keyRepository.findAllByAgentIdOrderById(agent.getId()));
    }

    /** 팀에서 뺍니다. 팀원 제거와 같은 경로라 프로젝트 멤버 행도 정리되고, 아래 리스너가 키를 폐기합니다. */
    public void remove(Long teamId, Long agentId, Long actorId) {
        teamAccess.require(teamId, actorId, TeamRole.ADMIN);
        Agent agent = loadLive(teamId, agentId);
        if (teamMemberRepository.existsByTeamIdAndUserId(teamId, agent.getUserId())) {
            teamService.removeMember(teamId, actorId, agent.getUserId());
        } else {
            retire(agent);
        }
    }

    @EventListener
    public void onTeamMemberRemoved(TeamMemberRemovedEvent event) {
        agentRepository.findByUserId(event.userId())
                .filter(a -> a.getTeamId().equals(event.teamId()))
                .ifPresent(this::retire);
    }

    @Transactional(readOnly = true)
    public List<ApiKeyResponse> keys(Long teamId, Long agentId, Long actorId) {
        teamAccess.require(teamId, actorId, TeamRole.ADMIN);
        Agent agent = loadLive(teamId, agentId);
        LocalDateTime now = LocalDateTime.now();
        return keyRepository.findAllByAgentIdOrderById(agent.getId()).stream()
                .map(k -> ApiKeyResponse.of(k, now)).toList();
    }

    public IssuedApiKeyResponse issueKey(Long teamId, Long agentId, Long actorId, CreateApiKeyRequest req) {
        teamAccess.require(teamId, actorId, TeamRole.ADMIN);
        Agent agent = loadLive(teamId, agentId);
        AgentKeys.Generated generated = AgentKeys.generate();
        while (keyRepository.existsByPrefix(generated.prefix())) {
            generated = AgentKeys.generate();
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiresAt = req.expiresInDays() == null ? null : now.plusDays(req.expiresInDays());
        AgentApiKey key = keyRepository.save(new AgentApiKey(agent.getId(), req.name().strip(), generated.prefix(),
                generated.hash(), expiresAt, actorId));
        return new IssuedApiKeyResponse(ApiKeyResponse.of(key, now), generated.plain());
    }

    public void revokeKey(Long teamId, Long agentId, Long keyId, Long actorId) {
        teamAccess.require(teamId, actorId, TeamRole.ADMIN);
        Agent agent = loadLive(teamId, agentId);
        keyRepository.findByIdAndAgentId(keyId, agent.getId())
                .orElseThrow(() -> new ApiException(ErrorCode.AGENT_KEY_NOT_FOUND))
                .revoke(LocalDateTime.now());
    }

    private void retire(Agent agent) {
        if (agent.getStatus() == AgentStatus.REMOVED) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        keyRepository.findAllByAgentIdOrderById(agent.getId()).forEach(k -> k.revoke(now));
        agent.changeStatus(AgentStatus.REMOVED);
        userRepository.findById(agent.getUserId()).ifPresent(User::markDeleted);
    }

    private Agent loadLive(Long teamId, Long agentId) {
        return agentRepository.findByIdAndTeamId(agentId, teamId)
                .filter(a -> a.getStatus() != AgentStatus.REMOVED)
                .orElseThrow(() -> new ApiException(ErrorCode.AGENT_NOT_FOUND));
    }

    private static AgentResponse toResponse(Agent a, User user, List<AgentApiKey> keys) {
        LocalDateTime now = LocalDateTime.now();
        return new AgentResponse(a.getId(), a.getUserId(), user == null ? null : user.getName(), a.getDescription(),
                a.getStatus(), a.getCreatedBy(), a.getCreatedAt(), keys.stream().filter(k -> k.isUsable(now)).count(),
                keys.stream().map(AgentApiKey::getLastUsedAt).filter(Objects::nonNull)
                        .max(Comparator.naturalOrder()).orElse(null));
    }
}
