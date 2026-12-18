package com.radar.fiscal.cfdi.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "cfdi_audit_items")
public class CfdiAuditItem {
    @Id
    private UUID id;
    @Column(name = "job_id", nullable = false)
    private UUID jobId;
    @Column(name = "cfdi_uuid", nullable = false)
    private UUID cfdiUuid;
    @Column(name = "rfc_emisor", nullable = false, length = 13)
    private String rfcEmisor;
    @Column(name = "rfc_receptor", nullable = false, length = 13)
    private String rfcReceptor;
    @Column(nullable = false, precision = 18, scale = 6)
    private BigDecimal total;
    @Column(name = "metodo_pago", nullable = false, length = 3)
    private String metodoPago;
    @Column(name = "has_payment_complement")
    private Boolean hasPaymentComplement;
    @Column(name = "payment_complement_missing")
    private Boolean paymentComplementMissing;
    @Column(name = "codigo_estatus")
    private String codigoEstatus;
    private String estado;
    @Column(name = "es_cancelable")
    private String esCancelable;
    @Column(name = "estatus_cancelacion")
    private String estatusCancelacion;
    @Column(name = "error_message")
    private String errorMessage;
    @Column(name = "checked_at")
    private Instant checkedAt;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected CfdiAuditItem() {}

    public CfdiAuditItem(UUID jobId, UUID cfdiUuid, String rfcEmisor, String rfcReceptor, BigDecimal total,
                         String metodoPago, Boolean hasPaymentComplement) {
        this.id = UUID.randomUUID();
        this.jobId = jobId;
        this.cfdiUuid = cfdiUuid;
        this.rfcEmisor = rfcEmisor;
        this.rfcReceptor = rfcReceptor;
        this.total = total;
        this.metodoPago = metodoPago;
        this.hasPaymentComplement = hasPaymentComplement;
        if ("PPD".equals(metodoPago)) {
            this.paymentComplementMissing = hasPaymentComplement == null ? null : !hasPaymentComplement;
        } else {
            this.paymentComplementMissing = false;
        }
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getJobId() { return jobId; }
    public UUID getCfdiUuid() { return cfdiUuid; }
    public String getRfcEmisor() { return rfcEmisor; }
    public String getRfcReceptor() { return rfcReceptor; }
    public BigDecimal getTotal() { return total; }
    public String getMetodoPago() { return metodoPago; }
    public Boolean isHasPaymentComplement() { return hasPaymentComplement; }
    public Boolean isPaymentComplementMissing() { return paymentComplementMissing; }
    public String getCodigoEstatus() { return codigoEstatus; }
    public String getEstado() { return estado; }
    public String getEsCancelable() { return esCancelable; }
    public String getEstatusCancelacion() { return estatusCancelacion; }
    public String getErrorMessage() { return errorMessage; }
    public Instant getCheckedAt() { return checkedAt; }
    public Instant getCreatedAt() { return createdAt; }

    public void applySatResult(String codigoEstatus, String estado, String esCancelable, String estatusCancelacion) {
        this.codigoEstatus = codigoEstatus;
        this.estado = estado;
        this.esCancelable = esCancelable;
        this.estatusCancelacion = estatusCancelacion;
        this.checkedAt = Instant.now();
    }

    public void markFailed(String errorMessage) {
        this.errorMessage = errorMessage.length() > 500 ? errorMessage.substring(0, 500) : errorMessage;
        this.checkedAt = Instant.now();
    }
}