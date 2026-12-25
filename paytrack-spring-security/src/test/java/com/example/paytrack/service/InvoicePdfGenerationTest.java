package com.example.paytrack.service;

import com.example.paytrack.entity.Organisation;
import com.example.paytrack.entity.customer.Customer;
import com.example.paytrack.entity.invoice.Invoice;
import com.example.paytrack.entity.invoice.InvoiceLine;
import com.example.paytrack.invoice.InvoicePdfGenerationService;
import com.example.paytrack.repository.OrganisationRepository;
import com.example.paytrack.repository.customer.CustomerRepository;
import com.example.paytrack.service.CreditNoteService;
import com.example.paytrack.service.InvoiceService;
import com.example.paytrack.entity.invoice.CreditNote;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class InvoicePdfGenerationTest {

        @Autowired
        private InvoicePdfGenerationService pdfService;

        @Autowired
        private InvoiceService invoiceService;

        @Autowired
        private CreditNoteService creditNoteService;
        @Autowired
        private OrganisationRepository organisationRepository;

        @Autowired
        private CustomerRepository customerRepository;

        @TempDir
        Path temporaryDirectory;

        private static final String USER_A = "adminA@paytrack.com";

        private static final String USER_B = "adminB@paytrack.com";

        @BeforeEach
        void configureTestStorage() {

                ReflectionTestUtils.setField(
                                pdfService,
                                "storageDirectory",
                                temporaryDirectory.toString());

                ReflectionTestUtils.setField(
                                pdfService,
                                "expirySeconds",
                                900L);
        }

        @org.junit.jupiter.api.AfterEach
        void restoreConfiguration() {

                ReflectionTestUtils.setField(
                                pdfService,
                                "storageDirectory",
                                originalStorageDirectory);

                ReflectionTestUtils.setField(
                                pdfService,
                                "expirySeconds",
                                originalExpirySeconds);
        }

        private String originalStorageDirectory;
        private Long originalExpirySeconds;

        @Autowired
        void captureConfiguration(
                        InvoicePdfGenerationService service) {

                originalStorageDirectory = (String) ReflectionTestUtils.getField(
                                service, "storageDirectory");

                originalExpirySeconds = (Long) ReflectionTestUtils.getField(
                                service, "expirySeconds");
        }

        private Invoice createInvoice(boolean issue) {

                Organisation organisation = organisationRepository.findById(1L)
                                .orElseThrow();

                Customer customer = new Customer();
                customer.setName("PDF Test Customer");
                customer.setEmail("pdf-" + java.util.UUID.randomUUID() + "@test.com");
                customer.setOrganisation(organisation);
                customer = customerRepository.saveAndFlush(customer);

                Invoice invoice = new Invoice();

                invoice.setOrganisation(organisation);
                invoice.setCustomer(customer);
                invoice.setCurrency("INR");
                invoice.setSupplierState("Maharashtra");
                invoice.setCustomerState("Maharashtra");
                invoice.setRetentionPercentage(BigDecimal.ZERO);

                InvoiceLine line = new InvoiceLine();

                line.setQuantity(BigDecimal.ONE);
                line.setUnitPrice(new BigDecimal("1000"));
                line.setDiscount(BigDecimal.ZERO);
                line.setGstRate(new BigDecimal("18"));
                line.setCurrency("INR");

                Invoice draft = invoiceService.createDraft(
                                invoice, List.of(line));

                if (issue) {
                        return invoiceService.issueInvoice(draft.getId());
                }

                return draft;
        }

        private CreditNote createCreditNote() {

                Invoice invoice = createInvoice(true);

                return creditNoteService.createCreditNote(
                                invoice.getId(),
                                1L,
                                new BigDecimal("200.00"),
                                "INR",
                                "Correction of excess billing");
        }

        @Test
        void issuedInvoicePdfIsGeneratedAndStored()
                        throws Exception {

                Invoice invoice = createInvoice(true);

                String token = pdfService.generateInvoicePdf(
                                invoice.getId(), USER_A);

                assertNotNull(token);
                assertFalse(token.isBlank());

                Path pdfPath = temporaryDirectory.resolve(
                                "1-" + invoice.getId() + ".pdf");

                assertTrue(Files.exists(pdfPath));
                assertTrue(Files.size(pdfPath) > 0);
        }

        @Test
        void validSignedTokenDownloadsPdf()
                        throws Exception {

                Invoice invoice = createInvoice(true);

                String token = pdfService.generateInvoicePdf(
                                invoice.getId(), USER_A);

                byte[] pdf = pdfService.downloadInvoicePdf(token);

                assertNotNull(pdf);
                assertTrue(pdf.length > 5);

                String header = new String(
                                pdf, 0, 5, StandardCharsets.US_ASCII);

                assertEquals("%PDF-", header);

                assertArrayEquals(
                                Files.readAllBytes(
                                                temporaryDirectory.resolve(
                                                                "1-" + invoice.getId() + ".pdf")),
                                pdf);
        }

        @Test
        void draftInvoiceCannotGenerateOfficialPdf() {

                Invoice invoice = createInvoice(false);

                assertThrows(
                                IllegalStateException.class,
                                () -> pdfService.generateInvoicePdf(
                                                invoice.getId(), USER_A));
        }

        @Test
        void anotherOrganisationCannotGeneratePdf() {

                Invoice invoice = createInvoice(true);

                ResponseStatusException exception = assertThrows(
                                ResponseStatusException.class,
                                () -> pdfService.generateInvoicePdf(
                                                invoice.getId(), USER_B));

                assertEquals(
                                HttpStatus.NOT_FOUND,
                                exception.getStatusCode());

                assertEquals(
                                "Invoice not found",
                                exception.getReason());
        }

        @Test
        void modifiedTokenIsRejected()
                        throws Exception {

                Invoice invoice = createInvoice(true);

                String token = pdfService.generateInvoicePdf(
                                invoice.getId(), USER_A);

                int signatureStart = token.indexOf('.') + 1;

                char original = token.charAt(signatureStart);

                char replacement = original == 'A' ? 'B' : 'A';

                String modifiedToken = token.substring(0, signatureStart)
                                + replacement
                                + token.substring(signatureStart + 1);

                assertThrows(
                                SecurityException.class,
                                () -> pdfService.downloadInvoicePdf(
                                                modifiedToken));
        }

        @Test
        void expiredDownloadTokenIsRejected()
                        throws Exception {

                ReflectionTestUtils.setField(
                                pdfService,
                                "expirySeconds",
                                -1L);

                Invoice invoice = createInvoice(true);

                String token = pdfService.generateInvoicePdf(
                                invoice.getId(), USER_A);

                SecurityException exception = assertThrows(
                                SecurityException.class,
                                () -> pdfService.downloadInvoicePdf(token));

                assertEquals(
                                "Download link expired",
                                exception.getMessage());
        }

        @Test
        void malformedTokenIsRejected() {

                assertThrows(
                                SecurityException.class,
                                () -> pdfService.downloadInvoicePdf(
                                                "invalid-token"));
        }

        @Test
        void creditNotePdfIsGeneratedAndStored()
                        throws Exception {

                CreditNote creditNote = createCreditNote();

                String token = pdfService.generateCreditNotePdf(
                                creditNote.getId(), USER_A);

                assertNotNull(token);
                assertFalse(token.isBlank());

                Path pdfPath = temporaryDirectory.resolve(
                                "CN-1-" + creditNote.getId() + ".pdf");

                assertTrue(Files.exists(pdfPath));
                assertTrue(Files.size(pdfPath) > 0);
        }

        @Test
        void validCreditNoteTokenDownloadsPdf()
                        throws Exception {

                CreditNote creditNote = createCreditNote();

                String token = pdfService.generateCreditNotePdf(
                                creditNote.getId(), USER_A);

                byte[] pdf = pdfService.downloadCreditNotePdf(token);

                assertNotNull(pdf);
                assertTrue(pdf.length > 5);

                String header = new String(
                                pdf, 0, 5, StandardCharsets.US_ASCII);

                assertEquals("%PDF-", header);

                assertArrayEquals(
                                Files.readAllBytes(
                                                temporaryDirectory.resolve(
                                                                "CN-1-" + creditNote.getId()
                                                                                + ".pdf")),
                                pdf);
        }

        @Test
        void creditNotePdfContainsLinkedInvoiceDetails()
                        throws Exception {

                CreditNote creditNote = createCreditNote();

                String token = pdfService.generateCreditNotePdf(
                                creditNote.getId(), USER_A);

                byte[] pdf = pdfService.downloadCreditNotePdf(token);

                try (PDDocument document = Loader.loadPDF(pdf)) {

                        String text = new PDFTextStripper()
                                        .getText(document);

                        assertTrue(text.contains(
                                        "PAYTRACK - CREDIT NOTE"));

                        assertTrue(text.contains(
                                        creditNote.getCreditNoteNumber()));

                        assertTrue(text.contains(
                                        "Original Invoice ID: "
                                                        + creditNote.getInvoiceId()));

                        assertTrue(text.contains(
                                        "200.00 INR"));

                        assertTrue(text.contains(
                                        "Correction of excess billing"));
                }
        }

        @Test
        void anotherOrganisationCannotGenerateCreditNotePdf() {

                CreditNote creditNote = createCreditNote();

                ResponseStatusException exception = assertThrows(
                                ResponseStatusException.class,
                                () -> pdfService.generateCreditNotePdf(
                                                creditNote.getId(), USER_B));

                assertEquals(
                                HttpStatus.NOT_FOUND,
                                exception.getStatusCode());

                assertEquals(
                                "Credit note not found",
                                exception.getReason());
        }

        @Test
        void modifiedCreditNoteTokenIsRejected()
                        throws Exception {

                CreditNote creditNote = createCreditNote();

                String token = pdfService.generateCreditNotePdf(
                                creditNote.getId(), USER_A);

                int signatureStart = token.indexOf('.') + 1;

                char original = token.charAt(signatureStart);

                char replacement = original == 'A' ? 'B' : 'A';

                String modifiedToken = token.substring(0, signatureStart)
                                + replacement
                                + token.substring(signatureStart + 1);

                assertThrows(
                                SecurityException.class,
                                () -> pdfService.downloadCreditNotePdf(
                                                modifiedToken));
        }

        @Test
        void expiredCreditNoteTokenIsRejected()
                        throws Exception {

                ReflectionTestUtils.setField(
                                pdfService,
                                "expirySeconds",
                                -1L);

                CreditNote creditNote = createCreditNote();

                String token = pdfService.generateCreditNotePdf(
                                creditNote.getId(), USER_A);

                SecurityException exception = assertThrows(
                                SecurityException.class,
                                () -> pdfService.downloadCreditNotePdf(token));

                assertEquals(
                                "Download link expired",
                                exception.getMessage());
        }

        @Test
        void invoiceTokenCannotDownloadCreditNotePdf()
                        throws Exception {

                Invoice invoice = createInvoice(true);

                String invoiceToken = pdfService.generateInvoicePdf(
                                invoice.getId(), USER_A);

                assertThrows(
                                SecurityException.class,
                                () -> pdfService.downloadCreditNotePdf(
                                                invoiceToken));
        }

        @Test
        void creditNoteTokenCannotDownloadInvoicePdf()
                        throws Exception {

                CreditNote creditNote = createCreditNote();

                String creditNoteToken = pdfService.generateCreditNotePdf(
                                creditNote.getId(), USER_A);

                assertThrows(
                                SecurityException.class,
                                () -> pdfService.downloadInvoicePdf(
                                                creditNoteToken));
        }

}