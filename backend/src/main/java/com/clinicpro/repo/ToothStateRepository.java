package com.clinicpro.repo;

import com.clinicpro.domain.ToothState;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ToothStateRepository extends JpaRepository<ToothState, Long> {
    Optional<ToothState> findByPatientIdAndToothFdi(Long patientId, int toothFdi);
    List<ToothState> findByPatientIdOrderByToothFdiAsc(Long patientId);
    long countByPatientId(Long patientId);
}
