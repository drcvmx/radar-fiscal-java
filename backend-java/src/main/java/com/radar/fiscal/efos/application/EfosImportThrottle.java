package com.radar.fiscal.efos.application;

import com.radar.fiscal.efos.domain.EfosImportState;
import com.radar.fiscal.efos.infrastructure.EfosImportStateRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

@Service
public class EfosImportThrottle {
    private static final Short STATE_ID = 1;
    private static final Duration WINDOW = Duration.ofHours(12);

    private final EfosImportStateRepository repository;

    public EfosImportThrottle(EfosImportStateRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void reserve() {
        reserveAt(Instant.now());
    }

    void reserveAt(Instant now) {
        EfosImportState state = repository.findWithLockById(STATE_ID)
            .orElseGet(() -> repository.save(new EfosImportState(STATE_ID)));

        if (state.getNextAllowedAt() != null && now.isBefore(state.getNextAllowedAt())) {
            throw new EfosImportThrottledException(state.getLastAttemptAt(), state.getNextAllowedAt());
        }

        state.reserve(now, now.plus(WINDOW));
        repository.save(state);
    }

    @Transactional(readOnly = true)
    public ImportStatus status() {
        return statusAt(Instant.now());
    }

    ImportStatus statusAt(Instant now) {
        return repository.findById(STATE_ID).map(state -> {
            Instant next = state.getNextAllowedAt();
            boolean available = next == null || !now.isBefore(next);
            return new ImportStatus(available, state.getLastAttemptAt(), next);
        }).orElseGet(() -> new ImportStatus(true, null, null));
    }

    public record ImportStatus(boolean available, Instant lastAttemptAt, Instant nextAllowedAt) {}
}
