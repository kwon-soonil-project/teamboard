package com.teamboard.global.realtime;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.teamboard.global.realtime.presence.PresenceRegistry;
import com.teamboard.global.realtime.presence.PresenceSnapshot.Viewer;

class PresenceRegistryTest {

    PresenceRegistry registry = new PresenceRegistry();

    @Test
    @DisplayName("한 사람이 탭 여러 개로 들어와도 한 번만 보이고, 마지막 탭이 나가야 빠진다")
    void multipleTabs() {
        registry.enter(1L, "s1", 10L, null);
        registry.enter(1L, "s2", 10L, 5L);
        registry.enter(1L, "s3", 20L, null);

        assertThat(registry.snapshot(1L).viewers())
                .containsExactly(new Viewer(10L, List.of(5L)), new Viewer(20L, List.of()));

        registry.leave(1L, "s1");
        assertThat(registry.snapshot(1L).viewers()).extracting(Viewer::userId).containsExactly(10L, 20L);

        assertThat(registry.leaveAll("s2")).containsExactly(1L);
        assertThat(registry.snapshot(1L).viewers()).extracting(Viewer::userId).containsExactly(20L);
    }

    @Test
    @DisplayName("같은 내용으로 다시 들어오면 변경 없음, 없는 세션이 나가도 변경 없음")
    void noChange() {
        assertThat(registry.enter(1L, "s1", 10L, null)).isTrue();
        assertThat(registry.enter(1L, "s1", 10L, null)).isFalse();
        assertThat(registry.enter(1L, "s1", 10L, 3L)).isTrue();
        assertThat(registry.leave(1L, "nope")).isFalse();
        assertThat(registry.leaveAll("nope")).isEmpty();
    }

    @Test
    @DisplayName("프로젝트에서 제외된 사용자는 모든 세션이 빠진다")
    void removeUser() {
        registry.enter(1L, "s1", 10L, null);
        registry.enter(1L, "s2", 10L, null);
        registry.enter(2L, "s1", 10L, null);

        assertThat(registry.removeUser(1L, 10L)).isTrue();
        assertThat(registry.snapshot(1L).viewers()).isEmpty();
        assertThat(registry.snapshot(2L).viewers()).hasSize(1);
    }
}
