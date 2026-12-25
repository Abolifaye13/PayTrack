package com.example.paytrack.controller;

import com.example.paytrack.service.InvoicePrefixService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/organisations/invoice-prefix")
public class InvoicePrefixController {

    private final InvoicePrefixService invoicePrefixService;

    public InvoicePrefixController(
            InvoicePrefixService invoicePrefixService) {

        this.invoicePrefixService = invoicePrefixService;
    }

    public record PrefixRequest(String prefix) {
    }

    @GetMapping
    public ResponseEntity<?> getPrefix(
            Authentication authentication) {

        String prefix = invoicePrefixService.getPrefix(
                authentication.getName());

        return ResponseEntity.ok(
                Map.of("prefix", prefix));
    }

    @PutMapping
    public ResponseEntity<?> updatePrefix(
            @RequestBody PrefixRequest request,
            Authentication authentication) {

        String prefix = invoicePrefixService.updatePrefix(
                authentication.getName(),
                request.prefix());

        return ResponseEntity.ok(
                Map.of(
                        "message",
                        "Invoice prefix updated successfully",
                        "prefix",
                        prefix));
    }
}