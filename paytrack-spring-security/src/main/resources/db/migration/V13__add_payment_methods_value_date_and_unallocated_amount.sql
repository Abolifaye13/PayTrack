ALTER TABLE payments
    ADD COLUMN payment_method VARCHAR(30) NOT NULL DEFAULT 'GATEWAY',
    ADD COLUMN value_date DATE;

UPDATE payments
SET value_date = payment_date
WHERE value_date IS NULL;

ALTER TABLE payments
    ALTER COLUMN value_date SET NOT NULL;

ALTER TABLE payments
    ADD COLUMN unallocated_amount DECIMAL(12,2);

UPDATE payments p
SET unallocated_amount = p.amount - COALESCE(
    (
        SELECT SUM(a.amount)
        FROM payment_allocations a
        WHERE a.payment_id = p.id
    ),
    0
);

ALTER TABLE payments
    ALTER COLUMN unallocated_amount SET NOT NULL;

ALTER TABLE payments
    ADD CONSTRAINT chk_payment_unallocated_nonnegative
    CHECK (unallocated_amount >= 0 AND unallocated_amount <= amount);

ALTER TABLE payments
    ADD CONSTRAINT chk_payment_method
    CHECK (payment_method IN ('BANK_TRANSFER', 'CHEQUE', 'GATEWAY'));
