package com.radar.fiscal.efos.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name="efos_records", uniqueConstraints=@UniqueConstraint(columnNames={"batch_id","record_hash"}))
public class EfosRecord {
    @Id private UUID id;
    @Column(name="batch_id", nullable=false) private UUID batchId;
    @Column(nullable=false, length=13) private String rfc;
    @Column(length=500) private String nombre;
    @Column(length=100) private String situacion;
    @Column(name="fecha_publicacion") private LocalDate fechaPublicacion;
    private String fuente;
    @Column(name="record_hash", nullable=false, length=64) private String recordHash;
    @Column(name="raw_json") private String rawJson;
    @Column(name="created_at", nullable=false) private Instant createdAt;

    protected EfosRecord() {}
    public EfosRecord(UUID batchId, String rfc, String nombre, String situacion, LocalDate fecha, String recordHash, String rawJson) {
        this.id = UUID.randomUUID(); this.batchId = batchId; this.rfc = rfc; this.nombre = nombre;
        this.situacion = situacion; this.fechaPublicacion = fecha; this.fuente = "SAT 69-B";
        this.recordHash = recordHash; this.rawJson = rawJson; this.createdAt = Instant.now();
    }
    public UUID getId() { return id; }
    public UUID getBatchId() { return batchId; }
    public String getRfc() { return rfc; }
    public String getNombre() { return nombre; }
    public String getSituacion() { return situacion; }
    public LocalDate getFechaPublicacion() { return fechaPublicacion; }
    public String getFuente() { return fuente; }
    public String getRecordHash() { return recordHash; }
    public String getRawJson() { return rawJson; }
    public void setFechaPublicacion(LocalDate fechaPublicacion) { this.fechaPublicacion = fechaPublicacion; }
    public void setRawJson(String rawJson) { this.rawJson = rawJson; }
}
