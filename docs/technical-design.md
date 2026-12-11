# PayTrack - Technical Design

## 1. Objective

PayTrack provides a multi-tenant backend for invoice processing, GST calculations, credit notes, recurring billing and secure financial document storage.

## 2. System Architecture

    API Client
        |
        v
    Spring Security
        |
        v
    REST Controllers
        |
        v
    Business Services
        |
        |-- JPA Repositories and JDBC
        |           |
        |           v
        |       PostgreSQL
        |
        |-- PDFBox
                    |
                    v
              PDF Storage Service
                    |
                    v
              Supabase S3 Storage

## 3. Main Components

| Component | Responsibility |
|---|---|
| Security configuration | Authentication, authorization and CSRF |
| Invoice controller | Invoice lifecycle API |
| Invoice service | Calculations, validation and issuance |
| Invoice number series service | Financial-year numbering |
| Invoice prefix service | Organisation-specific prefix configuration |
| Credit note service | Linked financial corrections |
| Recurring invoice service | Scheduled monthly invoice processing |
| Milestone service | Retention release |
| PDF generation service | Invoice and credit note documents |
| PDF storage service | Local or S3-compatible storage |
| Repositories | Database access |

## 4. Data Model

Main logical entities:

- Organisation
- Application user
- Invoice
- Invoice line
- Number series
- Credit note
- Recurring invoice template
- Milestone

Logical relationships:

    Organisation 1 ---- Many Application Users
    Organisation 1 ---- Many Invoices
    Organisation 1 ---- Many Number Series
    Invoice      1 ---- Many Invoice Lines
    Invoice      1 ---- Many Credit Notes
    Milestone    1 ---- Many Associated Invoices

The customer CRUD module maintains customer details separately.

## 5. Multi-Tenant Isolation

Authenticated users are associated with an organisation.

Invoice and credit note access is scoped to the authenticated user's organisation.

Invoice number series are maintained independently for each organisation.

Tenant isolation tests verify selected cross-organisation access scenarios.

## 6. Monetary Calculations

Invoice calculations are performed on the server using BigDecimal.

General calculation:

    Gross amount = Quantity x Unit price
    Taxable amount = Gross amount - Discount
    Tax = Applicable GST amount
    Payable amount = Subtotal + Tax - Retention

Monetary rounding uses HALF_UP where implemented.

For intra-state transactions, GST is divided into CGST and SGST.

For inter-state transactions, IGST is applied.

## 7. Financial-Year Invoice Numbering

Example:

    INV-2026-27-0001

The number consists of:

- Configurable organisation prefix.
- Financial year.
- Sequential counter.

The Indian financial year begins on April 1.

### Number Series Table

Important fields:

- id
- organisation_id
- financial_year
- prefix
- current_value

The organisation, financial year and prefix combination is unique.

### Issuance Workflow

1. Begin database transaction.
2. Lock the invoice record.
3. Verify the invoice is in DRAFT status.
4. Determine the applicable financial year.
5. Retrieve the organisation invoice prefix.
6. Initialize the number series if necessary.
7. Lock the number series row.
8. Increment the counter.
9. Assign the final invoice number.
10. Change invoice status to ISSUED.
11. Commit the transaction.

If issuance fails, the transaction rolls back the counter update and invoice changes.

A database uniqueness constraint provides additional protection against duplicate invoice numbers within an organisation.

## 8. Invoice Immutability

    DRAFT --> ISSUED
                 |
                 v
          Linked Credit Note

Draft invoices can be modified.

Issued invoices cannot be edited through the standard invoice update API.

Financial corrections are represented using linked credit notes.

Retention release is handled as a separate controlled business operation.

## 9. Credit Note Validation

The credit note service verifies:

- Original invoice existence.
- Organisation ownership.
- Issued invoice status.
- Positive credit amount.
- Matching currency.
- Total credits do not exceed the invoice amount.

Invoice row locking protects against concurrent excessive credit allocation.

## 10. Recurring Invoices

A recurring template defines monthly invoice generation.

The scheduler creates invoices for eligible billing periods.

The generated invoice passes through the normal draft and issuance workflow.

Template-and-period uniqueness helps prevent duplicate generation.

## 11. Milestone-Based Retention

An invoice can retain a percentage of its amount until an associated milestone is completed.

Completing the milestone releases the held amount.

Repeated milestone completion must not release the same amount again.

This functionality is implemented and tested, but confirmation that it represents the exact assigned client-specific rule is pending.

