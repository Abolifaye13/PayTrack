# PayTrack - Test Report

## 1. Testing Overview

Testing was performed using JUnit, Mockito, MockMvc, PostgreSQL and GitHub Actions. Live deployment verification was performed using PowerShell HTTP requests, Render and Supabase Storage.

## 2. Original Phase 1 Automated Test Results

| Metric | Result |
|---|---|
| Total backend tests | 69 |
| Passed | 69 |
| Failures | 0 |
| Errors | 0 |
| Skipped | 0 |
| Build result | SUCCESS |

## 3. Functional and Integration Testing

| Test Scenario | Expected Result | Result |
|---|---|---|
| Invoice draft creation | Draft created successfully | PASS |
| Invoice issuance | Status changes to ISSUED | PASS |
| Concurrent invoice issuance | 20 successful requests | PASS |
| Invoice number uniqueness | No duplicate numbers | PASS |
| Consecutive invoice numbering | No gaps | PASS |
| Financial-year transition | Counter restarts | PASS |
| Transaction rollback | Failed issuance does not consume number | PASS |
| Organisation isolation | Independent numbering series | PASS |
| Custom invoice prefix | Configured prefix is used | PASS |
| Unauthorized prefix modification | Request rejected | PASS |
| Prefix modification after issuance | Request rejected | PASS |
| Issued invoice modification | HTTP 409 | PASS |
| Credit note creation | Linked to original invoice | PASS |
| Excess credit amount | Request rejected | PASS |
| Currency mismatch | Request rejected | PASS |
| Concurrent credit note creation | Excess credit prevented | PASS |
| Cross-tenant invoice access | Access rejected | PASS |
| Invoice PDF generation | Valid PDF generated | PASS |
| Credit note PDF generation | Valid PDF generated | PASS |
| Valid signed download link | PDF downloaded | PASS |
| Tampered download token | Access rejected | PASS |
| Expired download token | Access rejected | PASS |
| Milestone retention release | Held amount released | PASS |
| Repeated milestone completion | No duplicate release | PASS |
| Missing or invalid CSRF token | HTTP 403 | PASS |
| Deployment password configuration | Passwords securely hashed | PASS |

## 4. Concurrent Invoice Issuance

Twenty parallel API requests were executed using ExecutorService.

Results:

- Successful issuance requests: 20
- Unique invoice numbers: 20
- Duplicate numbers: 0
- Missing numbers: 0
- Final series counter: 20

The test verified transactional row locking and consecutive number allocation.

## 5. Live Deployment Testing

Live application:

https://paytrack-1zo6.onrender.com

### Invoice Test Data

| Parameter | Value |
|---|---|
| Invoice ID | 1 |
| Invoice number | INV-2026-27-0001 |
| Subtotal | INR 1000 |
| CGST | INR 90 |
| SGST | INR 90 |
| IGST | INR 0 |
| Total tax | INR 180 |
| Total amount | INR 1180 |
| Final status | ISSUED |

### Credit Note Test Data

| Parameter | Value |
|---|---|
| Credit note ID | 1 |
| Linked invoice ID | 1 |
| Credit amount | INR 200 |
| Currency | INR |
| Status | ISSUED |

### Live Verification Results

| Scenario | Result |
|---|---|
| Administrator authentication | PASS |
| CSRF token retrieval | PASS |
| Invoice draft creation | PASS |
| Invoice issuance | PASS |
| Issued invoice modification rejected with HTTP 409 | PASS |
| Linked credit note creation | PASS |
| Invoice PDF download | PASS |
| Credit note PDF download | PASS |
| Invoice upload to Supabase | PASS |
| Credit note upload to Supabase | PASS |
| PDF signature validation | PASS |
| PDF downloads after Render redeployment | PASS |

## 6. Cloud Storage Evidence

Private bucket: paytrack-pdfs

| Stored Object | File Size |
|---|---|
| 1-1.pdf | 948 bytes |
| CN-1-1.pdf | 1015 bytes |

Both downloaded files contained the expected PDF file signature.

A manual Render redeployment was performed. Previously generated signed links successfully downloaded both PDFs without regenerating the documents.

## 7. Continuous Integration

GitHub Actions verified the integrated backend changes before deployment.

Relevant pull requests:

- PR #13: Invoice numbering, credit notes and PDF storage.
- PR #14: Deployment security and CSRF protection.
- PR #27: Post-Phase 1 JaCoCo reporting and service coverage improvements.

## 8. Outstanding Verification

- Formal code coverage reporting completed; see Section 10.
- Complete original role-permission matrix.
- Exact assigned client-specific rule.
- Long-running production scheduler execution.
- Live signed-link expiry.
- Complete reconciliation and original acceptance-criteria review.

## 9. Original Phase 1 Conclusion

