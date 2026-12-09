package com.example.paytrack.service;

import com.example.paytrack.entity.invoice.Invoice;
import com.example.paytrack.entity.invoice.InvoiceLine;
import com.example.paytrack.repository.InvoiceLineRepository;
import com.example.paytrack.repository.InvoiceRepository;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.List;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

@Service
public class InvoicePdfService {

    private final InvoiceRepository invoiceRepository;
    private final InvoiceLineRepository invoiceLineRepository;
    private final Path storageDirectory;
    private final byte[] signingSecret;
    private final long linkExpirySeconds;

    public InvoicePdfService(
            InvoiceRepository invoiceRepository,
            InvoiceLineRepository invoiceLineRepository,
            @Value("${paytrack.invoice.pdf-storage:./private-invoice-pdfs}")
            String storageDirectory,
            @Value("${paytrack.invoice.download-secret}")
            String downloadSecret,
            @Value("${paytrack.invoice.link-expiry-seconds:900}")
            long linkExpirySeconds
    ) {
        this.invoiceRepository = invoiceRepository;
        this.invoiceLineRepository = invoiceLineRepository;
        this.storageDirectory = Path.of(storageDirectory).toAbsolutePath().normalize();

        if (downloadSecret == null || downloadSecret.length() < 32) {
            throw new IllegalArgumentException(
                    "Invoice download secret must be at least 32 characters"
            );
        }

        this.signingSecret = downloadSecret.getBytes(StandardCharsets.UTF_8);

        if (linkExpirySeconds <= 0) {
            throw new IllegalArgumentException(
                    "Link expiry must be greater than zero"
            );
        }

        this.linkExpirySeconds = linkExpirySeconds;
    }

    public DownloadLink generateInvoicePdf(
            Long invoiceId,
            Long organisationId
    ) {
        if (invoiceId == null || organisationId == null) {
            throw new IllegalArgumentException(
                    "Invoice ID and organisation ID are required"
            );
        }

        Invoice invoice = invoiceRepository
                .findByIdAndOrganisation_Id(invoiceId, organisationId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Invoice not found"
                ));

        if (!"ISSUED".equalsIgnoreCase(invoice.getStatus())) {
            throw new IllegalStateException(
                    "PDF can only be generated for issued invoices"
            );
        }

        List<InvoiceLine> lines =
                invoiceLineRepository.findByInvoice_Id(invoiceId);

        // Prevent generating an empty invoice PDF.
        if (lines == null || lines.isEmpty()) {
            throw new IllegalStateException(
                    "Cannot generate invoice PDF without invoice lines"
            );
        }

        byte[] pdfBytes = createPdf(invoice, lines);

