# PayTrack - Individual Contribution Statement

## Contributor: Preeti Jaiswal

## 1. Customer Management

- Implemented customer CRUD operations.
- Implemented GSTIN validation.
- Managed billing and shipping address fields.
- Implemented role-based access tests.

## 2. Authentication and Tenant Isolation

- Worked on Spring Security authentication.
- Implemented organisation-based customer isolation.
- Verified cross-organisation access restrictions.
- Worked on database integration and configuration.

## 3. Financial-Year Invoice Numbering

- Designed and implemented the number series database migration.
- Implemented financial-year calculation.
- Implemented transactional invoice number allocation.
- Used PostgreSQL row locking to prevent concurrent allocation conflicts.
- Implemented configurable organisation invoice prefixes.
- Added authorization and validation for prefix configuration.
- Integrated numbering with normal and recurring invoice issuance.
- Verified 20 concurrent issuance API requests.
- Tested financial-year reset and rollback behavior.

## 4. Invoice Lifecycle and Credit Notes

- Integrated the existing invoice and credit note implementation.
- Strengthened issued invoice immutability.
- Added concurrency protection for credit note allocation.
- Implemented and executed credit note validation tests.
- Added API acceptance tests.

## 5. PDF Generation and Cloud Storage

- Extended the existing invoice PDF implementation.
- Implemented credit note PDF generation.
- Improved signed download validation and error handling.
- Implemented S3-compatible PDF storage.
- Verified local S3-compatible storage integration.
- Configured a private Supabase storage bucket.
- Verified live invoice and credit note uploads and downloads.
- Verified PDF persistence after Render redeployment.

## 6. Milestone Retention Testing

- Added automated tests for retention calculations and release.
- Verified repeated milestone completion does not release funds twice.
- Tested selected tenant isolation scenarios.

## 7. Deployment and Security

- Configured the Render backend deployment.
- Configured Render PostgreSQL.
- Implemented secure deployment password configuration.
- Enabled CSRF protection.
- Added CSRF and deployment security tests.
- Configured cloud storage environment variables.
- Verified live API functionality.

## 8. Documentation

- Updated project README files.
- Updated release notes.
- Prepared test report.
- Prepared deployment runbook.
- Prepared technical design and API reference.
- Documented known limitations and outstanding verification.

## 9. Pull Request References

- Invoice numbering and PDF integration:
  https://github.com/Abolifaye13/PayTrack/pull/13

- Deployment security:
  https://github.com/Abolifaye13/PayTrack/pull/14

## 10. Team Collaboration

The final backend combines contributions from both team members.

Existing invoice calculations, recurring invoice functionality, milestone processing and initial credit note and PDF functionality were integrated and extended collaboratively.

This statement distinguishes original implementation, integration, testing and deployment work rather than claiming sole authorship of the complete application.

The teammate's individual contribution statement should be confirmed separately.

## Contributor: Aboli Faye

### 1. Payment Processing and Customer Payment Hold
- Implemented payment processing and gateway idempotency.
- Implemented customer prepaid payment allocation.
- Implemented the client-specific 60-day overdue invoice payment hold.
- Added pay-now eligibility validation through `GET /api/payments/pay-now-eligibility`.
- Added reconciliation tests for payment hold scenarios.

### 2. Bank Statement Reconciliation
- Implemented bank statement matching service with unit tests.
- Added duplicate bank statement transaction detection.
- Added a 500-line bank reconciliation evaluation.
- Added a bank reconciliation performance benchmark.

### 3. Performance and Security Evidence
- Prepared k6 load-test evidence.
- Prepared OWASP ZAP scan evidence.
- Added reconciliation, performance and security reports to the repository.

### 4. Payment and Invoice Support
- Worked on invoice credit notes and PDF generation.
- Fixed invoice PDF configuration in CI.
- Added invoice-line validation before PDF generation.
- Added Gitleaks secret scanning to CI.
