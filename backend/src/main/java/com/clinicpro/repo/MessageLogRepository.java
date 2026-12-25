package com.clinicpro.repo;

import com.clinicpro.domain.MessageLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface MessageLogRepository extends JpaRepository<MessageLog, Long> {

    /** Newest first, patient fetched (open-in-view is off — DTOs are built from this). */
    @Query("SELECT m FROM MessageLog m LEFT JOIN FETCH m.patient ORDER BY m.id DESC")
    List<MessageLog> findAllWithPatientOrderByIdDesc();

    /** One row with its patient AND its visit (and the visit's patient) — the resend path (Item C3). */
    @Query("SELECT m FROM MessageLog m LEFT JOIN FETCH m.patient "
            + "LEFT JOIN FETCH m.visit v LEFT JOIN FETCH v.patient WHERE m.id = :id")
    Optional<MessageLog> findByIdWithPatientAndVisit(@Param("id") Long id);

    /* ---------- Item C3: reminder dedupe / retry cap, delay dedupe ---------- */

    /** A reminder that already reached this visit: never remind twice. */
    boolean existsByVisitIdAndKindAndStatus(Long visitId, MessageLog.Kind kind, MessageLog.Status status);

    /** Reminder attempts on one channel of the chain (see ReminderService for the counting rule). */
    long countByVisitIdAndKindAndChannel(Long visitId, MessageLog.Kind kind, MessageLog.Channel channel);

    /** All reminder rows of a visit (the no-channel fallback counting rule). */
    long countByVisitIdAndKind(Long visitId, MessageLog.Kind kind);

    /** A delay notice already sent to this visit inside the dedupe window. */
    boolean existsByVisitIdAndKindAndCreatedAtAfter(Long visitId, MessageLog.Kind kind, LocalDateTime after);
}
