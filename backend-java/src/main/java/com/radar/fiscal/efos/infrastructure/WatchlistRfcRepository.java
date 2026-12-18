package com.radar.fiscal.efos.infrastructure;

import com.radar.fiscal.efos.domain.WatchlistRfc;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface WatchlistRfcRepository extends JpaRepository<WatchlistRfc, UUID> {
    Optional<WatchlistRfc> findByRfc(String rfc);
}
