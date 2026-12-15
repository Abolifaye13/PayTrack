# PayTrack Phase 2 - Technical Design

## 1. Overview

PayTrack Phase 2 introduces payment recording, invoice allocation, bank statement matching and reconciliation.

The client requirement for Zephyrine Solar Works LLP is that every invoice and payment must belong to a specific project site. A payment received for one site must never be allocated to an invoice belonging to another site.

This document describes the existing implementation and the proposed design required to satisfy the Phase 2 requirements.

## 2. Payment Model

### 2.1 Existing implementation

The current application contains the following entities:

- Organisation: stores organisation ID and name.
- Customer: belongs to an organisation.
- Invoice: belongs to an organisation and can reference a customer.
- Payment: references a customer and organisation and stores amount, currency, payment date and reference.
- PaymentAllocation: connects a payment to an invoice and stores the allocated amount and allocation timestamp.

The current V10 migration creates the customers, payments and payment_allocations tables.

### 2.2 Proposed payment model

Introduce a Site entity associated with an Organisation.

Each site should have:
- Site ID
- Site name
- Organisation ID
- Active/inactive status

Add a mandatory site reference to each invoice and payment.

Payment records should support:
- Payment method: BANK_TRANSFER, CHEQUE or ONLINE_GATEWAY
- Amount and currency
- Payment reference or transaction reference
- Payment value date
- Customer, organisation and site references
- Creation timestamp

PaymentAllocation should continue to connect payments and invoices, with an allocated amount and allocation timestamp.

A payment may be allocated across multiple invoices belonging to the same site. Partial allocations and unapplied on-account balances should be supported.

## 3. Allocation Rules

The following rules are proposed for payment allocation:

1. The payment and invoice must belong to the same organisation.
2. The payment and invoice must belong to the same customer.
3. The payment and invoice must belong to the same site.
4. The payment and invoice currencies must match.
5. The allocation amount must be greater than zero.
6. The allocation amount must not exceed the unapplied payment balance.
7. The allocation amount must not exceed the invoice's outstanding balance.
8. Partial payments and allocations across multiple invoices are supported.
9. The default allocation order is oldest outstanding invoice first.
10. Users may select another eligible invoice when manual allocation is permitted.
11. Any unapplied amount remains as an on-account balance for that customer and site.

All allocation validations must run on the server. The allocation operation should execute within a database transaction.

Concurrency controls, such as row locking or optimistic locking, should prevent simultaneous allocations from exceeding payment or invoice balances.

A cross-site allocation attempt must be rejected and must not create a PaymentAllocation record.

## 4. Matching Rules

Bank statement imports should be processed through a background job.

The matching process should use:
- Payment or invoice reference
- Transaction amount
- Customer identity
- Transaction date and value date
- Organisation and site compatibility

Matching flow:

1. User uploads a bank statement CSV.
2. The system validates the file and its required columns.
3. A background job parses the statement rows.
4. The system searches for possible payment or invoice matches.
5. Site and organisation compatibility are checked before suggesting a match.
6. High-confidence matches may be presented for confirmation or processed according to the approved matching policy.
7. Uncertain or duplicate matches are placed in a review queue.
8. An authorised user reviews and confirms the match.
9. The confirmed payment is allocated using the same-site allocation rules.

Duplicate statement rows and repeated processing must be handled safely using appropriate idempotency or duplicate-detection controls.

A matching suggestion must never bypass the site validation rules.

## 5. Message Flows

### 5.1 Manual payment and allocation flow

1. An authenticated user records a payment.
2. The API validates the customer, organisation, site, amount and payment details.
3. The system saves the payment.
4. The user selects one or more eligible invoices.
5. The allocation service checks organisation, customer, site, currency and outstanding balances.
6. If validation succeeds, the allocation is saved within a database transaction.
7. Invoice outstanding balances and the unapplied payment balance are recalculated.
8. The system returns the allocation result.

If validation fails, the allocation is rejected and no allocation record is created.

### 5.2 Bank statement matching flow

1. The user uploads a CSV statement.
2. The API validates the upload and creates an import job.
3. The job is sent to the background processing queue.
4. A worker parses statement entries and searches for candidate matches.
5. The system checks reference, amount, customer, organisation and site.
6. Uncertain matches are sent to a review queue.
7. An authorised user confirms a match.
8. The allocation service performs the normal allocation validations before saving.

