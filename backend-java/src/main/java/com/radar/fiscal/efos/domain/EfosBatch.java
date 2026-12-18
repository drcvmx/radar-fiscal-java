package com.radar.fiscal.efos.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "efos_batches")
public class EfosBatch {
    @Id
    private UUID id;
    @Column(name="source_url", nullable=false)
    private String sourceUrl;
    private String etag;
    @Column(name="last_modified")
    private String lastModified;
    @Column(name="fecha_corte")
    private LocalDate fechaCorte;
    @Column(nullable=false, unique=true, length=64)
    private String sha256;
    @Column(nullable=false)
    private String status;
    @Column(name="row_count", nullable=false)
    private int rowCount;
    @Column(name="created_at", nullable=false)
    private Instant createdAt;

    protected EfosBatch() {}
    public EfosBatch(String sourceUrl, String etag, String lastModified, String sha256) {
        this.id = UUID.randomUUID(); this.sourceUrl = sourceUrl; this.etag = etag;
        this.lastModified = lastModified; this.sha256 = sha256; this.status = "COMPLETED";
        this.createdAt = Instant.now();
    }
    public UUID getId() { return id; }
    public String getSourceUrl() { return sourceUrl; }
    public String getEtag() { return etag; }
    public String getLastModified() { return lastModified; }
    public String getSha256() { return sha256; }
    public String getStatus() { return status; }
    public int getRowCount() { return rowCount; }
    public Instant getCreatedAt() { return createdAt; }
    public void setRowCount(int rowCount) { this.rowCount = rowCount; }
}
