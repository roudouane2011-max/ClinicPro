package com.clinicpro.repo;

import com.clinicpro.domain.SheetField;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SheetFieldRepository extends JpaRepository<SheetField, Long> {

    /** Field with its sheet fetched (open-in-view is OFF). */
    @Query("SELECT f FROM SheetField f JOIN FETCH f.sheet WHERE f.id = :id")
    Optional<SheetField> findByIdFull(@Param("id") Long id);

    /** One sheet's fields in display order. */
    List<SheetField> findBySheetIdOrderBySortAscIdAsc(Long sheetId);

    boolean existsBySheetIdAndFieldKey(Long sheetId, String fieldKey);

    long countBySheetId(Long sheetId);
}
