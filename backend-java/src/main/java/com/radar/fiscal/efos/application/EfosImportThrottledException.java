package com.radar.fiscal.efos.application;

import java.time.Instant;

public class EfosImportThrottledException extends RuntimeException {
    private final Instant lastAttemptAt;
    private final Instant nextAllowedAt;

    public EfosImportThrottledException(Instant lastAttemptAt, Instant nextAllowedAt) {
        super("La importación 69-B estará disponible el " + nextAllowedAt);
        this.lastAttemptAt = lastAttemptAt;
        this.nextAllowedAt = nextAllowedAt;
    }

    public Instant getLastAttemptAt() { return lastAttemptAt; }
    public Instant getNextAllowedAt() { return nextAllowedAt; }
}