        try {
            Files.createDirectories(storageDirectory);

            Path pdfPath = getPdfPath(invoiceId, organisationId);

            Files.write(pdfPath, pdfBytes);
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Unable to store invoice PDF",
                    exception
            );
        }

        long expiry = System.currentTimeMillis() / 1000
                + linkExpirySeconds;

        String token = createToken(invoiceId, organisationId, expiry);

        String downloadUrl =
                "/api/invoices/pdf-download?token=" + token;

        return new DownloadLink(downloadUrl, expiry);
    }

    public byte[] downloadPdfUsingToken(String token) {
        TokenData tokenData = validateToken(token);

        Path pdfPath = getPdfPath(
                tokenData.invoiceId(),
                tokenData.organisationId()
        );

        if (!Files.exists(pdfPath) || !Files.isRegularFile(pdfPath)) {
            throw new IllegalArgumentException(
                    "Invoice PDF not found"
            );
        }

        try {
            return Files.readAllBytes(pdfPath);
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Unable to read invoice PDF",
                    exception
            );
        }
    }

    private byte[] createPdf(
            Invoice invoice,
            List<InvoiceLine> lines
    ) {
        try (
                PDDocument document = new PDDocument();
                ByteArrayOutputStream output = new ByteArrayOutputStream()
        ) {
            PDType1Font regularFont = new PDType1Font(
                    Standard14Fonts.FontName.HELVETICA
            );

            PDType1Font boldFont = new PDType1Font(
                    Standard14Fonts.FontName.HELVETICA_BOLD
            );

            int linesPerPage = 28;
            int totalPages = Math.max(
                    1,
                    (int) Math.ceil((double) lines.size() / linesPerPage)
            );

            for (int pageIndex = 0; pageIndex < totalPages; pageIndex++) {
                PDPage page = new PDPage(PDRectangle.A4);
                document.addPage(page);

                try (PDPageContentStream content =
                             new PDPageContentStream(document, page)) {

                    float x = 50;
                    float y = 790;

                    y = writeText(
                            content,
                            boldFont,
                            18,
                            x,
                            y,
                            "INVOICE"
                    );

                    y -= 25;

                    y = writeText(
                            content,
                            regularFont,
                            11,
                            x,
                            y,
                            "Invoice Number: " + safe(invoice.getInvoiceNumber())
                    );

                    y = writeText(
                            content,
                            regularFont,
                            11,
                            x,
                            y,
                            "Status: " + safe(invoice.getStatus())
                    );

                    y = writeText(
                            content,
                            regularFont,
                            11,
                            x,
                            y,
                            "Created At: " + safe(String.valueOf(
                                    invoice.getCreatedAt()
                            ))
                    );

                    y = writeText(
                            content,
                            regularFont,
                            11,
                            x,
                            y,
                            "Currency: " + safe(invoice.getCurrency())
                    );

                    y -= 20;

                    y = writeText(
                            content,
                            boldFont,
                            10,
                            x,
                            y,
                            "Qty       Unit Price       Discount       GST %       Line Total"
                    );

                    y -= 5;

                    content.moveTo(x, y);
                    content.lineTo(545, y);
                    content.stroke();

                    y -= 18;

                    int start = pageIndex * linesPerPage;
                    int end = Math.min(
                            start + linesPerPage,
                            lines.size()
                    );

                    for (int i = start; i < end; i++) {
                        InvoiceLine line = lines.get(i);

                        String row =
                                safe(String.valueOf(line.getQuantity()))
                                + "       "
                                + money(line.getUnitPrice())
                                + "       "
                                + money(line.getDiscount())
                                + "       "
                                + safe(String.valueOf(line.getGstRate()))
                                + "       "
                                + money(line.getLineTotal());

                        y = writeText(
                                content,
                                regularFont,
                                9,
                                x,
                                y,
                                row
                        );
                    }

                    if (pageIndex == totalPages - 1) {
                        y -= 25;

                        y = writeText(
                                content,
                                boldFont,
                                11,
                                x,
                                y,
                                "Subtotal: " + money(invoice.getSubtotal())
                        );

                        y = writeText(
                                content,
                                regularFont,
                                11,
                                x,
                                y,
                                "CGST: " + money(invoice.getCgstAmount())
                        );

                        y = writeText(
                                content,
                                regularFont,
                                11,
                                x,
                                y,
                                "SGST: " + money(invoice.getSgstAmount())
                        );

                        y = writeText(
                                content,
                                regularFont,
                                11,
                                x,
                                y,
                                "IGST: " + money(invoice.getIgstAmount())
                        );

                        y = writeText(
                                content,
                                regularFont,
                                11,
                                x,
                                y,
                                "Tax Total: " + money(invoice.getTaxAmount())
                        );

                        y = writeText(
                                content,
                                regularFont,
                                11,
                                x,
                                y,
                                "Retention %: "
                                + safe(String.valueOf(
                                        invoice.getRetentionPercentage()
                                ))
                        );

                        y = writeText(
                                content,
                                regularFont,
                                11,
                                x,
                                y,
                                "Retained Amount: "
                                + money(invoice.getRetainedAmount())
                        );

                        y = writeText(
                                content,
                                regularFont,
                                11,
                                x,
                                y,
                                "Released Amount: "
                                + money(invoice.getReleasedAmount())
                        );

                        y -= 5;

                        writeText(
                                content,
                                boldFont,
                                13,
                                x,
                                y,
                                "TOTAL: " + money(invoice.getTotalAmount())
                        );
                    }

                    writeText(
                            content,
                            regularFont,
                            9,
                            50,
                            30,
                            "Page " + (pageIndex + 1)
                                    + " of " + totalPages
                    );
                }
            }

            document.save(output);
            return output.toByteArray();

        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Unable to generate invoice PDF",
                    exception
            );
        }
    }

    private float writeText(
            PDPageContentStream content,
            PDType1Font font,
            float fontSize,
            float x,
            float y,
            String text
    ) throws IOException {
        content.beginText();
        content.setFont(font, fontSize);
        content.newLineAtOffset(x, y);
        content.showText(safe(text));
        content.endText();

        return y - 16;
    }

    private String money(java.math.BigDecimal amount) {
        if (amount == null) {
            return "0.00";
        }

        return amount.setScale(
                2,
                java.math.RoundingMode.HALF_UP
        ).toPlainString();
    }

    private String safe(String value) {
        if (value == null) {
            return "";
        }

        // Standard PDF fonts support WinAnsi; replace unsupported characters.
        return value.replaceAll("[^\\x20-\\x7E]", "?");
    }

    private Path getPdfPath(
            Long invoiceId,
            Long organisationId
    ) {
        return storageDirectory.resolve(
                "invoice-" + invoiceId + "-org-" + organisationId + ".pdf"
        );
    }

    private String createToken(
            Long invoiceId,
            Long organisationId,
            long expiry
    ) {
        String payload =
                invoiceId + ":" + organisationId + ":" + expiry;

        String encodedPayload = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(
                        payload.getBytes(StandardCharsets.UTF_8)
                );

        String signature = sign(encodedPayload);

        return encodedPayload + "." + signature;
    }

    private TokenData validateToken(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException(
                    "Download token is required"
            );
        }

        String[] parts = token.split("\\.", -1);

        if (parts.length != 2) {
            throw new IllegalArgumentException(
                    "Invalid download token"
            );
        }

        String expectedSignature = sign(parts[0]);

        boolean validSignature = MessageDigest.isEqual(
                expectedSignature.getBytes(StandardCharsets.UTF_8),
                parts[1].getBytes(StandardCharsets.UTF_8)
        );

        if (!validSignature) {
            throw new IllegalArgumentException(
                    "Invalid download signature"
            );
        }

        try {
            String payload = new String(
                    Base64.getUrlDecoder().decode(parts[0]),
                    StandardCharsets.UTF_8
            );

            String[] values = payload.split(":", -1);

            if (values.length != 3) {
                throw new IllegalArgumentException(
                        "Invalid download token payload"
                );
            }

            Long invoiceId = Long.parseLong(values[0]);
            Long organisationId = Long.parseLong(values[1]);
            long expiry = Long.parseLong(values[2]);

            long now = System.currentTimeMillis() / 1000;

            if (invoiceId <= 0 || organisationId <= 0) {
                throw new IllegalArgumentException(
                        "Invalid invoice or organisation ID"
                );
            }

            if (expiry <= now) {
                throw new IllegalArgumentException(
                        "Download link has expired"
                );
            }

            return new TokenData(
                    invoiceId,
                    organisationId,
                    expiry
            );

        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "Invalid or expired download token",
                    exception
            );
        }
    }

    private String sign(String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");

            SecretKeySpec key = new SecretKeySpec(
                    signingSecret,
                    "HmacSHA256"
            );

            mac.init(key);

            byte[] signature = mac.doFinal(
                    value.getBytes(StandardCharsets.UTF_8)
            );

            return Base64.getUrlEncoder()
                    .withoutPadding()
                    .encodeToString(signature);

        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Unable to sign download token",
                    exception
            );
        }
    }

    public record DownloadLink(
            String downloadUrl,
            long expiresAt
    ) {
    }

    private record TokenData(
            Long invoiceId,
            Long organisationId,
            long expiry
    ) {
    }
}