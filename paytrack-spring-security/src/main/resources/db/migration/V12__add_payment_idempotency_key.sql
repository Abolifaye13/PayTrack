ALTER TABLE payments
    ADD COLUMN idempotency_key VARCHAR(255);

ALTER TABLE payments
    ADD CONSTRAINT uk_payments_organisation_idempotency
    UNIQUE (organisation_id, idempotency_key);
