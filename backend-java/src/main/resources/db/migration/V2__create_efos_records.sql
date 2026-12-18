CREATE TABLE efos_records (
    id UUID PRIMARY KEY,
    batch_id UUID NOT NULL REFERENCES efos_batches(id),
    rfc VARCHAR(13) NOT NULL,
    nombre VARCHAR(500),
    situacion VARCHAR(100),
    fecha_publicacion DATE,
    fuente VARCHAR(255),
    record_hash CHAR(64) NOT NULL,
    raw_json TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (batch_id, record_hash)
);
CREATE INDEX idx_efos_records_rfc ON efos_records(rfc);
CREATE INDEX idx_efos_records_situacion ON efos_records(situacion);
