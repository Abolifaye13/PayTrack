CREATE TABLE recurring_invoice_templates (
    id BIGSERIAL PRIMARY KEY,
    template_name VARCHAR(150) NOT NULL,
    issue_day INTEGER NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    retention_percentage DECIMAL(5,2) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    supplier_state VARCHAR(100),
    customer_state VARCHAR(100),
    organisation_id BIGINT NOT NULL,

    CONSTRAINT fk_recurring_template_organisation
        FOREIGN KEY (organisation_id)
        REFERENCES organisations(id),

    CONSTRAINT chk_recurring_issue_day
        CHECK (issue_day >= 1 AND issue_day <= 31),

    CONSTRAINT chk_recurring_retention
        CHECK (
            retention_percentage >= 0
            AND retention_percentage <= 100
        )
);

CREATE TABLE recurring_invoice_template_lines (
    id BIGSERIAL PRIMARY KEY,
    quantity DECIMAL(12,3) NOT NULL,
    unit_price DECIMAL(12,2) NOT NULL,
    discount DECIMAL(12,2) NOT NULL,
    gst_rate DECIMAL(5,2) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    template_id BIGINT NOT NULL,

    CONSTRAINT fk_recurring_template_line
        FOREIGN KEY (template_id)
        REFERENCES recurring_invoice_templates(id)
        ON DELETE CASCADE
);

ALTER TABLE invoices
ADD COLUMN recurring_template_id BIGINT,
ADD COLUMN billing_period DATE;

ALTER TABLE invoices
ADD CONSTRAINT fk_invoice_recurring_template
    FOREIGN KEY (recurring_template_id)
    REFERENCES recurring_invoice_templates(id);

ALTER TABLE invoices
ADD CONSTRAINT chk_invoice_recurring_period
    CHECK (
        (recurring_template_id IS NULL AND billing_period IS NULL)
        OR
        (recurring_template_id IS NOT NULL AND billing_period IS NOT NULL)
    );

ALTER TABLE invoices
ADD CONSTRAINT uq_invoice_recurring_period
    UNIQUE (recurring_template_id, billing_period);