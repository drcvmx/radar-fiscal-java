package com.radar.fiscal.cfdi.infrastructure;

import com.radar.fiscal.cfdi.domain.CfdiAuditItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CfdiAuditItemRepository extends JpaRepository<CfdiAuditItem, UUID> {
    List<CfdiAuditItem> findByJobIdOrderByCreatedAtAsc(UUID jobId);
}