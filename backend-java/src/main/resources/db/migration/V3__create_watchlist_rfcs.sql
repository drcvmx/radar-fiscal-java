CREATE TABLE watchlist_rfcs (
    id UUID PRIMARY KEY,
    rfc VARCHAR(13) NOT NULL,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    motivo VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (rfc)
);
