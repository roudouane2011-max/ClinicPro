package com.clinicpro.repo;

import com.clinicpro.domain.TreatmentStage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TreatmentStageRepository extends JpaRepository<TreatmentStage, Long> {

    List<TreatmentStage> findByPlanIdOrderBySeqAscIdAsc(Long planId);

    /** Stage with its plan and the plan's patient fetched (open-in-view is OFF). */
    @Query("SELECT s FROM TreatmentStage s JOIN FETCH s.plan pl JOIN FETCH pl.patient WHERE s.id = :id")
    Optional<TreatmentStage> findByIdFull(@Param("id") Long id);

    /** Highest seq already used in the plan (0 when the plan has no stages). */
    @Query("SELECT COALESCE(MAX(s.seq), 0) FROM TreatmentStage s WHERE s.plan.id = :planId")
    int findMaxSeq(@Param("planId") Long planId);

    /** Stages of the plan that are not yet in the given status (scalar count). */
    long countByPlanIdAndStatusNot(Long planId, TreatmentStage.StageStatus status);
}
