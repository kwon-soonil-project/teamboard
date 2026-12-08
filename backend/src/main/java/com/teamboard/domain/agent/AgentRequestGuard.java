package com.teamboard.domain.agent;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.server.PathContainer;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import com.teamboard.global.error.ErrorCode;
import com.teamboard.global.security.JsonSecurityErrorHandler;

/**
 * 에이전트 키로 들어온 요청만 검사합니다. 사람 요청은 그대로 지나갑니다.
 * <ul>
 *   <li>키마다 분당 요청 수 제한 (넘으면 429 TOO_MANY_REQUESTS)</li>
 *   <li>계정·팀·멤버·초대·에이전트 관리, 동시 편집 접속권 같은 기능은 막음 (403 AGENT_FORBIDDEN)</li>
 * </ul>
 * 작업·회의·문서처럼 프로젝트 안의 일은 막지 않고, 프로젝트 역할(EDITOR·VIEWER) 확인에 맡깁니다.
 */
public class AgentRequestGuard extends OncePerRequestFilter {

    private record Rule(Set<String> methods, PathPattern pattern) {

        boolean matches(String method, PathContainer path) {
            return (methods.isEmpty() || methods.contains(method)) && pattern.matches(path);
        }
    }

    private static final PathPatternParser PARSER = new PathPatternParser();

    /** 에이전트에게 막는 요청. methods 가 비어 있으면 모든 메서드. */
    private static final List<Rule> FORBIDDEN = List.of(
            rule("/api/v1/auth/**"),
            rule("/api/v1/users/me", "PATCH"),
            rule("/api/v1/teams", "POST"),
            rule("/api/v1/teams/{teamId}", "PATCH", "DELETE"),
            rule("/api/v1/teams/{teamId}/members/**", "POST", "PUT", "PATCH", "DELETE"),
            rule("/api/v1/teams/{teamId}/invitations/**"),
            rule("/api/v1/invitations/**"),
            rule("/api/v1/teams/{teamId}/agents/**"),
            rule("/api/v1/teams/{teamId}/projects", "POST"),
            rule("/api/v1/teams/{teamId}/managerless-projects"),
            rule("/api/v1/projects/{projectId}", "PATCH", "DELETE"),
            rule("/api/v1/projects/{projectId}/members/**", "POST", "PUT", "PATCH", "DELETE"),
            rule("/api/v1/projects/{projectId}/documents/{docId}/collab-ticket"),
            rule("/api/v1/push/**"));

    private static Rule rule(String pattern, String... methods) {
        return new Rule(Set.of(methods), PARSER.parse(pattern));
    }

    private final JsonSecurityErrorHandler errorWriter;
    private final int limitPerMinute;
    private final ConcurrentHashMap<Long, long[]> windows = new ConcurrentHashMap<>();

    public AgentRequestGuard(JsonSecurityErrorHandler errorWriter, int limitPerMinute) {
        this.errorWriter = errorWriter;
        this.limitPerMinute = limitPerMinute;
    }

    public static boolean isForbidden(String method, String path) {
        PathContainer container = PathContainer.parsePath(path);
        return FORBIDDEN.stream().anyMatch(r -> r.matches(method, container));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof AgentAuthenticationToken agent) {
            if (!tryAcquire(agent.getKeyId())) {
                errorWriter.write(response, ErrorCode.TOO_MANY_REQUESTS);
                return;
            }
            String path = request.getRequestURI().substring(request.getContextPath().length());
            if (isForbidden(request.getMethod(), path)) {
                errorWriter.write(response, ErrorCode.AGENT_FORBIDDEN);
                return;
            }
        }
        chain.doFilter(request, response);
    }

    /** 고정 1분 창. 서버 한 대 기준이며, 여러 대로 늘리면 Redis 같은 공유 저장소로 옮깁니다. */
    boolean tryAcquire(Long keyId) {
        long minute = System.currentTimeMillis() / 60_000;
        long[] w = windows.compute(keyId, (k, cur) -> {
            if (cur == null || cur[0] != minute) {
                return new long[] {minute, 1};
            }
            cur[1]++;
            return cur;
        });
        if (windows.size() > 10_000) {
            windows.entrySet().removeIf(e -> e.getValue()[0] < minute);
        }
        return w[1] <= limitPerMinute;
    }
}
