package com.clinicpro.repo;

import com.clinicpro.domain.SpecialtySheet;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SpecialtySheetRepository extends JpaRepository<SpecialtySheet, Long> {

    /** Every sheet with its fields fetched (open-in-view is OFF), in display order. */
    @Query("SELECT DISTINCT s FROM SpecialtySheet s LEFT JOIN FETCH s.fields "
            + "ORDER BY s.sort ASC, s.id ASC")
    List<SpecialtySheet> findAllWithFields();

    /** One sheet with its fields fetched (open-in-view is OFF). */
    @Query("SELECT s FROM SpecialtySheet s LEFT JOIN FETCH s.fields WHERE s.id = :id")
    Optional<SpecialtySheet> findByIdWithFields(@Param("id") Long id);

    boolean existsByCode(String code);

    Optional<SpecialtySheet> findByCode(String code);
}
