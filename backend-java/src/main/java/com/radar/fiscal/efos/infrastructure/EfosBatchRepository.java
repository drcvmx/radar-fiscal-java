package com.radar.fiscal.efos.infrastructure;

import com.radar.fiscal.efos.domain.EfosBatch;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface EfosBatchRepository extends JpaRepository<EfosBatch, UUID> {
    Optional<EfosBatch> findBySha256(String sha256);
}
