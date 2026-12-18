ALTER TABLE cfdi_audit_items
    ALTER COLUMN has_payment_complement DROP NOT NULL,
    ALTER COLUMN payment_complement_missing DROP NOT NULL;