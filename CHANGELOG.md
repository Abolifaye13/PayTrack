# Changelog

## [Unreleased] - 2027-01-01

### Added
- Implemented the 60-day customer payment hold rule.
- Added pay-now eligibility validation through `GET /api/payments/pay-now-eligibility`.
- Added bank statement matching and duplicate transaction detection.
- Added 500-line reconciliation evaluation and performance benchmark.
- Added k6 load-test and OWASP ZAP scan evidence.

### Testing
- Added payment hold and reconciliation tests.
- Verified 500-line bank statement evaluation.
- Added performance and security test reports.