### 5.3 Online gateway flow

1. The customer initiates payment through a pay-now link.
2. The gateway processes the transaction in test or production mode.
3. The gateway sends a webhook to the application.
4. The application verifies the webhook signature.
5. An idempotency check prevents duplicate event processing.
6. A valid payment is recorded against the correct invoice, customer, organisation and site.
7. The allocation service validates the site before allocating the payment.
8. The payment and invoice status are updated.

## 6. NFR-02 – Permission Matrix

The existing application uses Spring Security with HTTP Basic authentication and method-level security through @EnableMethodSecurity.

The SecurityConfig currently permits:
- POST /api/auth/register
- /api/invoices/pdf-download

Other requests require authentication by default.

The source code contains ADMIN method-level restrictions on selected invoice and recurring invoice operations.

### 6.1 Permission matrix based on inspected code

| Action | Unauthenticated | Authenticated non-ADMIN | ADMIN |
|---|---|---|---|
| User registration | Permitted | Permitted by endpoint rule | Permitted by endpoint rule |
| PDF download endpoint | Permitted by endpoint rule | Permitted by endpoint rule | Permitted by endpoint rule |
| Other API requests | Denied by default | Requires authentication; method restrictions apply | Requires authentication; method restrictions apply |
| ADMIN-restricted invoice operations | Denied | Denied | Permitted |
| ADMIN-restricted recurring invoice operations | Denied | Denied | Permitted |

Note: The role field in AppUser is stored as a String. ADMIN is confirmed in the inspected method-level annotations. Other role names and their intended permissions require confirmation from the team.

### 6.2 Proposed payment permissions

The following payment permissions should be agreed and implemented:

- Payment creation: authenticated users with the approved payment-entry permission.
- Payment viewing: users authorised for the relevant organisation and site.
- Payment allocation: users authorised to allocate payments for the relevant site.
- Allocation reversal: users with an explicitly approved reversal permission.
- Bank statement upload: users with the approved reconciliation permission.
- Match review and confirmation: users with the approved reconciliation permission.

All payment and invoice operations must enforce organisation and site scope on the server. Hiding UI actions alone is not sufficient.

The public PDF download endpoint should be reviewed to ensure invoice data is not exposed without appropriate access checks.

## 7. Existing Implementation Gaps

The inspected source code confirms the following gaps against the client requirement:

1. No Site entity was found in the inspected entity package.
2. The current Invoice entity has no site reference.
3. The current Payment entity has no site reference.
4. The V10 migration does not add site_id to invoices or payments.
5. PaymentAllocation has no explicit site validation.
6. Existing allocation queries are organisation-scoped, not site-scoped.
7. The inspected InvoiceRepository outstanding and overdue query does not filter by site.
8. A dedicated payment allocation service and bank statement matching implementation were not identified in the inspected source search.

These are design and implementation items to address in Phase 2; they are not claimed as completed functionality.

## 8. Validation and Testing Strategy

The following automated tests should be added:

- Payment and invoice belonging to the same site can be allocated.
- Payment from Site A cannot be allocated to an invoice from Site B.
- Payment and invoice belonging to different organisations cannot be allocated.
- Payment and invoice belonging to different customers cannot be allocated.
- Allocation cannot exceed the payment's unapplied balance.
- Allocation cannot exceed the invoice's outstanding balance.
- Partial payment and multiple-invoice allocation work correctly.
- Oldest-first allocation selects the oldest eligible invoice.
- Duplicate gateway webhook events are processed only once.
- Duplicate bank statement rows are not processed twice.
- Unauthorised users cannot perform protected payment and reconciliation actions.
- Organisation and site data remain isolated between authorised scopes.

## 9. Open Decisions

The following points require confirmation from the mentor or project team:

- Final site entity fields and site lifecycle.
- Exact application role names and permission assignments.
- Whether high-confidence bank matches are automatically allocated or always require confirmation.
- Payment reversal and allocation reversal permissions.
- Approved queue technology and event naming.
- Handling of historical invoices and payments when site references are introduced.
