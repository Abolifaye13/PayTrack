-- Add customer and due date references to existing invoices.
ALTER TABLE invoices
    ADD COLUMN customer_id BIGINT,
    ADD COLUMN due_date DATE;

-- Customers belong to an organisation.
CREATE TABLE customers (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    email VARCHAR(255),
    phone VARCHAR(30),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    organisation_id BIGINT NOT NULL,
    CONSTRAINT fk_customer_organisation
        FOREIGN KEY (organisation_id) REFERENCES organisations(id)
);

CREATE INDEX idx_customers_organisation
    ON customers(organisation_id);

CREATE TABLE payments (
    id BIGSERIAL PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    organisation_id BIGINT NOT NULL,
    amount DECIMAL(12,2) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    payment_date DATE NOT NULL,
    reference VARCHAR(150),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_payment_customer
        FOREIGN KEY (customer_id) REFERENCES customers(id),
    CONSTRAINT fk_payment_organisation
        FOREIGN KEY (organisation_id) REFERENCES organisations(id),
    CONSTRAINT chk_payment_amount CHECK (amount > 0)
);

CREATE INDEX idx_payments_customer
    ON payments(customer_id, organisation_id);

CREATE TABLE payment_allocations (
    id BIGSERIAL PRIMARY KEY,
    payment_id BIGINT NOT NULL,
    invoice_id BIGINT NOT NULL,
    amount DECIMAL(12,2) NOT NULL,
    allocated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_allocation_payment
        FOREIGN KEY (payment_id) REFERENCES payments(id),
    CONSTRAINT fk_allocation_invoice
        FOREIGN KEY (invoice_id) REFERENCES invoices(id),
    CONSTRAINT chk_allocation_amount CHECK (amount > 0)
);

CREATE INDEX idx_allocations_invoice
    ON payment_allocations(invoice_id);

CREATE INDEX idx_allocations_payment
    ON payment_allocations(payment_id);

ALTER TABLE invoices
    ADD CONSTRAINT fk_invoice_customer
    FOREIGN KEY (customer_id) REFERENCES customers(id);

CREATE INDEX idx_invoices_customer_due_date
    ON invoices(customer_id, due_date);
