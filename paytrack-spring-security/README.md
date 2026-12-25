# PayTrack Spring Security Backend

The main PayTrack backend provides secure multi-tenant invoice processing, credit notes, recurring billing, milestone retention and PDF generation.

## Prerequisites

- Java 17
- Docker Desktop for local infrastructure
- PostgreSQL
- Git
- Maven Wrapper included in the repository

## Local Setup

From the repository root:

    docker compose up -d

Navigate to the backend:

    cd paytrack-spring-security

Configure the required environment variables before starting the application.

## Environment Variables

| Variable | Purpose |
|---|---|
| SPRING_DATASOURCE_URL | PostgreSQL JDBC connection URL |
| SPRING_DATASOURCE_USERNAME | Database username |
| SPRING_DATASOURCE_PASSWORD | Database password |
| SPRING_JPA_HIBERNATE_DDL_AUTO | Set to validate |
| SPRING_FLYWAY_ENABLED | Enable database migrations |
| PAYTRACK_INVOICE_DOWNLOAD_SECRET | Secure PDF signing secret, at least 32 characters |
| PAYTRACK_INVOICE_LINK_EXPIRY_SECONDS | Signed link lifetime, default 900 |
| PAYTRACK_PDF_STORAGE_TYPE | local or s3 |
| PAYTRACK_INVOICE_PDF_STORAGE | Local PDF directory |
| PAYTRACK_S3_ENDPOINT | S3-compatible endpoint |
| PAYTRACK_S3_BUCKET | Private PDF bucket |
| PAYTRACK_S3_REGION | Object storage region |
| AWS_ACCESS_KEY_ID | S3 access key |
| AWS_SECRET_ACCESS_KEY | S3 secret key |
| PAYTRACK_DEPLOYMENT_SECURE_PASSWORDS | Enable deployment password replacement |
| PAYTRACK_ADMIN_A_PASSWORD | Organisation A administrator password |
| PAYTRACK_ADMIN_B_PASSWORD | Organisation B administrator password |
| SERVER_FORWARD_HEADERS_STRATEGY | Set to framework behind Render proxy |
| JAVA_TOOL_OPTIONS | Business timezone configuration |

Use application.properties.example as the configuration template.

For local development, copy the template if application.properties does not already exist:

    Copy-Item src/main/resources/application.properties.example src/main/resources/application.properties

Supply all required secrets through environment variables.

## Start Application

Windows PowerShell:

    .\mvnw.cmd spring-boot:run

## Run Automated Tests

    .\mvnw.cmd clean verify

A running PostgreSQL instance and valid test environment configuration are required.

Use a dedicated test database rather than the deployed database.


## Code Coverage Reporting

JaCoCo generates code coverage reports automatically during the Maven verify phase.

Run the complete test suite:

    .\mvnw.cmd clean verify

Open the HTML coverage report in Windows PowerShell:

    Invoke-Item target\site\jacoco\index.html

Additional report formats:

- target/site/jacoco/jacoco.csv
- target/site/jacoco/jacoco.xml

The reports include instruction, line, branch, method and class coverage.

Use a dedicated local test database and configure the required environment variables before executing tests.

## Main API Endpoints

| Method | Endpoint | Purpose |
|---|---|---|
| GET | /api/auth/login | Authenticated login response |
| GET | /api/csrf | Obtain CSRF token |
| POST | /api/invoices/draft | Create invoice draft |
| GET | /api/invoices | List organisation invoices |
| GET | /api/invoices/{id} | Retrieve invoice |
| PUT | /api/invoices/{id} | Update draft invoice |
| POST | /api/invoices/{id}/issue | Issue invoice |
| POST | /api/invoices/{id}/credit-notes | Create linked credit note |
| GET | /api/invoices/{id}/credit-notes | List linked credit notes |
| POST | /api/invoices/{id}/generate-pdf | Generate invoice PDF |
| GET | /api/invoices/pdf-download | Download invoice using signed token |
| POST | /api/invoices/credit-notes/{id}/generate-pdf | Generate credit note PDF |
| GET | /api/invoices/credit-notes/pdf-download | Download credit note using signed token |
| GET | /api/organisations/invoice-prefix | View invoice prefix |
| PUT | /api/organisations/invoice-prefix | Configure invoice prefix |
| POST | /api/milestones | Create milestone |
| PUT | /api/milestones/{id}/complete | Complete milestone |

## Invoice Lifecycle

    DRAFT --> ISSUED

Draft invoices can be edited. Issued invoices cannot be edited through the invoice update API. Corrections are represented by linked credit notes.

## Invoice Numbering

Final invoice numbers are allocated only when an invoice is issued.

Example:

    INV-2026-27-0001

The numbering series is scoped to an organisation, financial year and prefix. PostgreSQL row locking and transactional updates prevent duplicate allocations and gaps caused by rolled-back issuance transactions.

The Indian financial year starts on April 1.

## PDF Storage

Two storage modes are supported:

- Local: private filesystem storage for development.
- S3: persistent object storage for deployment.

The deployed application uses a private Supabase bucket named paytrack-pdfs.

PDF download links are signed using HMAC-SHA256 and have a default validity of 900 seconds.

## Authentication and CSRF

Protected endpoints require authentication. State-changing requests also require a valid CSRF token and its associated session.

Signed PDF download endpoints allow access through a valid signed token without requiring a separate login.

## Deployment

The backend is deployed using Docker on Render with PostgreSQL and Supabase object storage.

Live URL:

https://paytrack-1zo6.onrender.com
