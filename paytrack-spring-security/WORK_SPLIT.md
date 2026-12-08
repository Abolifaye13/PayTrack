

\# PayTrack Phase 2 – Engineer Work Split



\## Project Overview

This document defines the work distribution across Engineer A, Engineer B, Engineer C and Engineer D for PayTrack Phase 2.



\*\*GitHub Repository:\*\* https://github.com/Abolifaye13/PayTrack  

\*\*GitHub Project Board:\*\* https://github.com/users/Abolifaye13/projects/2



\*\*Ownership:\*\* All four role issues are currently assigned to Abolifaye13.



\---



\## Engineer A – Identity, Authentication and Security



\*\*Product Module:\*\* Identity – authentication, organisations (tenants), users, roles and permissions.



\*\*Platform Responsibility:\*\* Security – OWASP checklist, rate limits, secret scanning and ZAP scan report.



\### Acceptance Criteria

1\. Secure user authentication is implemented.

2\. Users are associated with the correct organisation.

3\. Role-based access control is enforced.

4\. Tenant isolation is maintained.

5\. Protected endpoints have appropriate rate limits.



\### Tests

1\. Successful and unsuccessful authentication tests.

2\. Tenant isolation tests.

3\. Role and permission tests.

4\. Rate limit tests.

5\. Secret scanning and OWASP ZAP baseline checks.



\*\*GitHub Issue:\*\* #17



\---



\## Engineer B – Customers, Invoices and Credit Notes



\*\*Product Module:\*\* Customers, invoices and credit notes.



\*\*Platform Responsibility:\*\* Data – schema, Flyway migrations, indexes, seed data and query performance.



\### Acceptance Criteria

1\. Customer records can be created and managed.

2\. Invoices are linked to the correct customers.

3\. Credit notes are supported and linked to relevant invoices.

4\. Database schema changes are managed through Flyway migrations.

5\. Appropriate indexes and seed data are maintained.

6\. Organisation-level tenant isolation is enforced.



\### Tests

1\. Customer creation and retrieval tests.

2\. Invoice-customer relationship tests.

3\. Credit note creation and association tests.

4\. Flyway migration tests.

5\. Tenant isolation tests.

6\. Database query performance tests.



\*\*GitHub Issue:\*\* #18



\---



\## Engineer C – Tax, Numbering, Invoice PDF, Payments and Reconciliation



\*\*Product Module:\*\*

\- Phase 1: Tax and numbering engine, invoice PDF.

\- Phase 2 onward: Payments, allocation and reconciliation.



\*\*Platform Responsibility:\*\* Asynchronous Work – queues, retries, dead-letter handling and webhooks.



\### Acceptance Criteria

1\. Tax calculations and invoice numbering work correctly.

2\. Invoice PDFs are generated successfully.

3\. Payments can be recorded and allocated to invoices.

4\. Customer balances are reconciled correctly.

5\. Asynchronous jobs use queues and retry handling.

6\. Failed messages are handled through dead-letter handling.

7\. Duplicate webhook events do not create duplicate payments.



\### Tests

1\. Tax calculation and invoice numbering tests.

2\. Invoice PDF generation test.

3\. Full and partial payment allocation tests.

4\. Customer balance reconciliation test.

5\. Queue retry and dead-letter handling tests.

6\. Webhook duplicate delivery test.



\*\*GitHub Issue:\*\* #19



\---



\## Engineer D – Reports, Notifications, Settings and Delivery



\*\*Product Module:\*\* Reports, notifications and settings.



\*\*Platform Responsibility:\*\* Delivery – Docker, CI/CD, staging and production, monitoring and load testing.



\### Acceptance Criteria

1\. Reports provide required business information.

2\. Notifications are generated for relevant events.

3\. Application settings can be managed.

4\. The application can be built and run using Docker.

5\. CI/CD pipeline successfully builds and tests the application.

6\. Staging and production deployment environments are configured.

7\. Monitoring and load-testing evidence is available.



\### Tests

1\. Reports functionality tests.

2\. Notification trigger and delivery tests.

3\. Settings API/UI tests.

4\. Docker Compose startup test.

5\. CI workflow build and test verification.

6\. Staging and production health checks.

7\. Load-testing report.



\*\*GitHub Issue:\*\* #20



\---



\## Work Tracking



All four engineer issues are added to the PayTrack GitHub Project Board.



\- Engineer A – #17

\- Engineer B – #18

\- Engineer C – #19

\- Engineer D – #20



Each issue includes an assigned owner, product module, platform responsibility, acceptance criteria and tests.



\## Reference

PayTrack Phase 2 Requirements Document – Section 8: Engineer Roles and Responsibilities.



