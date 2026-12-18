package com.radar.fiscal.efos.infrastructure;

import com.radar.fiscal.efos.domain.EfosRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface EfosRecordRepository extends JpaRepository<EfosRecord, UUID> {
    List<EfosRecord> findByRfcOrderByFechaPublicacionDesc(String rfc);
    List<EfosRecord> findByBatchId(UUID batchId);
}
