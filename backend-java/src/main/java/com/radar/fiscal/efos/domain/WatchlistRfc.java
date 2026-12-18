package com.radar.fiscal.efos.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name="watchlist_rfcs")
public class WatchlistRfc {
    @Id private UUID id;
    @Column(nullable=false, unique=true, length=13) private String rfc;
    @Column(nullable=false) private boolean activo;
    @Column(length=500) private String motivo;
    @Column(name="created_at", nullable=false) private Instant createdAt;

    protected WatchlistRfc() {}
    public WatchlistRfc(String rfc, String motivo) {
        this.id=UUID.randomUUID(); this.rfc=rfc.toUpperCase().trim(); this.activo=true;
        this.motivo=motivo; this.createdAt=Instant.now();
    }
    public UUID getId() { return id; }
    public String getRfc() { return rfc; }
    public boolean isActivo() { return activo; }
    public String getMotivo() { return motivo; }
    public void setActivo(boolean activo) { this.activo = activo; }
}
