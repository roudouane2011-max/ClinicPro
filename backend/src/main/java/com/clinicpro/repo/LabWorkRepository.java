package com.clinicpro.repo;

import com.clinicpro.domain.LabWork;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface LabWorkRepository extends JpaRepository<LabWork, Long> {

    /** Work with patient + plan + stage fetched (open-in-view is OFF). */
    @Query("SELECT w FROM LabWork w JOIN FETCH w.patient "
            + "LEFT JOIN FETCH w.plan LEFT JOIN FETCH w.stage WHERE w.id = :id")
    Optional<LabWork> findByIdFull(@Param("id") Long id);

    /** Every work, newest first (sent date desc, then id desc). */
    @Query("SELECT w FROM LabWork w JOIN FETCH w.patient "
            + "LEFT JOIN FETCH w.plan LEFT JOIN FETCH w.stage "
            + "ORDER BY w.sentDate DESC, w.id DESC")
    List<LabWork> findAllFull();

    /** One patient's works, newest first (sent date desc, then id desc). */
    @Query("SELECT w FROM LabWork w JOIN FETCH w.patient "
            + "LEFT JOIN FETCH w.plan LEFT JOIN FETCH w.stage "
            + "WHERE w.patient.id = :patientId ORDER BY w.sentDate DESC, w.id DESC")
    List<LabWork> findByPatientIdFull(@Param("patientId") Long patientId);
}
