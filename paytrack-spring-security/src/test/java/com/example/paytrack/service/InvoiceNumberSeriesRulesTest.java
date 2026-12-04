package com.example.paytrack.service;

import com.example.paytrack.entity.Organisation;
import com.example.paytrack.repository.OrganisationRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class InvoiceNumberSeriesRulesTest {

        @Autowired
        private InvoiceNumberSeriesService numberSeriesService;

        @Autowired
        private OrganisationRepository organisationRepository;

        @Autowired
        private PlatformTransactionManager transactionManager;

        private Long createOrganisation() {

                Organisation organisation = new Organisation();

                organisation.setName(
                                "Series-Rules-" + UUID.randomUUID());

                return organisationRepository
                                .saveAndFlush(organisation)
                                .getId();
        }

        private String allocateNumber(
                        Long organisationId,
                        LocalDate date) {

                TransactionTemplate transaction = new TransactionTemplate(transactionManager);

                return transaction.execute(status -> numberSeriesService.generateNextNumber(
                                organisationId, date));
        }

        @Test
        void financialYearResetsNumberSeries() {

                Long organisationId = createOrganisation();

                LocalDate march31 = LocalDate.of(2027, 3, 31);
                LocalDate april1 = LocalDate.of(2027, 4, 1);

                assertEquals(
                                "INV-2026-27-0001",
                                allocateNumber(organisationId, march31));

                assertEquals(
                                "INV-2026-27-0002",
                                allocateNumber(organisationId, march31));

                assertEquals(
                                "INV-2027-28-0001",
                                allocateNumber(organisationId, april1));

                assertEquals(
                                "INV-2027-28-0002",
                                allocateNumber(organisationId, april1));
        }

        @Test
        void organisationsHaveIndependentNumberSeries() {

                Long organisationA = createOrganisation();
                Long organisationB = createOrganisation();

                LocalDate date = LocalDate.of(2026, 12, 4);

                assertEquals(
                                "INV-2026-27-0001",
                                allocateNumber(organisationA, date));

                assertEquals(
                                "INV-2026-27-0002",
                                allocateNumber(organisationA, date));

                assertEquals(
                                "INV-2026-27-0001",
                                allocateNumber(organisationB, date));
        }

        @Test
        void rollbackDoesNotConsumeInvoiceNumber() {

                Long organisationId = createOrganisation();

                LocalDate date = LocalDate.of(2026, 12, 4);

                assertEquals(
                                "INV-2026-27-0001",
                                allocateNumber(organisationId, date));

                TransactionTemplate transaction = new TransactionTemplate(transactionManager);

                transaction.executeWithoutResult(status -> {

                        String number = numberSeriesService.generateNextNumber(
                                        organisationId, date);

                        assertEquals("INV-2026-27-0002", number);

                        status.setRollbackOnly();
                });

                assertEquals(
                                "INV-2026-27-0002",
                                allocateNumber(organisationId, date));

                assertEquals(
                                "INV-2026-27-0003",
                                allocateNumber(organisationId, date));
        }

        @Test
        void organisationCanUseCustomInvoicePrefix() {

                Organisation organisation = new Organisation();

                organisation.setName(
                                "Custom-Prefix-" + UUID.randomUUID());

                organisation.setInvoicePrefix("SALES");

                Long organisationId = organisationRepository
                                .saveAndFlush(organisation)
                                .getId();

                LocalDate date = LocalDate.of(2026, 12, 5);

                assertEquals(
                                "SALES-2026-27-0001",
                                allocateNumber(organisationId, date));

                assertEquals(
                                "SALES-2026-27-0002",
                                allocateNumber(organisationId, date));
        }

        @Test
        void customPrefixResetsInNewFinancialYear() {

                Organisation organisation = new Organisation();

                organisation.setName(
                                "Custom-FY-" + UUID.randomUUID());

                organisation.setInvoicePrefix("PT");

                Long organisationId = organisationRepository
                                .saveAndFlush(organisation)
                                .getId();

                assertEquals(
                                "PT-2026-27-0001",
                                allocateNumber(
                                                organisationId,
                                                LocalDate.of(2027, 3, 31)));

                assertEquals(
                                "PT-2026-27-0002",
                                allocateNumber(
                                                organisationId,
                                                LocalDate.of(2027, 3, 31)));

                assertEquals(
                                "PT-2027-28-0001",
                                allocateNumber(
                                                organisationId,
                                                LocalDate.of(2027, 4, 1)));
        }

        @Test
        void lowercasePrefixIsNormalized() {

                Organisation organisation = new Organisation();

                organisation.setName(
                                "Normalized-Prefix-" + UUID.randomUUID());

                organisation.setInvoicePrefix(" sales ");

                Long organisationId = organisationRepository
                                .saveAndFlush(organisation)
                                .getId();

                assertEquals("SALES",
                                organisation.getInvoicePrefix());

                assertEquals(
                                "SALES-2026-27-0001",
                                allocateNumber(
                                                organisationId,
                                                LocalDate.of(2026, 12, 5)));
        }

        @Test
        void invalidInvoicePrefixesAreRejected() {

                Organisation organisation = new Organisation();

                assertThrows(
                                IllegalArgumentException.class,
                                () -> organisation.setInvoicePrefix(""));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> organisation.setInvoicePrefix(null));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> organisation.setInvoicePrefix("INV@123"));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> organisation.setInvoicePrefix(
                                                "ABCDEFGHIJKLMNOPQRSTU"));
        }

        @Test
        void defaultPrefixRemainsInv() {

                Organisation organisation = new Organisation();

                organisation.setName(
                                "Default-Prefix-" + UUID.randomUUID());

                Long organisationId = organisationRepository
                                .saveAndFlush(organisation)
                                .getId();

                assertEquals(
                                "INV",
                                organisation.getInvoicePrefix());

                assertEquals(
                                "INV-2026-27-0001",
                                allocateNumber(
                                                organisationId,
                                                LocalDate.of(2026, 12, 5)));
        }

}