package com.clinicpro.repo;

import com.clinicpro.domain.ConsultationSheetValue;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConsultationSheetValueRepository extends JpaRepository<ConsultationSheetValue, Long> {

    long countByEntryId(Long entryId);
}
