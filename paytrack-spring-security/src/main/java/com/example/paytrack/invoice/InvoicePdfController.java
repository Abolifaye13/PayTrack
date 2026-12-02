
package com.example.paytrack.invoice;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/invoices")
public class InvoicePdfController {

    private final InvoicePdfGenerationService invoicePdfService;

    public InvoicePdfController(
            InvoicePdfGenerationService invoicePdfService) {
        this.invoicePdfService = invoicePdfService;
    }

    @PostMapping("/{invoiceId}/generate-pdf")
    public ResponseEntity<Map<String, String>> generatePdf(
            @PathVariable Long invoiceId,
            Authentication authentication) throws Exception {

        String token = invoicePdfService.generateInvoicePdf(
                invoiceId,
                authentication.getName());

        String downloadUrl =
                "http://localhost:8080/api/invoices/pdf-download?token="
                        + token;

        return ResponseEntity.ok(
                Map.of(
                        "message", "Invoice PDF generated successfully",
                        "downloadUrl", downloadUrl
                )
        );
    }

    @GetMapping("/pdf-download")
    public ResponseEntity<byte[]> downloadPdf(
            @RequestParam String token) throws Exception {

        byte[] pdf = invoicePdfService.downloadInvoicePdf(token);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"invoice.pdf\"")
                .body(pdf);
    }
}
