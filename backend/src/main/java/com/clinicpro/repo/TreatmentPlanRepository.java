package com.clinicpro.repo;

import com.clinicpro.domain.TreatmentPlan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TreatmentPlanRepository extends JpaRepository<TreatmentPlan, Long> {

    List<TreatmentPlan> findByPatientIdOrderByIdAsc(Long patientId);

    /** Plan with its patient fetched (open-in-view is OFF). */
    @Query("SELECT p FROM TreatmentPlan p JOIN FETCH p.patient WHERE p.id = :id")
    Optional<TreatmentPlan> findByIdFull(@Param("id") Long id);
}
