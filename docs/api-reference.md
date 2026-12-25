# PayTrack - API Reference

## Base URL

https://paytrack-1zo6.onrender.com

## Authentication

Protected endpoints require authentication.

HTTP Basic authentication is supported.

State-changing requests require a valid CSRF token and its associated session.

## Authentication Endpoints

| Method | Endpoint | Purpose |
|---|---|---|
| GET | /api/auth/login | Verify authenticated login |
| GET | /api/csrf | Retrieve CSRF token |

## Invoice Endpoints

| Method | Endpoint | Purpose |
|---|---|---|
| POST | /api/invoices/draft | Create draft |
| GET | /api/invoices | List tenant invoices |
| GET | /api/invoices/{id} | Retrieve invoice |
| PUT | /api/invoices/{id} | Update draft |
| POST | /api/invoices/{id}/issue | Issue invoice |

An issued invoice cannot be updated through the standard update endpoint.

## Credit Note Endpoints

| Method | Endpoint | Purpose |
|---|---|---|
| POST | /api/invoices/{id}/credit-notes | Create linked credit note |
| GET | /api/invoices/{id}/credit-notes | List linked credit notes |

Example credit note request:

    {
      "amount": 200,
      "currency": "INR",
      "reason": "Demo correction of excess billing"
    }

Example response:

    {
      "id": 1,
      "creditNoteNumber": "CN-1-8A1A4ECC",
      "invoiceId": 1,
      "amount": 200,
      "currency": "INR",
      "status": "ISSUED"
    }

## PDF Endpoints

| Method | Endpoint | Purpose |
|---|---|---|
| POST | /api/invoices/{id}/generate-pdf | Generate invoice PDF |
| GET | /api/invoices/pdf-download?token=... | Download invoice PDF |
| POST | /api/invoices/credit-notes/{id}/generate-pdf | Generate credit note PDF |
| GET | /api/invoices/credit-notes/pdf-download?token=... | Download credit note PDF |

PDF generation returns a signed download URL.

The default validity is 900 seconds.

Signed download endpoints do not require a separate authenticated session when a valid token is provided.

## Organisation Configuration

| Method | Endpoint | Purpose |
|---|---|---|
| GET | /api/organisations/invoice-prefix | Retrieve prefix |
| PUT | /api/organisations/invoice-prefix | Update prefix |

Example request:

    {
      "prefix": "INV"
    }

Only authorized administrators can modify the prefix.

Changing the prefix after invoice numbers have been allocated in the current financial year is restricted.

## Milestone Endpoints

| Method | Endpoint | Purpose |
|---|---|---|
| POST | /api/milestones | Create milestone |
| PUT | /api/milestones/{id}/complete | Complete milestone |

## Common HTTP Status Codes

| Code | Meaning |
|---|---|
| 200 | Successful operation |
| 201 | Resource created |
| 400 | Invalid request |
| 401 | Authentication required |
| 403 | Access denied or invalid security token |
| 404 | Resource not found |
| 409 | Conflicting operation or invalid lifecycle state |
| 500 | Internal server error |

Actual error responses vary by endpoint.

## Documentation Scope

This document describes the main implemented and previously inspected API endpoints.

It is a manual API reference, not a generated OpenAPI specification.

Additional recurring invoice and customer endpoints should be documented after reviewing their controller definitions.
