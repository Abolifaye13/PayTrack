ALTER TABLE payments
    ADD COLUMN gateway_event_id VARCHAR(255);

ALTER TABLE payments
    ADD CONSTRAINT uk_payments_gateway_event_id
    UNIQUE (gateway_event_id);
