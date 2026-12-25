package com.clinicpro.repo;

import com.clinicpro.domain.Attachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AttachmentRepository extends JpaRepository<Attachment, Long> {

    /** Metadata list of one patient's file, newest first. */
    List<Attachment> findByPatientIdOrderByIdDesc(Long patientId);

    /* ---------- Item D4: plan photos (before/after per treatment case) ---------- */

    /**
     * One kind of one plan's photos, oldest first (the before/after columns
     * read chronologically). The patient is fetched with each row — the DTO
     * needs its id and open-in-view is OFF.
     */
    @Query("SELECT a FROM Attachment a JOIN FETCH a.patient "
            + "WHERE a.plan.id = :planId AND a.photoKind = :kind "
            + "ORDER BY a.createdAt ASC, a.id ASC")
    List<Attachment> findPlanPhotosByKind(@Param("planId") Long planId,
                                          @Param("kind") Attachment.PhotoKind kind);

    /** A photo scoped to its plan: an id from another plan must NOT resolve. */
    @Query("SELECT a FROM Attachment a JOIN FETCH a.patient "
            + "WHERE a.id = :id AND a.plan.id = :planId")
    Optional<Attachment> findByIdAndPlanId(@Param("id") Long id, @Param("planId") Long planId);
}
