# PayTrack Release Notes

## CR-1: Recurring Monthly Invoices

### What changes
Customers can use a monthly recurring invoice template. The system generates an invoice automatically on the configured issue day, applying the existing invoice calculations, GST, and retention rules. Generated invoices are created in DRAFT status for review.

### Effort
Estimated effort: Medium, approximately 3–5 developer days for implementation, integration, testing, and documentation. The recurring template, invoice generation, and scheduler are implemented; remaining effort includes verifying scheduled execution and production deployment.

### Risk
Estimated risk: Medium. Potential risks include duplicate invoice generation, month-end dates (such as the 29th–31st), scheduler timing, and failures during invoice creation. Mitigations include unique template-and-billing-period constraints, testing month-end behavior, and monitoring scheduled runs.
