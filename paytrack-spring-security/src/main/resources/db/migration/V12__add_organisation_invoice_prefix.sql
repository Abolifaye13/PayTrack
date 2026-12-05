ALTER TABLE organisations
ADD COLUMN invoice_prefix VARCHAR(20)
NOT NULL DEFAULT 'INV';

ALTER TABLE organisations
ADD CONSTRAINT chk_organisation_invoice_prefix
CHECK (invoice_prefix ~ '^[A-Z0-9]{1,20}$');