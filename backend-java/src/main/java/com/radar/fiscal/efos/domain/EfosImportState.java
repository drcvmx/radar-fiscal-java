package com.radar.fiscal.efos.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "efos_import_state")
public class EfosImportState {
    @Id
    private Short id;

    @Column(name = "last_attempt_at")
    private Instant lastAttemptAt;

    @Column(name = "next_allowed_at")
    private Instant nextAllowedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected EfosImportState() {}

    public EfosImportState(Short id) {
        this.id = id;
        this.updatedAt = Instant.now();
    }

    public Short getId() { return id; }
    public Instant getLastAttemptAt() { return lastAttemptAt; }
    public Instant getNextAllowedAt() { return nextAllowedAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void reserve(Instant now, Instant nextAllowedAt) {
        this.lastAttemptAt = now;
        this.nextAllowedAt = nextAllowedAt;
        this.updatedAt = now;
    }
}
