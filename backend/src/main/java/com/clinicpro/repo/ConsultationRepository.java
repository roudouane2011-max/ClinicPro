package com.clinicpro.repo;

import com.clinicpro.domain.Consultation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ConsultationRepository extends JpaRepository<Consultation, Long> {

    /** The one sheet of a visit (visit_id is unique). */
    Optional<Consultation> findByVisitId(Long visitId);

    boolean existsByVisitId(Long visitId);

    /** Sheets for a set of visits — the patient-history split (Item 4) reads diagnoses from here. */
    List<Consultation> findByVisitIdIn(Collection<Long> visitIds);

    long countByVisitId(Long visitId);

    /** Item 7 reports: sheets written for visits whose visit_date falls in [from, to]. */
    @Query("SELECT COUNT(c) FROM Consultation c WHERE c.visit.visitDate BETWEEN :from AND :to")
    long countByVisitDateBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);
}
