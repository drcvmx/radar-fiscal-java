package com.radar.fiscal.efos.application;

import com.radar.fiscal.efos.domain.EfosImportState;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EfosImportThrottleTest {
    @Test
    void rejectsWithinTwelveHourWindow() {
        Instant first = Instant.parse("2026-01-01T10:00:00Z");
        EfosImportState state = new EfosImportState((short) 1);
        Instant next = first.plusSeconds(12 * 60 * 60);
        state.reserve(first, next);

        assertEquals(first, state.getLastAttemptAt());
        assertEquals(next, state.getNextAllowedAt());
    }

    @Test
    void allowsAfterTwelveHourWindow() {
        Instant first = Instant.parse("2026-01-01T10:00:00Z");
        EfosImportState state = new EfosImportState((short) 1);
        state.reserve(first, first.plusSeconds(12 * 60 * 60));

        Instant later = first.plusSeconds(12 * 60 * 60);
        state.reserve(later, later.plusSeconds(12 * 60 * 60));

        assertEquals(later.plusSeconds(12 * 60 * 60), state.getNextAllowedAt());
    }
}
