
package com.example.paytrack.invoice;

import com.example.paytrack.entity.AppUser;
import com.example.paytrack.entity.invoice.Invoice;
import com.example.paytrack.repository.AppUserRepository;
import com.example.paytrack.repository.InvoiceRepository;
import com.example.paytrack.entity.invoice.CreditNote;
import com.example.paytrack.repository.CreditNoteRepository;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.Base64;

@Service
public class InvoicePdfGenerationService {

        private final InvoiceRepository invoiceRepository;
        private final AppUserRepository appUserRepository;
        private final CreditNoteRepository creditNoteRepository;

        @Value("${paytrack.invoice.pdf-storage:./private-invoice-pdfs}")
        private String storageDirectory;

        @Value("${paytrack.invoice.link-expiry-seconds:900}")
        private long expirySeconds;

        @Value("${paytrack.invoice.download-secret}")
        private String secret;

        public InvoicePdfGenerationService(
                        InvoiceRepository invoiceRepository,
                        AppUserRepository appUserRepository,
                        CreditNoteRepository creditNoteRepository) {

                this.invoiceRepository = invoiceRepository;
                this.appUserRepository = appUserRepository;
                this.creditNoteRepository = creditNoteRepository;
        }

        @Transactional(readOnly = true)
        public String generateInvoicePdf(Long invoiceId, String email)
                        throws Exception {

                AppUser user = appUserRepository.findByEmail(email)
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.UNAUTHORIZED, "User not found"));

                Long organisationId = user.getOrganisation().getId();

                Invoice invoice = invoiceRepository
                                .findByIdAndOrganisation_Id(
                                                invoiceId,
                                                organisationId)
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.NOT_FOUND, "Invoice not found"));

                if (!"ISSUED".equalsIgnoreCase(invoice.getStatus())) {
                        throw new IllegalStateException(
                                        "PDF can only be generated for an issued invoice");
                }

                byte[] pdfBytes = createPdf(invoice);

                Path directory = Paths.get(storageDirectory)
                                .toAbsolutePath()
                                .normalize();

                Files.createDirectories(directory);

                String fileName = organisationId + "-" + invoiceId + ".pdf";

                Path pdfPath = directory.resolve(fileName).normalize();

                if (!pdfPath.startsWith(directory)) {
                        throw new SecurityException("Invalid PDF path");
                }

                Files.write(pdfPath, pdfBytes);

                long expiry = System.currentTimeMillis() / 1000
                                + expirySeconds;

                String payload = organisationId
                                + ":" + invoiceId
                                + ":" + expiry;

                String encodedPayload = Base64.getUrlEncoder()
                                .withoutPadding()
                                .encodeToString(
                                                payload.getBytes(StandardCharsets.UTF_8));

                String signature = sign(encodedPayload);

                return encodedPayload + "." + signature;
        }

        public byte[] downloadInvoicePdf(String token)
                        throws Exception {

                String[] parts = token.split("\\.");

                if (parts.length != 2) {
                        throw new SecurityException("Invalid download token");
                }

                String expectedSignature = sign(parts[0]);

                boolean validSignature = MessageDigest.isEqual(
                                expectedSignature.getBytes(StandardCharsets.UTF_8),
                                parts[1].getBytes(StandardCharsets.UTF_8));

                if (!validSignature) {
                        throw new SecurityException("Invalid token signature");
                }

                String payload = new String(
                                Base64.getUrlDecoder().decode(parts[0]),
                                StandardCharsets.UTF_8);

                String[] values = payload.split(":");

                if (values.length != 3) {
                        throw new SecurityException("Invalid token payload");
                }

                Long organisationId = Long.parseLong(values[0]);
                Long invoiceId = Long.parseLong(values[1]);
                long expiry = Long.parseLong(values[2]);

                if (System.currentTimeMillis() / 1000 >= expiry) {
                        throw new SecurityException("Download link expired");
                }

                Path directory = Paths.get(storageDirectory)
                                .toAbsolutePath()
                                .normalize();

                Path pdfPath = directory
                                .resolve(organisationId + "-" + invoiceId + ".pdf")
                                .normalize();

                if (!pdfPath.startsWith(directory)
                                || !Files.exists(pdfPath)) {
                        throw new ResponseStatusException(
                                        HttpStatus.NOT_FOUND, "Invoice PDF not found");
                }

                return Files.readAllBytes(pdfPath);
        }

        @Transactional(readOnly = true)
        public String generateCreditNotePdf(
                        Long creditNoteId, String email) throws Exception {

                AppUser user = appUserRepository.findByEmail(email)
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.UNAUTHORIZED,
                                                "User not found"));

                Long organisationId = user.getOrganisation().getId();

                CreditNote creditNote = creditNoteRepository
                                .findByIdAndOrganisation_Id(
                                                creditNoteId, organisationId)
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.NOT_FOUND,
                                                "Credit note not found"));

                if (!"ISSUED".equalsIgnoreCase(creditNote.getStatus())) {

                        throw new IllegalStateException(
                                        "PDF can only be generated for an issued credit note");
                }

                byte[] pdfBytes = createCreditNotePdf(creditNote);

                Path directory = Paths.get(storageDirectory)
                                .toAbsolutePath()
                                .normalize();

                Files.createDirectories(directory);

                String fileName = "CN-" + organisationId
                                + "-" + creditNoteId + ".pdf";

                Path pdfPath = directory.resolve(fileName).normalize();

                if (!pdfPath.startsWith(directory)) {
                        throw new SecurityException("Invalid PDF path");
                }

                Files.write(pdfPath, pdfBytes);

                long expiry = System.currentTimeMillis() / 1000
                                + expirySeconds;

                String payload = "CN:" + organisationId
                                + ":" + creditNoteId
                                + ":" + expiry;

                String encodedPayload = Base64.getUrlEncoder()
                                .withoutPadding()
                                .encodeToString(
                                                payload.getBytes(StandardCharsets.UTF_8));

                return encodedPayload + "." + sign(encodedPayload);
        }

        public byte[] downloadCreditNotePdf(String token)
                        throws Exception {

                String[] parts = token.split("\\.", -1);

                if (parts.length != 2) {
                        throw new SecurityException("Invalid download token");
                }

                String expectedSignature = sign(parts[0]);

                boolean validSignature = MessageDigest.isEqual(
                                expectedSignature.getBytes(StandardCharsets.UTF_8),
                                parts[1].getBytes(StandardCharsets.UTF_8));

                if (!validSignature) {
                        throw new SecurityException("Invalid token signature");
                }

                String payload = new String(
                                Base64.getUrlDecoder().decode(parts[0]),
                                StandardCharsets.UTF_8);

                String[] values = payload.split(":");

                if (values.length != 4 || !"CN".equals(values[0])) {
                        throw new SecurityException("Invalid token payload");
                }

                Long organisationId = Long.parseLong(values[1]);
                Long creditNoteId = Long.parseLong(values[2]);
                long expiry = Long.parseLong(values[3]);

                if (System.currentTimeMillis() / 1000 >= expiry) {
                        throw new SecurityException("Download link expired");
                }

                Path directory = Paths.get(storageDirectory)
                                .toAbsolutePath()
                                .normalize();

                Path pdfPath = directory.resolve(
                                "CN-" + organisationId
                                                + "-" + creditNoteId + ".pdf")
                                .normalize();

                if (!pdfPath.startsWith(directory)
                                || !Files.exists(pdfPath)) {

                        throw new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Credit note PDF not found");
                }

                return Files.readAllBytes(pdfPath);
        }

        private String sign(String value) throws Exception {

                Mac mac = Mac.getInstance("HmacSHA256");

                SecretKeySpec key = new SecretKeySpec(
                                secret.getBytes(StandardCharsets.UTF_8),
                                "HmacSHA256");

                mac.init(key);

                byte[] signature = mac.doFinal(
                                value.getBytes(StandardCharsets.UTF_8));

                return Base64.getUrlEncoder()
                                .withoutPadding()
                                .encodeToString(signature);
        }

        private byte[] createPdf(Invoice invoice) throws Exception {

                try (PDDocument document = new PDDocument();
                                ByteArrayOutputStream output = new ByteArrayOutputStream()) {

                        PDPage page = new PDPage();
                        document.addPage(page);

                        PDType1Font font = new PDType1Font(
                                        Standard14Fonts.FontName.HELVETICA);

                        try (PDPageContentStream content = new PDPageContentStream(document, page)) {

                                content.beginText();

                                content.setFont(font, 18);
                                content.newLineAtOffset(50, 750);
                                content.showText("PAYTRACK - INVOICE");

                                content.setFont(font, 12);

                                content.newLineAtOffset(0, -40);
                                content.showText(
                                                "Invoice Number: "
                                                                + safe(invoice.getInvoiceNumber()));

                                content.newLineAtOffset(0, -25);
                                content.showText(
                                                "Subtotal: " + safe(invoice.getSubtotal()));

                                content.newLineAtOffset(0, -25);
                                content.showText(
                                                "CGST: " + safe(invoice.getCgstAmount()));

                                content.newLineAtOffset(0, -25);
                                content.showText(
                                                "SGST: " + safe(invoice.getSgstAmount()));

                                content.newLineAtOffset(0, -25);
                                content.showText(
                                                "IGST: " + safe(invoice.getIgstAmount()));

                                content.newLineAtOffset(0, -25);
                                content.showText(
                                                "Tax Amount: " + safe(invoice.getTaxAmount()));

                                content.newLineAtOffset(0, -25);
                                content.showText(
                                                "Retention: " + safe(invoice.getRetainedAmount()));

                                content.newLineAtOffset(0, -25);
                                content.showText(
                                                "Released Amount: "
                                                                + safe(invoice.getReleasedAmount()));

                                content.newLineAtOffset(0, -25);
                                content.showText(
                                                "Total Amount: " + safe(invoice.getTotalAmount()));

                                content.endText();
                        }

                        document.save(output);

                        return output.toByteArray();
                }
        }

        private byte[] createCreditNotePdf(CreditNote creditNote)
                        throws Exception {

                try (PDDocument document = new PDDocument();
                                ByteArrayOutputStream output = new ByteArrayOutputStream()) {

                        PDPage page = new PDPage();
                        document.addPage(page);

                        PDType1Font font = new PDType1Font(
                                        Standard14Fonts.FontName.HELVETICA);

                        try (PDPageContentStream content = new PDPageContentStream(document, page)) {

                                content.beginText();

                                content.setFont(font, 18);
                                content.newLineAtOffset(50, 750);
                                content.showText("PAYTRACK - CREDIT NOTE");

                                content.setFont(font, 12);

                                content.newLineAtOffset(0, -40);
                                content.showText(
                                                "Credit Note Number: "
                                                                + safe(creditNote.getCreditNoteNumber()));

                                content.newLineAtOffset(0, -25);
                                content.showText(
                                                "Original Invoice ID: "
                                                                + safe(creditNote.getInvoiceId()));

                                content.newLineAtOffset(0, -25);
                                content.showText(
                                                "Original Invoice Number: "
                                                                + safe(creditNote.getInvoice()
                                                                                .getInvoiceNumber()));

                                content.newLineAtOffset(0, -25);
                                content.showText(
                                                "Credit Amount: "
                                                                + safe(creditNote.getAmount())
                                                                + " " + safe(creditNote.getCurrency()));

                                content.newLineAtOffset(0, -25);
                                content.showText(
                                                "Status: " + safe(creditNote.getStatus()));

                                content.newLineAtOffset(0, -25);
                                content.showText(
                                                "Created At: "
                                                                + safe(creditNote.getCreatedAt()));

                                content.newLineAtOffset(0, -25);
                                content.showText("Reason:");

                                String reason = safe(creditNote.getReason())
                                                .replaceAll("[^\\x20-\\x7E]", " ");

                                for (int i = 0; i < reason.length(); i += 65) {

                                        content.newLineAtOffset(0, -18);

                                        content.showText(
                                                        reason.substring(
                                                                        i,
                                                                        Math.min(i + 65, reason.length())));
                                }

                                content.endText();
                        }

                        document.save(output);

                        return output.toByteArray();
                }
        }

        private String safe(Object value) {
                return value == null ? "N/A" : value.toString();
        }
}
