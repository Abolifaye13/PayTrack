# PayTrack Release Notes

## Phase 1 - Invoicing Core

Release candidate for final Phase 1 submission.

## Implemented Features

### Customer and Security

- Customer CRUD and GSTIN validation in the customer management module.
- Organisation-based tenant isolation.
- Authentication and BCrypt password hashing.
- CSRF protection for state-changing API requests.
- Environment-based deployment administrator passwords.

### Invoice Processing

- Invoice draft creation and line-item calculations.
- Server-side monetary calculations using BigDecimal.
- CGST, SGST and IGST calculation.
- Configurable organisation invoice prefixes.
- Financial-year invoice numbering.
- Transactional row locking for concurrent issuance.
- Issued invoice immutability.
- Linked credit notes with credit amount validation.

### PDF Generation and Storage

- Server-generated invoice and credit note PDFs.
- Private local storage for development.
- S3-compatible storage for deployment.
- HMAC-SHA256 signed download links.
- Default signed-link expiry of 15 minutes.
- Supabase cloud storage integration.
- PDF persistence verified after Render redeployment.

### Retention Management

- Milestone-based retention calculations.
- Release of held amounts after milestone completion.
- Automated tests for retention release, repeated completion and tenant isolation.

## CR-1: Recurring Monthly Invoices

### What changes

Customers can use a monthly recurring invoice template. The system generates an invoice on the configured issue day, applying existing invoice calculations, GST and retention rules.

The updated implementation creates a draft and issues it through the standard invoice issuance workflow, using the financial-year numbering service.

### Effort

Original estimated effort: Medium, approximately 3-5 developer days for implementation, integration, testing and documentation.

### Risk

Estimated risk: Medium.

Potential risks include:

- Duplicate recurring invoice generation.
- Month-end dates such as the 29th to 31st.
- Scheduler timing.
- Failures during invoice creation.

Mitigations include unique template-and-billing-period constraints, transactional issuance, automated tests and scheduled-run monitoring.

Long-running scheduled execution in the deployed environment remains to be verified.

## Testing Summary

- Main backend: 69 automated tests passed.
- Concurrent issuance: 20 successful API requests with consecutive numbers.
- Financial-year reset and transaction rollback verified.
- Invoice immutability and credit note validation verified.
- Signed PDF download validation verified.
- Deployment password configuration and CSRF tests passed.
- Live invoice and credit note lifecycle verified.
- Supabase PDF uploads and downloads verified.
- PDF persistence after redeployment verified.

## Deployment

- Backend: Render
- Database: Render PostgreSQL
- PDF storage: Supabase S3-compatible private bucket
- Live URL: https://paytrack-1zo6.onrender.com

## Known Limitations and Outstanding Verification

- Free hosting can introduce cold-start delays.
- Free database and storage services have availability and retention limits.
- Java 17 and the current Spring Boot version differ from the original target stack.
- The customer CRUD module is maintained separately from the deployed backend.
- Complete frontend integration and the full specified role matrix are not verified.
- Coverage percentage and complete original acceptance-criteria compliance are not established.
- Exact assigned client-specific rule requires team confirmation.
- Live signed-link expiry and long-running scheduler execution require further verification.

## Release Tag

The existing v1.0.0 tag predates the latest implementation.

Final release tagging must be coordinated with the team after documentation and final review.
