package com.radar.fiscal.cfdi.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "cfdi_audit_jobs")
public class CfdiAuditJob {
    @Id
    private UUID id;
    @Column(nullable = false)
    private String status;
    @Column(name = "requested_at", nullable = false)
    private Instant requestedAt;
    @Column(name = "completed_at")
    private Instant completedAt;
    @Column(name = "invoice_count", nullable = false)
    private int invoiceCount;
    @Column(name = "successful_count", nullable = false)
    private int successfulCount;
    @Column(name = "failed_count", nullable = false)
    private int failedCount;

    protected CfdiAuditJob() {}

    public CfdiAuditJob(int invoiceCount) {
        this.id = UUID.randomUUID();
        this.status = "PROCESSING";
        this.requestedAt = Instant.now();
        this.invoiceCount = invoiceCount;
    }

    public UUID getId() { return id; }
    public String getStatus() { return status; }
    public Instant getRequestedAt() { return requestedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public int getInvoiceCount() { return invoiceCount; }
    public int getSuccessfulCount() { return successfulCount; }
    public int getFailedCount() { return failedCount; }

    public void complete(int successfulCount, int failedCount) {
        this.successfulCount = successfulCount;
        this.failedCount = failedCount;
        this.status = failedCount == 0 ? "COMPLETED" : successfulCount == 0 ? "FAILED" : "COMPLETED_WITH_ERRORS";
        this.completedAt = Instant.now();
    }
}