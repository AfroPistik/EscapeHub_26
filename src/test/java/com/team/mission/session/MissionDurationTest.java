package com.team.mission.session;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MissionDurationTest {

    @Test
    void duration_isCompletedAtMinusStartedAtInSeconds() {
        Instant startedAt = Instant.parse("2026-12-07T17:00:00Z");
        Clock clock = Clock.fixed(Instant.parse("2026-12-07T18:02:05Z"), ZoneOffset.UTC);

        assertEquals(3725L, MissionProgress.durationSeconds(startedAt, Instant.now(clock)));
    }

    @Test
    void duration_countsBreaksToo() {
        Instant startedAt = Instant.parse("2026-12-01T10:00:00Z");
        Instant completedAt = Instant.parse("2026-12-02T10:00:00Z");

        assertEquals(86_400L, MissionProgress.durationSeconds(startedAt, completedAt));
    }

    @Test
    void duration_isNullWhileSessionIsNotCompleted() {
        Instant startedAt = Instant.parse("2026-12-07T17:00:00Z");

        assertNull(MissionProgress.durationSeconds(startedAt, null));
    }
}