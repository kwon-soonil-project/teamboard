package com.teamboard.global.realtime;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RealtimeDestinationsTest {

    @Test
    void parsesProjectDestinations() {
        assertThat(RealtimeDestinations.projectIdOfTopic("/topic/projects/12")).isEqualTo(12L);
        assertThat(RealtimeDestinations.projectIdOfTopic("/topic/projects/12/presence")).isEqualTo(12L);
        assertThat(RealtimeDestinations.projectIdOfTopic("/topic/projects/12/other")).isNull();
        assertThat(RealtimeDestinations.projectIdOfTopic("/topic/projects/abc")).isNull();
        assertThat(RealtimeDestinations.projectIdOfTopic("/topic/projects/*")).isNull();
        assertThat(RealtimeDestinations.projectIdOfTopic(null)).isNull();
        assertThat(RealtimeDestinations.projectIdOfAppDestination("/app/projects/7/presence")).isEqualTo(7L);
        assertThat(RealtimeDestinations.projectIdOfAppDestination("/app/projects/7")).isNull();
    }
}
