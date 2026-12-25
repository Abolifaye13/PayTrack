package com.example.paytrack.controller;

import com.example.paytrack.entity.Organisation;
import com.example.paytrack.entity.customer.Customer;
import com.example.paytrack.entity.invoice.Invoice;
import com.example.paytrack.entity.invoice.InvoiceLine;
import com.example.paytrack.invoice.InvoicePdfGenerationService;
import com.example.paytrack.repository.OrganisationRepository;
import com.example.paytrack.repository.customer.CustomerRepository;
import com.example.paytrack.repository.InvoiceRepository;
import com.example.paytrack.service.InvoiceService;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.io.TempDir;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.net.URI;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

@SpringBootTest
@AutoConfigureMockMvc
class InvoiceApiAcceptanceTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InvoiceService invoiceService;

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private OrganisationRepository organisationRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private InvoicePdfGenerationService pdfService;

    @TempDir
    Path temporaryDirectory;

    private static final String USER_A =
            "adminA@paytrack.com";

    private static final String USER_B =
            "adminB@paytrack.com";

    private String originalStorageDirectory;
    private Long originalExpirySeconds;

    @BeforeEach
    void configureStorage() {

        originalStorageDirectory =
                (String) ReflectionTestUtils.getField(
                        pdfService, "storageDirectory");

        originalExpirySeconds =
                (Long) ReflectionTestUtils.getField(
                        pdfService, "expirySeconds");

        ReflectionTestUtils.setField(
                pdfService,
                "storageDirectory",
                temporaryDirectory.toString());

        ReflectionTestUtils.setField(
                pdfService,
                "expirySeconds",
                900L);
    }

    @AfterEach
    void restoreStorage() {

        ReflectionTestUtils.setField(
                pdfService,
                "storageDirectory",
                originalStorageDirectory);

        ReflectionTestUtils.setField(
                pdfService,
                "expirySeconds",
                originalExpirySeconds);
    }

    private Invoice createIssuedInvoice() {

        Organisation organisation =
                organisationRepository.findById(1L)
                        .orElseThrow();

        Customer customer = new Customer();
        customer.setName("Acceptance Test Customer");
        customer.setEmail("acceptance-" + System.nanoTime() + "@test.com");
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

        return invoiceService.issueInvoice(draft.getId());
    }

    private String generateInvoiceDownloadUrl(Long invoiceId)
            throws Exception {

        String response = mockMvc.perform(
                post("/api/invoices/{id}/generate-pdf", invoiceId).with(csrf())
                        .with(user(USER_A).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.downloadUrl").exists())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return JsonPath.read(response, "$.downloadUrl");
    }

    private String extractToken(String downloadUrl) {

        String query = URI.create(downloadUrl).getQuery();

        assertNotNull(query);
        assertTrue(query.startsWith("token="));

        return query.substring("token=".length());
    }

    // Test 1: Issued invoice cannot be edited.

    @Test
    void issuedInvoiceCannotBeEditedThroughApi()
            throws Exception {

        Invoice invoice = createIssuedInvoice();

        String originalNumber = invoice.getInvoiceNumber();

        BigDecimal originalTotal = invoice.getTotalAmount();

        String requestBody = """
                {
                    "invoice": {
                        "currency": "INR",
                        "supplierState": "Maharashtra",
                        "customerState": "Maharashtra",
                        "retentionPercentage": 0
                    },
                    "lines": [
                        {
                            "quantity": 1,
                            "unitPrice": 5000,
                            "discount": 0,
                            "gstRate": 18,
                            "currency": "INR"
                        }
                    ]
                }
                """;

        mockMvc.perform(
                put("/api/invoices/{id}", invoice.getId()).with(csrf())
                        .with(user(USER_A).roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isConflict());

        Invoice persistedInvoice =
                invoiceRepository.findById(invoice.getId())
                        .orElseThrow();

        assertEquals(
                originalNumber,
                persistedInvoice.getInvoiceNumber());

        assertEquals(
                0,
                originalTotal.compareTo(
                        persistedInvoice.getTotalAmount()));

        assertEquals(
                "ISSUED",
                persistedInvoice.getStatus());
    }

    // Test 2: Credit note contains linked invoice ID.

    @Test
    void creditNoteCreatedThroughApiLinksOriginalInvoice()
            throws Exception {

        Invoice invoice = createIssuedInvoice();

        String requestBody = """
                {
                    "amount": 200.00,
                    "currency": "INR",
                    "reason": "Correction of excess billing"
                }
                """;

        mockMvc.perform(
                post("/api/invoices/{id}/credit-notes",
                        invoice.getId()).with(csrf())
                        .with(user(USER_A).roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.creditNoteNumber").exists())
                .andExpect(jsonPath("$.invoiceId")
                        .value(invoice.getId()))
                .andExpect(jsonPath("$.amount").value(200.00))
                .andExpect(jsonPath("$.status").value("ISSUED"));
    }

    // Test 3: Valid signed link downloads invoice PDF.

    @Test
    void validSignedInvoiceLinkDownloadsPdf()
            throws Exception {

        Invoice invoice = createIssuedInvoice();

        String token = extractToken(
                generateInvoiceDownloadUrl(invoice.getId()));

        byte[] pdf = mockMvc.perform(
                get("/api/invoices/pdf-download")
                        .param("token", token))
                .andExpect(status().isOk())
                .andExpect(content().contentType(
                        MediaType.APPLICATION_PDF))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        assertTrue(pdf.length > 5);

        assertEquals(
                "%PDF-",
                new String(pdf, 0, 5,
                        java.nio.charset.StandardCharsets.US_ASCII));
    }

    // Test 4: Modified signed link is refused.

    @Test
    void modifiedInvoiceLinkReturnsForbidden()
            throws Exception {

        Invoice invoice = createIssuedInvoice();

        String token = extractToken(
                generateInvoiceDownloadUrl(invoice.getId()));

        int index = token.indexOf('.') + 1;

        char replacement =
                token.charAt(index) == 'A' ? 'B' : 'A';

        String modifiedToken =
                token.substring(0, index)
                        + replacement
                        + token.substring(index + 1);

        mockMvc.perform(
                get("/api/invoices/pdf-download")
                        .param("token", modifiedToken))
                .andExpect(status().isForbidden());
    }

    // Test 5: Expired signed link is refused.

    @Test
    void expiredInvoiceLinkReturnsForbidden()
            throws Exception {

        ReflectionTestUtils.setField(
                pdfService, "expirySeconds", -1L);

        Invoice invoice = createIssuedInvoice();

        String token = extractToken(
                generateInvoiceDownloadUrl(invoice.getId()));

        mockMvc.perform(
                get("/api/invoices/pdf-download")
                        .param("token", token))
                .andExpect(status().isForbidden());
    }

    // Test 6: Cross-organisation PDF access is rejected.

    @Test
    void anotherOrganisationCannotGenerateInvoicePdf()
            throws Exception {

        Invoice invoice = createIssuedInvoice();

        mockMvc.perform(
                post("/api/invoices/{id}/generate-pdf",
                        invoice.getId()).with(csrf())
                        .with(user(USER_B).roles("ADMIN")))
                .andExpect(status().isNotFound());
    }

    // Test 7: Generate and download credit note PDF.

    @Test
    void creditNotePdfCanBeDownloadedThroughApi()
            throws Exception {

        Invoice invoice = createIssuedInvoice();

        String requestBody = """
                {
                    "amount": 200.00,
                    "currency": "INR",
                    "reason": "Correction of excess billing"
                }
                """;

        String creditResponse = mockMvc.perform(
                post("/api/invoices/{id}/credit-notes",
                        invoice.getId()).with(csrf())
                        .with(user(USER_A).roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        Number creditNoteId =
                JsonPath.read(creditResponse, "$.id");

        String pdfResponse = mockMvc.perform(
                post("/api/invoices/credit-notes/{id}/generate-pdf",
                        creditNoteId.longValue()).with(csrf())
                        .with(user(USER_A).roles("ADMIN")))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String downloadUrl =
                JsonPath.read(pdfResponse, "$.downloadUrl");

        String token = extractToken(downloadUrl);

        byte[] pdf = mockMvc.perform(
                get("/api/invoices/credit-notes/pdf-download")
                        .param("token", token))
                .andExpect(status().isOk())
                .andExpect(content().contentType(
                        MediaType.APPLICATION_PDF))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        assertTrue(pdf.length > 5);

        assertEquals(
                "%PDF-",
                new String(pdf, 0, 5,
                        java.nio.charset.StandardCharsets.US_ASCII));
    }
}