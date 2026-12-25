package com.example.paytrack.service;

import com.example.paytrack.entity.invoice.Invoice;
import com.example.paytrack.entity.invoice.InvoiceLine;
import com.example.paytrack.repository.InvoiceRepository;
import com.example.paytrack.repository.InvoiceLineRepository;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InvoicePdfServiceTest {

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private InvoiceLineRepository invoiceLineRepository;

    @TempDir
    Path temporaryDirectory;

    private InvoicePdfService service;

    private static final String SECRET =
            "test-only-secret-for-pdf-unit-testing-12345";

    @BeforeEach
    void setUp() {
        service = new InvoicePdfService(
                invoiceRepository,
                invoiceLineRepository,
                temporaryDirectory.toString(),
                SECRET,
                900L
        );
    }

    private Invoice createInvoice(String status) {
        Invoice invoice = new Invoice();

        invoice.setInvoiceNumber("INV-2026-27-0001");
        invoice.setStatus(status);
        invoice.setCurrency("INR");
        invoice.setSupplierState("Maharashtra");
        invoice.setCustomerState("Maharashtra");
        invoice.setSubtotal(new BigDecimal("1000"));
        invoice.setCgstAmount(new BigDecimal("90"));
        invoice.setSgstAmount(new BigDecimal("90"));
        invoice.setIgstAmount(BigDecimal.ZERO);
        invoice.setTaxAmount(new BigDecimal("180"));
        invoice.setRetentionPercentage(BigDecimal.ZERO);
        invoice.setRetainedAmount(BigDecimal.ZERO);
        invoice.setReleasedAmount(BigDecimal.ZERO);
        invoice.setTotalAmount(new BigDecimal("1180"));

        return invoice;
    }

    private InvoiceLine createLine() {
        InvoiceLine line = new InvoiceLine();

        line.setQuantity(BigDecimal.ONE);
        line.setUnitPrice(new BigDecimal("1000"));
        line.setDiscount(BigDecimal.ZERO);
        line.setGstRate(new BigDecimal("18"));
        line.setCurrency("INR");
        line.setLineTotal(new BigDecimal("1180"));

        return line;
    }

    private void prepareInvoice(List<InvoiceLine> lines) {
        when(invoiceRepository.findByIdAndOrganisation_Id(1L, 1L))
                .thenReturn(Optional.of(createInvoice("ISSUED")));

        when(invoiceLineRepository.findByInvoice_Id(1L))
                .thenReturn(lines);
    }

    private String extractToken(InvoicePdfService.DownloadLink link) {
        return link.downloadUrl().split("token=", 2)[1];
    }

    @Test
    void rejectsShortSigningSecret() {
        assertThrows(IllegalArgumentException.class,
                () -> new InvoicePdfService(
                        invoiceRepository,
                        invoiceLineRepository,
                        temporaryDirectory.toString(),
                        "short",
                        900L));
    }

    @Test
    void rejectsNullSigningSecret() {
        assertThrows(IllegalArgumentException.class,
                () -> new InvoicePdfService(
                        invoiceRepository,
                        invoiceLineRepository,
                        temporaryDirectory.toString(),
                        null,
                        900L));
    }

    @Test
    void rejectsInvalidExpiryConfiguration() {
        assertThrows(IllegalArgumentException.class,
                () -> new InvoicePdfService(
                        invoiceRepository,
                        invoiceLineRepository,
                        temporaryDirectory.toString(),
                        SECRET,
                        0L));
    }

    @Test
    void rejectsMissingInvoiceId() {
        assertThrows(IllegalArgumentException.class,
                () -> service.generateInvoicePdf(null, 1L));
    }

    @Test
    void rejectsMissingOrganisationId() {
        assertThrows(IllegalArgumentException.class,
                () -> service.generateInvoicePdf(1L, null));
    }

    @Test
    void rejectsInvoiceNotFound() {
        when(invoiceRepository.findByIdAndOrganisation_Id(1L, 1L))
                .thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> service.generateInvoicePdf(1L, 1L));
    }

    @Test
    void rejectsDraftInvoice() {
        when(invoiceRepository.findByIdAndOrganisation_Id(1L, 1L))
                .thenReturn(Optional.of(createInvoice("DRAFT")));

        assertThrows(IllegalStateException.class,
                () -> service.generateInvoicePdf(1L, 1L));
    }

    @Test
    void generatesAndStoresInvoicePdf() throws Exception {
        prepareInvoice(List.of(createLine()));

        InvoicePdfService.DownloadLink link =
                service.generateInvoicePdf(1L, 1L);

        assertNotNull(link);
        assertTrue(link.downloadUrl().contains("token="));
        assertTrue(link.expiresAt() > System.currentTimeMillis() / 1000);

        Path pdf = temporaryDirectory.resolve("invoice-1-org-1.pdf");

        assertTrue(Files.exists(pdf));
        assertTrue(Files.size(pdf) > 0);
    }

    @Test
    void validTokenDownloadsPdf() throws Exception {
        prepareInvoice(List.of(createLine()));

        String token = extractToken(
                service.generateInvoicePdf(1L, 1L));

        byte[] pdf = service.downloadPdfUsingToken(token);

        assertArrayEquals(
                Files.readAllBytes(
                        temporaryDirectory.resolve("invoice-1-org-1.pdf")),
                pdf);

        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertEquals(1, document.getNumberOfPages());
        }
    }

    @Test
    void generatesMultiplePdfPages() throws Exception {
        prepareInvoice(Collections.nCopies(30, createLine()));

        String token = extractToken(
                service.generateInvoicePdf(1L, 1L));

        byte[] pdf = service.downloadPdfUsingToken(token);

        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertEquals(2, document.getNumberOfPages());
        }
    }

    @Test
    void rejectsNullToken() {
        assertThrows(IllegalArgumentException.class,
                () -> service.downloadPdfUsingToken(null));
    }

    @Test
    void rejectsBlankToken() {
        assertThrows(IllegalArgumentException.class,
                () -> service.downloadPdfUsingToken(""));
    }

    @Test
    void rejectsMalformedToken() {
        assertThrows(IllegalArgumentException.class,
                () -> service.downloadPdfUsingToken("invalid-token"));
    }

    @Test
    void rejectsModifiedSignature() {
        prepareInvoice(List.of(createLine()));

        String token = extractToken(
                service.generateInvoicePdf(1L, 1L));

        int index = token.indexOf('.') + 1;

        char replacement = token.charAt(index) == 'A' ? 'B' : 'A';

        String modified = token.substring(0, index)
                + replacement
                + token.substring(index + 1);

        assertThrows(IllegalArgumentException.class,
                () -> service.downloadPdfUsingToken(modified));
    }

    @Test
    void rejectsMissingPdfFile() throws Exception {
        prepareInvoice(List.of(createLine()));

        String token = extractToken(
                service.generateInvoicePdf(1L, 1L));

        Files.delete(
                temporaryDirectory.resolve("invoice-1-org-1.pdf"));

        assertThrows(IllegalArgumentException.class,
                () -> service.downloadPdfUsingToken(token));
    }

    @Test
    void rejectsExpiredToken() throws Exception {
        service = new InvoicePdfService(
                invoiceRepository,
                invoiceLineRepository,
                temporaryDirectory.toString(),
                SECRET,
                1L
        );

        prepareInvoice(List.of(createLine()));

        String token = extractToken(
                service.generateInvoicePdf(1L, 1L));

        Thread.sleep(2100);

        assertThrows(IllegalArgumentException.class,
                () -> service.downloadPdfUsingToken(token));
    }
}
