ALTER TABLE efos_batches
    ALTER COLUMN sha256 TYPE VARCHAR(64) USING rtrim(sha256)::VARCHAR(64);

ALTER TABLE efos_records
    ALTER COLUMN record_hash TYPE VARCHAR(64) USING rtrim(record_hash)::VARCHAR(64);