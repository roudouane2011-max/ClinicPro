package com.clinicpro.repo;

import com.clinicpro.domain.DentalProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DentalProfileRepository extends JpaRepository<DentalProfile, Long> {
    Optional<DentalProfile> findByPatientId(Long patientId);
}
