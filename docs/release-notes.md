# PayTrack Release Notes

## Phase 1 - Invoicing Core

Phase 1 release v1.0.0, submitted on 7 December 2026.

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

- Original Phase 1 release: 69 automated backend tests passed.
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
- Code coverage reporting was added after the Phase 1 release. Complete original acceptance-criteria compliance remains unverified.
- Exact assigned client-specific rule requires team confirmation.
- Live signed-link expiry and long-running scheduler execution require further verification.

## Release Tag

The v1.0.0 tag points to commit edb9571, containing the final Phase 1 release documentation.

The original Phase 1 release tag is preserved. Subsequent improvements are tracked separately on the main branch.


## Post-Phase 1 Improvements

### 11 December 2026 - Code Coverage

Related issue: #24
Pull request: #27

- Integrated JaCoCo 0.8.13.
- Added InvoicePdfServiceTest and RecurringInvoiceServiceTest.
- Increased the automated test suite from 69 to 95 tests.
- All 95 tests passed without failures or errors.
- Overall instruction coverage increased from 55.25% to 71.51%.
- Overall line coverage increased from 57.96% to 70.45%.
- Service instruction coverage increased from 50.55% to 87.15%.
- Service line coverage increased from 54.71% to 86.86%.
- The 70% service instruction and line coverage target was exceeded.

Coverage reporting is automated, but a minimum coverage threshold is not enforced during the Maven build.

Controller coverage and branch coverage remain areas for further improvement.

These improvements are not part of the original v1.0.0 release snapshot.

## 29 December 2026 - Phase 2 Reconciliation and Security Evidence

### Bank Statement Matching
- Evaluated the seeded 500-line bank statement.
- Automatic matches: 400 out of 500.
- Automatic match rate: 80.0%.
- False matches: 0.

### Payment Eligibility Performance
- k6 load test duration: 2 minutes.
- Total requests: 608; failed HTTP requests: 0.
- Average response time: 95.13 ms.
- p95 response time: 106.3 ms.
- Maximum virtual users: 10.
- Console-reported performance thresholds passed.

### Security Scan
OWASP ZAP Quick Scan was run against the login endpoint (`/login`).
- High: 0
- Medium: 2 alert types
- Low: 1 alert type
- Informational: 3 alert types

The scan identified CSP Header Not Set and Weak Authentication Method as medium-risk findings, and Cookie without SameSite Attribute as a low-risk finding. The scan scope was the login endpoint and does not imply full authenticated application coverage.

### Evidence Reports
- [500-line evaluation report](reports/500-line-evaluation-report.txt)
- [ZAP HTML report](reports/paytrack-zap-report.html)
- [k6 run report](reports/k6-run-report.txt)
- [k6 JSON summary](reports/k6-summary.json)
- [k6 test script](reports/payment-eligibility-load-test.js)

These Phase 2 results are additional evidence and do not modify the original v1.0.0 release snapshot.

