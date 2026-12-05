package com.example.paytrack.invoice;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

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

                String downloadUrl = ServletUriComponentsBuilder
                                .fromCurrentContextPath()
                                .path("/api/invoices/pdf-download")
                                .queryParam("token", token)
                                .toUriString();

                return ResponseEntity.ok(
                                Map.of(
                                                "message", "Invoice PDF generated successfully",
                                                "downloadUrl", downloadUrl));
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
                                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                                .body(pdf);
        }

        @PostMapping("/credit-notes/{creditNoteId}/generate-pdf")
        public ResponseEntity<Map<String, String>> generateCreditNotePdf(
                        @PathVariable Long creditNoteId,
                        Authentication authentication) throws Exception {

                String token = invoicePdfService.generateCreditNotePdf(
                                creditNoteId,
                                authentication.getName());

                String downloadUrl = ServletUriComponentsBuilder
                                .fromCurrentContextPath()
                                .path("/api/invoices/credit-notes/pdf-download")
                                .queryParam("token", token)
                                .toUriString();

                return ResponseEntity.ok(
                                Map.of(
                                                "message",
                                                "Credit note PDF generated successfully",
                                                "downloadUrl", downloadUrl));
        }

        @GetMapping("/credit-notes/pdf-download")
        public ResponseEntity<byte[]> downloadCreditNotePdf(
                        @RequestParam String token) throws Exception {

                byte[] pdf = invoicePdfService.downloadCreditNotePdf(token);

                return ResponseEntity.ok()
                                .contentType(MediaType.APPLICATION_PDF)
                                .header(
                                                HttpHeaders.CONTENT_DISPOSITION,
                                                "attachment; filename=\"credit-note.pdf\"")
                                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                                .body(pdf);
        }

        @ExceptionHandler(SecurityException.class)
        public ResponseEntity<Map<String, String>> handleSecurityException(
                        SecurityException exception) {

                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                                .body(Map.of(
                                                "error", "Invalid or expired download link"));
        }

        @ExceptionHandler(IllegalStateException.class)
        public ResponseEntity<Map<String, String>> handleIllegalState(
                        IllegalStateException exception) {

                return ResponseEntity.status(HttpStatus.CONFLICT)
                                .body(Map.of(
                                                "error", exception.getMessage()));
        }

        @ExceptionHandler(IllegalArgumentException.class)
        public ResponseEntity<Map<String, String>> handleInvalidArgument(
                        IllegalArgumentException exception) {

                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                .body(Map.of(
                                                "error", "Invalid request"));
        }
}