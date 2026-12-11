# PayTrack - Phase 1: Invoicing Core

PayTrack is a multi-tenant invoicing and financial management backend designed to help businesses manage customers, invoices, GST calculations, credit notes and recurring billing.

## Live Deployment

- Application: https://paytrack-1zo6.onrender.com
- Backend hosting: Render
- Database: Render PostgreSQL
- PDF storage: Supabase S3-compatible private storage
- Repository: https://github.com/Abolifaye13/PayTrack

## Implemented Features

- Customer CRUD operations and GSTIN validation
- Authentication and BCrypt password hashing
- Organisation-based tenant isolation
- Invoice drafts and line-item calculations
- Server-side BigDecimal calculations
- CGST, SGST and IGST calculations
- Configurable financial-year invoice numbering
- Transactional locking for concurrent invoice issuance
- Issued invoice immutability
- Linked credit note creation
- Recurring monthly invoice generation and issuance
- Milestone-based retention and release
- Invoice and credit note PDF generation
- Private S3-compatible PDF storage
- Expiring signed PDF download links
- CSRF protection
- Secure deployment credential configuration
- Automated testing and GitHub Actions CI

## Technology Stack

| Component | Technology |
|---|---|
| Language | Java 17 |
| Backend | Spring Boot |
| Security | Spring Security, BCrypt, CSRF |
| Persistence | Spring Data JPA, JDBC |
| Database | PostgreSQL, H2 |
| Database migrations | Flyway |
| PDF generation | Apache PDFBox |
| Object storage | Supabase Storage, AWS S3 SDK |
| Testing | JUnit, Mockito, MockMvc, JaCoCo |
| Build tool | Maven |
| Containerization | Docker |
| CI | GitHub Actions |
| Deployment | Render |

## Repository Structure

    PayTrack/
    |-- paytrack-spring-security/
    |-- customer-crud-gstin/
    |-- docs/
    |-- .github/workflows/
    |-- docker-compose.yml
    |-- .gitignore
    |-- README.md

### paytrack-spring-security

Main deployed backend containing authentication, tenant isolation, invoice processing, recurring invoices, credit notes, retention management and PDF storage.

### customer-crud-gstin

Customer management assessment module containing CRUD operations, GSTIN validation, billing and shipping addresses, and authorization tests.

## Architecture

    API Client
        |
        v
    Render Spring Boot Application
        |
        |-- Spring Security
        |-- REST Controllers
        |-- Business Services
        |-- Repositories
        |
        |-- PostgreSQL Database
        |
        |-- PDF Generation
                |
                v
            Supabase Private S3 Storage

## Verification Summary

- Original Phase 1 release: 69 automated backend tests passed.
- 20 concurrent invoice issuance API requests verified.
- Consecutive invoice numbers without gaps or duplicates verified.
- Financial-year counter reset verified.
- Issued invoice editing rejected with HTTP 409.
- Linked credit note creation verified.
- Signed invoice and credit note PDF downloads verified.
- Invalid and expired signed links rejected in automated tests.
- Cloud PDF persistence after Render redeployment verified.
- GitHub Actions CI passed for the integrated implementation.

## Post-Phase 1 Verification

As of 11 December 2026:

- 95 automated backend tests passed.
- Overall instruction coverage: 71.51%.
- Overall line coverage: 70.45%.
- Service instruction coverage: 87.15%.
- Service line coverage: 86.86%.
- JaCoCo coverage reports are generated during Maven verify.
- Code coverage improvements were merged through PR #27.

The original Phase 1 release remains available at:

https://github.com/Abolifaye13/PayTrack/releases/tag/v1.0.0

## Documentation

- [Backend Setup](paytrack-spring-security/README.md)
- [Customer CRUD Module](customer-crud-gstin/README.md)
- [Release Notes](docs/release-notes.md)
- [Test Report](docs/test-report.md)
- [Deployment Runbook](docs/deployment-runbook.md)
- [Technical Design](docs/technical-design.md)
- [API Reference](docs/api-reference.md)
- [Individual Contributions](docs/contributions.md)

## Security

Credentials and signing secrets must be supplied through environment variables. Never commit database passwords, administrator passwords, storage access keys or signing secrets.

The deployed application is intended for demonstration using synthetic data.

## Known Limitations

- Free Render instances may sleep during inactivity.
- Free database and storage services have provider-specific limits.
- The repository contains two backend modules rather than a fully integrated frontend application.
- The implemented technology versions differ from some original specification targets.
- Full compliance with every original acceptance criterion has not yet been independently verified.

## Project Context

Developed as part of the LogicVeda Java Full Stack internship, Phase 1: Invoicing Core.
