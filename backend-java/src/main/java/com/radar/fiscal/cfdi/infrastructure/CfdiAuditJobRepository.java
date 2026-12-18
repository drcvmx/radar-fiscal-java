package com.radar.fiscal.cfdi.infrastructure;

import com.radar.fiscal.cfdi.domain.CfdiAuditJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CfdiAuditJobRepository extends JpaRepository<CfdiAuditJob, UUID> {}