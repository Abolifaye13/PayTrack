package com.example.paytrack.entity;

import jakarta.persistence.*;

import java.util.Locale;

@Entity
@Table(name = "organisations")
public class Organisation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    @Column(name = "invoice_prefix",
            nullable = false,
            length = 20)
    private String invoicePrefix = "INV";

    public Organisation() {
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getInvoicePrefix() {
        return invoicePrefix;
    }

    public void setInvoicePrefix(String invoicePrefix) {

        if (invoicePrefix == null) {
            throw new IllegalArgumentException(
                    "Invoice prefix is required");
        }

        String normalizedPrefix = invoicePrefix
                .trim()
                .toUpperCase(Locale.ROOT);

        if (!normalizedPrefix.matches("[A-Z0-9]{1,20}")) {

            throw new IllegalArgumentException(
                    "Invoice prefix must contain 1 to 20 letters or digits");
        }

        this.invoicePrefix = normalizedPrefix;
    }
}