package com.clinicpro.repo;

import com.clinicpro.domain.Prescription;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface PrescriptionRepository extends JpaRepository<Prescription, Long> {

    /**
     * Full graph for DTO/print building (open-in-view is OFF): patient,
     * consultation and its visit are fetched in the same query.
     */
    @Query("select p from Prescription p "
            + "join fetch p.patient "
            + "join fetch p.consultation c "
            + "join fetch c.visit "
            + "where p.id = :id")
    Optional<Prescription> findByIdFull(@Param("id") Long id);

    @Query("select p from Prescription p "
            + "join fetch p.patient "
            + "join fetch p.consultation c "
            + "join fetch c.visit "
            + "where p.consultation.id = :consultationId "
            + "order by p.createdAt asc, p.id asc")
    List<Prescription> findByConsultationIdFull(@Param("consultationId") Long consultationId);

    @Query("select p from Prescription p "
            + "join fetch p.patient "
            + "join fetch p.consultation c "
            + "join fetch c.visit "
            + "where p.patient.id = :patientId "
            + "order by p.createdAt desc, p.id desc")
    List<Prescription> findByPatientIdFull(@Param("patientId") Long patientId);

    /** Item 7 reports: prescriptions written for visits whose visit_date falls in [from, to]. */
    @Query("SELECT COUNT(p) FROM Prescription p WHERE p.consultation.visit.visitDate BETWEEN :from AND :to")
    long countByVisitDateBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);
}
