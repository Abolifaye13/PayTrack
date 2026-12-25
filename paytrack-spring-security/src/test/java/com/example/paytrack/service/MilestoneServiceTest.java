package com.example.paytrack.service;

import com.example.paytrack.entity.Organisation;
import com.example.paytrack.entity.customer.Customer;
import com.example.paytrack.entity.invoice.Invoice;
import com.example.paytrack.entity.invoice.InvoiceLine;
import com.example.paytrack.entity.milestone.JobMilestone;
import com.example.paytrack.repository.InvoiceRepository;
import com.example.paytrack.repository.OrganisationRepository;
import com.example.paytrack.repository.customer.CustomerRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class MilestoneServiceTest {

    @Autowired
    private MilestoneService milestoneService;

    @Autowired
    private InvoiceService invoiceService;

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private OrganisationRepository organisationRepository;

    @Autowired
    private CustomerRepository customerRepository;

    private Organisation createOrganisation() {

        Organisation organisation = new Organisation();

        organisation.setName(
                "Milestone-Test-" + UUID.randomUUID());

        return organisationRepository.saveAndFlush(organisation);
    }

    private JobMilestone createMilestone(
            Organisation organisation) {

        JobMilestone milestone = new JobMilestone();

        milestone.setJobName("Installation Project");
        milestone.setDescription("Complete installation work");

        return milestoneService.createMilestone(
                milestone, organisation);
    }

    private Invoice createIssuedInvoice(
            Organisation organisation,
            JobMilestone milestone) {

        Customer customer = new Customer();
        customer.setName("Milestone Test Customer");
        customer.setEmail("milestone-" + UUID.randomUUID() + "@test.com");
        customer.setOrganisation(organisation);
        customer = customerRepository.saveAndFlush(customer);

        Invoice invoice = new Invoice();

        invoice.setOrganisation(organisation);
        invoice.setCustomer(customer);
        invoice.setCurrency("INR");
        invoice.setSupplierState("Maharashtra");
        invoice.setCustomerState("Maharashtra");
        invoice.setRetentionPercentage(new BigDecimal("10"));
        invoice.setMilestone(milestone);

        InvoiceLine line = new InvoiceLine();

        line.setQuantity(BigDecimal.ONE);
        line.setUnitPrice(new BigDecimal("10000"));
        line.setDiscount(BigDecimal.ZERO);
        line.setGstRate(BigDecimal.ZERO);
        line.setCurrency("INR");

        Invoice draft = invoiceService.createDraft(
                invoice, List.of(line));

        return invoiceService.issueInvoice(draft.getId());
    }

    private Invoice reloadInvoice(Long invoiceId) {

        return invoiceRepository.findById(invoiceId)
                .orElseThrow();
    }

    private void assertAmount(
            String expected, BigDecimal actual) {

        assertEquals(
                0,
                new BigDecimal(expected).compareTo(actual));
    }

    @Test
    void newMilestoneHasPendingStatus() {

        Organisation organisation = createOrganisation();

        JobMilestone milestone =
                createMilestone(organisation);

        assertNotNull(milestone.getId());

        assertEquals("PENDING", milestone.getStatus());

        assertNull(milestone.getCompletedAt());
    }

    @Test
    void retentionIsHeldUntilMilestoneCompletion() {

        Organisation organisation = createOrganisation();

        JobMilestone milestone =
                createMilestone(organisation);

        Invoice invoice =
                createIssuedInvoice(organisation, milestone);

        assertAmount("1000", invoice.getRetainedAmount());

        assertAmount("0", invoice.getReleasedAmount());

        assertAmount("1000", invoice.getRemainingHeldAmount());

        assertAmount("9000", invoice.getTotalAmount());
    }

    @Test
    void completingMilestoneReleasesRetention() {

        Organisation organisation = createOrganisation();

        JobMilestone milestone =
                createMilestone(organisation);

        Invoice invoice =
                createIssuedInvoice(organisation, milestone);

        JobMilestone completed =
                milestoneService.completeMilestone(
                        milestone.getId(),
                        organisation.getId());

        assertEquals("COMPLETED", completed.getStatus());

        assertNotNull(completed.getCompletedAt());

        Invoice updated = reloadInvoice(invoice.getId());

        assertAmount("1000", updated.getReleasedAmount());

        assertAmount("0", updated.getRemainingHeldAmount());

        assertAmount("1000", updated.getRetainedAmount());

        assertAmount("9000", updated.getTotalAmount());

        assertEquals(
                invoice.getInvoiceNumber(),
                updated.getInvoiceNumber());

        assertEquals("ISSUED", updated.getStatus());
    }

    @Test
    void repeatedCompletionDoesNotReleaseRetentionTwice() {

        Organisation organisation = createOrganisation();

        JobMilestone milestone =
                createMilestone(organisation);

        Invoice invoice =
                createIssuedInvoice(organisation, milestone);

        milestoneService.completeMilestone(
                milestone.getId(),
                organisation.getId());

        milestoneService.completeMilestone(
                milestone.getId(),
                organisation.getId());

        Invoice updated = reloadInvoice(invoice.getId());

        assertAmount("1000", updated.getReleasedAmount());

        assertAmount("0", updated.getRemainingHeldAmount());
    }

    @Test
    void anotherOrganisationCannotCompleteMilestone() {

        Organisation organisationA = createOrganisation();

        Organisation organisationB = createOrganisation();

        JobMilestone milestone =
                createMilestone(organisationA);

        Invoice invoice =
                createIssuedInvoice(organisationA, milestone);

        assertThrows(
                IllegalArgumentException.class,
                () -> milestoneService.completeMilestone(
                        milestone.getId(),
                        organisationB.getId()));

        Invoice updated = reloadInvoice(invoice.getId());

        assertAmount("0", updated.getReleasedAmount());

        assertAmount("1000", updated.getRemainingHeldAmount());
    }
}