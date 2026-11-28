
package com.example.paytrack.entity.invoice;

import com.example.paytrack.entity.Organisation;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "recurring_invoice_templates")
public class RecurringInvoiceTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "template_name", nullable = false, length = 150)
    private String templateName;

    @Column(name = "issue_day", nullable = false)
    private Integer issueDay;

    @Column(nullable = false)
    private Boolean active = true;

    @Column(name = "retention_percentage", nullable = false,
            precision = 5, scale = 2)
    private BigDecimal retentionPercentage;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "supplier_state", length = 100)
    private String supplierState;

    @Column(name = "customer_state", length = 100)
    private String customerState;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organisation_id", nullable = false)
    private Organisation organisation;

    @OneToMany(mappedBy = "template",
            cascade = CascadeType.ALL,
            orphanRemoval = true)
    private List<RecurringInvoiceTemplateLine> lines = new ArrayList<>();

    public RecurringInvoiceTemplate() {
    }

    public Long getId() {
        return id;
    }

    public String getTemplateName() {
        return templateName;
    }

    public void setTemplateName(String templateName) {
        this.templateName = templateName;
    }

    public Integer getIssueDay() {
        return issueDay;
    }

    public void setIssueDay(Integer issueDay) {
        this.issueDay = issueDay;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }

    public BigDecimal getRetentionPercentage() {
        return retentionPercentage;
    }

    public void setRetentionPercentage(BigDecimal retentionPercentage) {
        this.retentionPercentage = retentionPercentage;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public String getSupplierState() {
        return supplierState;
    }

    public void setSupplierState(String supplierState) {
        this.supplierState = supplierState;
    }

    public String getCustomerState() {
        return customerState;
    }

    public void setCustomerState(String customerState) {
        this.customerState = customerState;
    }

    public Organisation getOrganisation() {
        return organisation;
    }

    public void setOrganisation(Organisation organisation) {
        this.organisation = organisation;
    }

    public List<RecurringInvoiceTemplateLine> getLines() {
        return lines;
    }

    public void setLines(List<RecurringInvoiceTemplateLine> lines) {
        this.lines = lines;
    }
}
