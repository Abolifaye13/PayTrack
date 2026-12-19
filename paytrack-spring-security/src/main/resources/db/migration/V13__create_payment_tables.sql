-- Phase 2: Payments, Payment Allocations and Discount Entries

-- Required for composite foreign keys and tenant isolation
ALTER TABLE invoices
ADD CONSTRAINT uq_invoice_org_currency
UNIQUE (id, organisation_id, currency);


-- 1. Payments table

CREATE TABLE payments (
    id BIGSERIAL PRIMARY KEY,
    organisation_id BIGINT NOT NULL,
    customer_id BIGINT,
    amount DECIMAL(12,2) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    payment_method VARCHAR(30) NOT NULL,
    reference_number VARCHAR(150),
    value_date DATE NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_payment_organisation
        FOREIGN KEY (organisation_id)
        REFERENCES organisations(id),

    CONSTRAINT chk_payment_amount
        CHECK (amount > 0),

    CONSTRAINT chk_payment_currency
        CHECK (currency ~ '^[A-Z]{3}$'),

    CONSTRAINT chk_payment_method
        CHECK (payment_method IN (
            'BANK_TRANSFER',
            'CHEQUE',
            'ONLINE_GATEWAY'
        )),

    CONSTRAINT uq_payment_org_currency
        UNIQUE (id, organisation_id, currency)
);


-- 2. Payment allocations table

CREATE TABLE payment_allocations (
    id BIGSERIAL PRIMARY KEY,
    payment_id BIGINT NOT NULL,
    invoice_id BIGINT NOT NULL,
    organisation_id BIGINT NOT NULL,
    currency VARCHAR(3) NOT NULL,
    allocated_amount DECIMAL(12,2) NOT NULL,
    allocated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_allocation_organisation
        FOREIGN KEY (organisation_id)
        REFERENCES organisations(id),

    CONSTRAINT fk_allocation_payment
        FOREIGN KEY (payment_id, organisation_id, currency)
        REFERENCES payments(id, organisation_id, currency),

    CONSTRAINT fk_allocation_invoice
        FOREIGN KEY (invoice_id, organisation_id, currency)
        REFERENCES invoices(id, organisation_id, currency),

    CONSTRAINT chk_allocated_amount
        CHECK (allocated_amount > 0)
);


-- 3. Discount entries table

CREATE TABLE discount_entries (
    id BIGSERIAL PRIMARY KEY,
    invoice_id BIGINT NOT NULL,
    payment_id BIGINT NOT NULL,
    organisation_id BIGINT NOT NULL,
    currency VARCHAR(3) NOT NULL,
    discount_amount DECIMAL(12,2) NOT NULL,
    discount_percentage DECIMAL(5,2) NOT NULL,
    reason VARCHAR(255),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_discount_organisation
        FOREIGN KEY (organisation_id)
        REFERENCES organisations(id),

    CONSTRAINT fk_discount_invoice
        FOREIGN KEY (invoice_id, organisation_id, currency)
        REFERENCES invoices(id, organisation_id, currency),

    CONSTRAINT fk_discount_payment
        FOREIGN KEY (payment_id, organisation_id, currency)
        REFERENCES payments(id, organisation_id, currency),

    CONSTRAINT chk_discount_amount
        CHECK (discount_amount > 0),

    CONSTRAINT chk_discount_percentage
        CHECK (
            discount_percentage > 0
            AND discount_percentage <= 100
        )
);


-- 4. Indexes for efficient queries

CREATE INDEX idx_payments_organisation
ON payments(organisation_id);

CREATE INDEX idx_payments_customer
ON payments(organisation_id, customer_id);

CREATE INDEX idx_payments_reference
ON payments(organisation_id, reference_number);

CREATE INDEX idx_allocations_payment
ON payment_allocations(payment_id);

CREATE INDEX idx_allocations_invoice
ON payment_allocations(invoice_id);

CREATE INDEX idx_allocations_organisation
ON payment_allocations(organisation_id);

CREATE INDEX idx_discounts_invoice
ON discount_entries(invoice_id);

CREATE INDEX idx_discounts_payment
ON discount_entries(payment_id);

CREATE INDEX idx_discounts_organisation
ON discount_entries(organisation_id);