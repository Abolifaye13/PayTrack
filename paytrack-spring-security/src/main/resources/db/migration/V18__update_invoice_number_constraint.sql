ALTER TABLE invoices
DROP CONSTRAINT invoices_invoice_number_key;

ALTER TABLE invoices
ADD CONSTRAINT uq_organisation_invoice_number
UNIQUE (organisation_id, invoice_number);