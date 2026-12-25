package com.clinicpro.repo;

import com.clinicpro.domain.ToothStateHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ToothStateHistoryRepository extends JpaRepository<ToothStateHistory, Long> {
    /** Newest first: the identity id is monotonic, so id DESC is the change order. */
    List<ToothStateHistory> findByPatientIdOrderByIdDesc(Long patientId);
    List<ToothStateHistory> findByPatientIdAndToothFdiOrderByIdDesc(Long patientId, int toothFdi);
    long countByPatientId(Long patientId);
}