## 12. PDF Generation and Storage

    Authenticated Request
             |
             v
    Tenant and Status Validation
             |
             v
    PDFBox Document Generation
             |
             v
    Private Object Storage
             |
             v
    Expiring Signed Download URL

The storage service supports local filesystem and S3-compatible storage.

The deployed application uses Supabase Storage.

The application signs download tokens using HMAC-SHA256.

Token validation checks signature, document type and expiry before returning the stored PDF.

## 13. Security Design

- BCrypt password hashing.
- Authenticated protected API endpoints.
- Organisation-scoped resource access.
- CSRF protection for state-changing requests.
- Environment-based secret configuration.
- Private PDF storage.
- Expiring signed document access.

## 14. Architecture Decisions

### ADR-01: PostgreSQL Transactional Numbering

Decision: Use database row locking and transactional counter updates.

Reason: Preserve sequential invoice numbering during concurrent issuance.

### ADR-02: Immutable Issued Invoices

Decision: Reject normal updates after issuance and use linked credit notes.

Reason: Preserve financial record consistency.

### ADR-03: Persistent Object Storage

Decision: Use S3-compatible storage instead of relying on Render's temporary filesystem.

Reason: Preserve generated documents across application redeployments.

### ADR-04: Supabase Storage

Decision: Use Supabase as the deployed S3-compatible storage provider.

Reason: Support the existing AWS SDK implementation using a private bucket without a paid subscription.

### ADR-05: Environment-Based Secrets

Decision: Store deployment credentials outside source control.

Reason: Prevent accidental exposure through the repository.

## 15. Design Limitations

The current repository contains two backend modules. Full frontend integration, complete role coverage, production scheduling reliability and complete original specification compliance remain outstanding or unverified.

## 16. Client-Specific Rule – FR-2.08

### Client Details

- **Client:** Kestrelmoor Medical Supply Pvt Ltd
- **Client Contact:** Asha Varghese, Head of Finance Operations
- **Phase:** PayTrack Phase 2 – Payments and Reconciliation
- **Requirement:** FR-2.08

### Client's Extra Rule (Verbatim)

"Please make a 60-day hold: if any invoice is more than 60 days past due, the customer cannot start a new pay-now link until a payment is allocated."

### Business Rule

Each invoice carries a batch-linked credit hold. A customer with any invoice past 60 days is blocked from new pay-now links until a payment is allocated. Allocation must respect the hold status shown on the invoice.

### Expected Behaviour

1. The system identifies invoices that are more than 60 days past due.
2. The customer is marked as held when any invoice crosses the 60-day overdue threshold.
3. The system refuses to create a new pay-now link for a held customer.
4. Payment allocation must respect the hold status shown on the invoice.
5. The hold is cleared when the applicable payment allocation resolves the overdue condition.

### Requirement Mapping and Testing

This client-specific rule is mapped to **FR-2.08**.

At least one automated test or reproducible analysis must verify that a customer with an invoice more than 60 days past due cannot create a new pay-now link until a payment is allocated.


## 17. Phase 2 Functional Requirements

**Phase:** Payments and Reconciliation  
**Target Release:** v2.0.0  
**Reference:** PayTrack Phase 2 Requirements Document, Section 4.1, Page 3.

All eight functional requirements are mandatory for Phase 2 acceptance.

| ID | Requirement | Description |
|---|---|---|
| FR-2.01 | Payments | Record payments through bank transfers, cheques and online gateways, including reference numbers and value dates. |
| FR-2.02 | Allocation | Allocate payments to one or multiple invoices using oldest-first or user-selected allocation. Support partial payments and on-account balances. |
| FR-2.03 | Online payments | Generate invoice-specific pay-now links using a payment gateway in test mode. Verify webhook signatures and ensure idempotent processing. |
| FR-2.04 | Bank statement import | Import CSV bank statements through background jobs. Match transactions using reference, amount and customer details, with a review queue for uncertain matches. |
| FR-2.05 | Reminders | Schedule customer email reminders before, on and after the due date using a message queue. Pause reminders for disputed invoices. |
| FR-2.06 | Customer portal | Provide customer login, invoice viewing, PDF downloads, online payments and dispute submission. |
| FR-2.07 | Statements | Generate PDF statements of account for individual customers over selected periods. |
| FR-2.08 | Client-specific requirement | Implement the assigned client's additional business rule and verify it through automated testing or reproducible analysis. Refer to Section 16 for the Kestrelmoor 60-day credit hold rule. |