CREATE TABLE cfdi_audit_jobs (
    id UUID PRIMARY KEY,
    status VARCHAR(20) NOT NULL,
    requested_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMPTZ,
    invoice_count INTEGER NOT NULL DEFAULT 0,
    successful_count INTEGER NOT NULL DEFAULT 0,
    failed_count INTEGER NOT NULL DEFAULT 0
);

CREATE INDEX idx_cfdi_audit_jobs_requested_at ON cfdi_audit_jobs(requested_at DESC);