# PayTrack - Deployment Runbook

## 1. Deployment Architecture

| Component | Service |
|---|---|
| Source repository | GitHub |
| Continuous integration | GitHub Actions |
| Application hosting | Render |
| Database | Render PostgreSQL |
| PDF storage | Supabase S3-compatible storage |
| Application packaging | Docker |

Live URL: https://paytrack-spring-security-1.onrender.com

## 2. Deployment Configuration

- Repository: Abolifaye13/PayTrack
- Deployment branch: main
- Root directory: paytrack-spring-security
- Runtime: Docker
- Java version: 17
- Render region: Oregon
- Supabase region: Mumbai, ap-south-1
- PDF bucket: paytrack-pdfs

## 3. Required Environment Variables

Database:

- SPRING_DATASOURCE_URL
- SPRING_DATASOURCE_USERNAME
- SPRING_DATASOURCE_PASSWORD

Security:

- PAYTRACK_INVOICE_DOWNLOAD_SECRET
- PAYTRACK_DEPLOYMENT_SECURE_PASSWORDS=true
- PAYTRACK_ADMIN_A_PASSWORD
- PAYTRACK_ADMIN_B_PASSWORD

Object storage:

- PAYTRACK_PDF_STORAGE_TYPE=s3
- PAYTRACK_S3_ENDPOINT
- PAYTRACK_S3_BUCKET=paytrack-pdfs
- PAYTRACK_S3_REGION=ap-south-1
- AWS_ACCESS_KEY_ID
- AWS_SECRET_ACCESS_KEY

Runtime:

- JAVA_TOOL_OPTIONS=-Duser.timezone=Asia/Kolkata
- SERVER_FORWARD_HEADERS_STRATEGY=framework

Secret values must be configured in Render and must never be committed to GitHub.

## 4. Deployment Procedure

1. Create a feature branch for application changes.
2. Run automated tests.
3. Push the branch to GitHub.
4. Create a pull request.
5. Obtain teammate review and verify CI checks.
6. Merge approved changes into main.
7. Open the Render service dashboard.
8. Deploy the latest approved commit.
9. Monitor build and startup logs.
10. Verify authentication and application functionality.

Flyway applies database migrations during application startup.

## 5. Post-Deployment Verification

1. Confirm Render reports Deploy succeeded and Live.
2. Authenticate using an authorized demonstration account.
3. Retrieve a CSRF token.
4. Verify invoice listing.
5. Create and issue a synthetic test invoice if necessary.
6. Verify issued invoice modification is rejected.
7. Generate invoice and credit note PDFs.
8. Confirm files appear in the private Supabase bucket.
9. Verify signed PDF downloads.

Avoid creating unnecessary duplicate test records.

## 6. PDF Storage Configuration

The Supabase bucket must remain private.

Configured restrictions:

- Maximum file size: 5 MB.
- Allowed MIME type: application/pdf.
- Public access: disabled.

The application uses S3-compatible credentials for server-side storage.

PDF access is controlled by application-generated signed download links with a default validity of 900 seconds.

## 7. Rollback Procedure

1. Identify the last known working deployment in Render.
2. Review database migration compatibility.
3. Back up important database data before risky changes.
4. Roll back or redeploy the previously verified commit if compatible.
5. Confirm database connectivity and authentication.
6. Verify invoice and PDF functionality.

Application rollback does not automatically reverse database migrations. Database recovery requires separate planning.

## 8. Secret Rotation

### Database Password

Rotate the password using the database provider's authorized controls, update Render configuration and verify connectivity after redeployment.

### PDF Signing Secret

Generate a new cryptographically random secret and replace PAYTRACK_INVOICE_DOWNLOAD_SECRET in Render.

Existing signed download links become invalid after rotation.

### Storage Access Keys

Create replacement S3 credentials, update Render environment variables, redeploy and verify uploads and downloads before revoking old credentials.

### Administrator Passwords

Update the corresponding deployment password variables and redeploy.

Use unique strong passwords and distribute authorized demonstration credentials securely.

## 9. Troubleshooting

| Problem | Recommended Action |
|---|---|
| Application startup failure | Inspect Render deployment logs |
| Database connection failure | Verify database availability and environment configuration |
| Flyway migration failure | Inspect migration history and schema compatibility |
| Signing secret too short | Configure a secure secret of at least 32 characters |
| HTTP 401 | Verify authentication credentials |
| HTTP 403 | Check authorization, CSRF or signed-token validity |
| HTTP 404 | Verify resource existence and tenant ownership |
| HTTP 409 | Check invoice status or conflicting operation |
| S3 upload failure | Verify endpoint, region, credentials, bucket configuration and provider health |
| Slow initial response | Allow time for the free Render instance to wake up |

## 10. Monitoring and Recovery Limitations

Monitor Render application logs, deployment events, database availability and Supabase storage usage.

The free Render instance can sleep during inactivity. This may affect scheduled background processing.

Free database and storage plans have provider-specific limits. Monitor database expiry and project availability.

A dedicated message queue, dead-letter queue and replay procedure have not been established in the verified implementation.

Do not claim automated disaster recovery or production availability guarantees.


## 11. Temporary Object Storage Failure

On 11 December 2026, live PDF generation temporarily returned HTTP 500, with S3 request failures recorded in Render logs.

The Supabase project dashboard reported an unhealthy status. Existing PDF objects remained visible in the private bucket.

A subsequent retry succeeded without application code changes.

The exact root cause was not established.

Recommended troubleshooting:

1. Inspect Render logs for the underlying exception.
2. Check Supabase project health and provider status.
3. Confirm that the private PDF bucket is accessible.
4. Retry PDF generation after service availability recovers.
5. Verify invoice and credit note downloads.
6. Investigate persistent failures before changing credentials or storage configuration.

Do not make the PDF bucket public as a troubleshooting measure.

## 12. Signed PDF Link Verification

1. Generate fresh signed invoice and credit note download links.
2. Confirm that valid links return HTTP 200 and application/pdf.
3. Modify the signed token and confirm HTTP 403.
4. Wait until the configured validity period has elapsed.
5. Retry the original links and confirm HTTP 403.

The default validity period is 900 seconds.

Do not regenerate the links before the expiry test.

Avoid recording complete signed tokens or credentials in public documentation.

## 13. Customer 60-Day Payment Hold Verification

The client rule blocks a customer from creating a new Pay-Now link when an issued invoice is more than 60 days past due and has an outstanding balance.

- Hold period: 60 days.
- Eligibility endpoint: `GET /api/payments/pay-now-eligibility`.
- A payment must be allocated before the customer becomes eligible again.
- Exactly 60 days past due does not trigger the hold.
- Verify payment allocation and eligibility using authorized test data.
- Do not use real customer financial data during testing.
