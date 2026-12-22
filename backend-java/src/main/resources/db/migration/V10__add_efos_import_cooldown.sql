CREATE TABLE IF NOT EXISTS efos_import_state (
    id SMALLINT PRIMARY KEY,
    last_attempt_at TIMESTAMPTZ,
    next_allowed_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO efos_import_state (id, updated_at)
VALUES (1, CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

CREATE INDEX IF NOT EXISTS idx_efos_import_state_next_allowed_at
    ON efos_import_state(next_allowed_at);