All 69 tests in the original Phase 1 backend test run passed. Subsequent testing increased the test suite to 95 passing tests, as documented in Section 10. Live testing also verified invoice issuance, immutability, linked credit notes and persistent cloud PDF storage.

These results establish the tested functionality but do not constitute verification of every original project requirement.


## 10. Phase 2 - Code Coverage Improvement

**Related issue:** #24 - Add JaCoCo code coverage reporting

**Date:** 11 December 2026

### Changes Implemented

- Integrated JaCoCo Maven Plugin version 0.8.13.
- Configured automatic coverage report generation during Maven verify.
- Added InvoicePdfServiceTest.
- Added RecurringInvoiceServiceTest.
- Improved automated testing of PDF services and recurring invoice processing.

### Coverage Results

| Metric | Before | After |
|---|---:|---:|
| Overall instruction coverage | 55.25% | 71.51% |
| Overall line coverage | 57.96% | 70.45% |
| Overall branch coverage | 44.69% | 60.63% |
| Service instruction coverage | 50.55% | 87.15% |
| Service line coverage | 54.71% | 86.86% |
| Service branch coverage | 44.17% | 68.93% |

### Service-Level Improvements

| Service | Before instruction coverage | After instruction coverage |
|---|---:|---:|
| InvoicePdfService | 4.56% | 94% |
| RecurringInvoiceService | 7.32% | 100% |

### Automated Test Results

- Total tests: 95
- Failures: 0
- Errors: 0
- Build result: SUCCESS

### Generate Coverage Report

From the paytrack-spring-security directory, with the local test environment configured:

    .\mvnw.cmd clean verify

Generated reports:

- HTML: target/site/jacoco/index.html
- CSV: target/site/jacoco/jacoco.csv
- XML: target/site/jacoco/jacoco.xml

### Conclusion

The 70% service instruction and line coverage target has been exceeded.

Branch coverage and controller coverage remain areas for future improvement.

This change introduces automated coverage reporting but does not enforce a minimum coverage threshold during the Maven build.


## 11. Live Signed PDF Link Verification

**Related issue:** #25

**Date:** 11 December 2026

**Environment:** Render deployment with Supabase S3-compatible storage.

**Configured link expiry:** 900 seconds (15 minutes).

### Verification Results

| Test | Expected | Actual | Result |
|---|---|---|---|
| Valid invoice PDF link | 200 | 200 | PASS |
| Valid credit note PDF link | 200 | 200 | PASS |
| Tampered invoice PDF link | 403 | 403 | PASS |
| Tampered credit note PDF link | 403 | 403 | PASS |
| Expired invoice PDF link | 403 | 403 | PASS |
| Expired credit note PDF link | 403 | 403 | PASS |

### Verification Notes

- Signed links were generated at approximately 10:49 PM IST.
- Both valid downloads returned application/pdf.
- Both modified links were rejected.
- Both original links were rejected after expiry.
- The invoice expiry request initially timed out but passed on retry at 11:22:11 PM IST.
- An earlier S3 HTTP 500 error was resolved on retry without application code changes.
- No production configuration or expiry duration was changed for this test.

### Conclusion

All six live signed PDF verification checks passed.
Valid links permit PDF downloads, while tampered and expired links are rejected with HTTP 403.

## Phase 2 - Reconciliation, Load and Security Evidence

### Bank Statement Matching Evaluation
- Seeded statement lines: 500
- Payment candidates: 450
- Automatic matches: 400
- Automatic match rate: 80.0%
- False matches: 0
- Evaluation result: BUILD SUCCESS

### k6 Payment Eligibility Load Test
- Endpoint: GET /api/payments/pay-now-eligibility?customerId=620
- Duration: 2 minutes
- Maximum virtual users: 10
- Total requests: 608
- Successful checks: 608/608
- Failed HTTP requests: 0 (0.00%)
- Average response time: 95.13 ms
- p95 response time: 106.3 ms
- Maximum response time: 570.79 ms
- Request rate: approximately 5.03 requests/second
- Console-reported thresholds: passed (p95 below 1000 ms; failed request rate below 1%)

Evidence:
- reports/k6-run-report.txt
- reports/k6-summary.json
- reports/payment-eligibility-load-test.js

### OWASP ZAP Quick Scan
- Target: http://localhost:8080/login
- Scan type: Quick Scan with traditional spider and active scanning
- High: 0 alert types
- Medium: 2 alert types
- Low: 1 alert type
- Informational: 3 alert types

Findings included:
- Medium: Content Security Policy (CSP) Header Not Set
- Medium: Weak Authentication Method
- Low: Cookie without SameSite Attribute

Scope note: This scan targeted the login endpoint. It does not represent a complete authenticated scan of all application routes.

Evidence: reports/paytrack-zap-report.html
