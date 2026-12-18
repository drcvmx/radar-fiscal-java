CREATE TABLE cfdi_audit_items (
    id UUID PRIMARY KEY,
    job_id UUID NOT NULL REFERENCES cfdi_audit_jobs(id) ON DELETE CASCADE,
    cfdi_uuid UUID NOT NULL,
    rfc_emisor VARCHAR(13) NOT NULL,
    rfc_receptor VARCHAR(13) NOT NULL,
    total NUMERIC(18, 6) NOT NULL,
    metodo_pago VARCHAR(3) NOT NULL,
    has_payment_complement BOOLEAN NOT NULL DEFAULT FALSE,
    payment_complement_missing BOOLEAN NOT NULL DEFAULT FALSE,
    codigo_estatus VARCHAR(255),
    estado VARCHAR(50),
    es_cancelable VARCHAR(100),
    estatus_cancelacion VARCHAR(100),
    error_message VARCHAR(500),
    checked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (job_id, cfdi_uuid)
);

CREATE INDEX idx_cfdi_audit_items_uuid ON cfdi_audit_items(cfdi_uuid);
CREATE INDEX idx_cfdi_audit_items_job ON cfdi_audit_items(job_id);