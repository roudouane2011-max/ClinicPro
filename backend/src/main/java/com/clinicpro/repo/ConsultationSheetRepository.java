package com.clinicpro.repo;

import com.clinicpro.domain.ConsultationSheet;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ConsultationSheetRepository extends JpaRepository<ConsultationSheet, Long> {

    /** One consultation's filled entries with their values fetched (open-in-view is OFF). */
    @Query("SELECT DISTINCT e FROM ConsultationSheet e LEFT JOIN FETCH e.values "
            + "WHERE e.consultation.id = :consultationId ORDER BY e.id ASC")
    List<ConsultationSheet> findByConsultationIdWithValues(@Param("consultationId") Long consultationId);

    /** One entry with its values and its consultation fetched (open-in-view is OFF). */
    @Query("SELECT e FROM ConsultationSheet e LEFT JOIN FETCH e.values "
            + "JOIN FETCH e.consultation WHERE e.id = :id")
    Optional<ConsultationSheet> findByIdWithValues(@Param("id") Long id);

    boolean existsByConsultationIdAndSheetId(Long consultationId, Long sheetId);

    long countByConsultationId(Long consultationId);
}
