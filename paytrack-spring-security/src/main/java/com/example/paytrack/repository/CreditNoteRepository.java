package com.example.paytrack.repository;

import com.example.paytrack.entity.invoice.CreditNote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CreditNoteRepository extends JpaRepository<CreditNote, Long> {

    List<CreditNote> findAllByOrganisation_Id(Long organisationId);

    Optional<CreditNote> findByIdAndOrganisation_Id(
            Long creditNoteId,
            Long organisationId
    );

    List<CreditNote> findAllByInvoice_IdAndOrganisation_Id(
            Long invoiceId,
            Long organisationId
    );
}