CREATE TABLE efos_batches (
    id UUID PRIMARY KEY,
    source_url VARCHAR(1000) NOT NULL,
    etag VARCHAR(255),
    last_modified VARCHAR(255),
    fecha_corte DATE,
    sha256 CHAR(64) NOT NULL UNIQUE,
    status VARCHAR(20) NOT NULL,
    row_count INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
