package com.teamboard.global.realtime.presence;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * 프로젝트별 접속자를 메모리에 둡니다. 서버 한 대 기준이며, 여러 대로 늘리면 Redis 로 옮깁니다.
 * <p>
 * 키는 WebSocket 세션 id 라서 한 사람이 탭을 여러 개 열어도 마지막 탭을 닫을 때 빠집니다.
 */
@Component
public class PresenceRegistry {

    /** projectId → (sessionId → 접속 정보) */
    private final Map<Long, Map<String, Entry>> projects = new ConcurrentHashMap<>();

    private record Entry(Long userId, Long documentId) {
    }

    /** 들어오거나 보는 문서가 바뀜. 목록이 바뀌었으면 true. */
    public boolean enter(Long projectId, String sessionId, Long userId, Long documentId) {
        Entry next = new Entry(userId, documentId);
        Entry prev = projects.computeIfAbsent(projectId, id -> new ConcurrentHashMap<>()).put(sessionId, next);
        return !Objects.equals(prev, next);
    }

    /** 나감. 목록이 바뀌었으면 true. */
    public boolean leave(Long projectId, String sessionId) {
        Map<String, Entry> sessions = projects.get(projectId);
        if (sessions == null) {
            return false;
        }
        boolean removed = sessions.remove(sessionId) != null;
        projects.computeIfPresent(projectId, (id, s) -> s.isEmpty() ? null : s);
        return removed;
    }

    /** 연결이 끊긴 세션을 모든 프로젝트에서 빼고, 목록이 바뀐 프로젝트 id 를 돌려줍니다. */
    public List<Long> leaveAll(String sessionId) {
        List<Long> changed = new ArrayList<>();
        for (Long projectId : List.copyOf(projects.keySet())) {
            if (leave(projectId, sessionId)) {
                changed.add(projectId);
            }
        }
        return changed;
    }

    public PresenceSnapshot snapshot(Long projectId) {
        Map<String, Entry> sessions = projects.getOrDefault(projectId, Map.of());
        Map<Long, Set<Long>> byUser = new TreeMap<>();
        for (Entry e : sessions.values()) {
            Set<Long> docs = byUser.computeIfAbsent(e.userId(), id -> new TreeSet<>());
            if (e.documentId() != null) {
                docs.add(e.documentId());
            }
        }
        List<PresenceSnapshot.Viewer> viewers = byUser.entrySet().stream()
                .map(en -> new PresenceSnapshot.Viewer(en.getKey(), List.copyOf(en.getValue())))
                .sorted(Comparator.comparing(PresenceSnapshot.Viewer::userId))
                .toList();
        return new PresenceSnapshot(projectId, viewers);
    }

    /** 사용자가 프로젝트에서 제외됐을 때 그 사용자의 모든 세션을 뺍니다. 목록이 바뀌었으면 true. */
    public boolean removeUser(Long projectId, Long userId) {
        Map<String, Entry> sessions = projects.get(projectId);
        if (sessions == null) {
            return false;
        }
        boolean removed = sessions.values().removeIf(e -> e.userId().equals(userId));
        projects.computeIfPresent(projectId, (id, s) -> s.isEmpty() ? null : s);
        return removed;
    }
}
