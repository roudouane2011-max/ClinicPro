package com.clinicpro.repo;

import com.clinicpro.domain.Visit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface VisitRepository extends JpaRepository<Visit, Long> {

    /**
     * Single visit with its patient initialized. Required by the transition
     * endpoints: the plain findById leaves `patient` an uninitialized lazy
     * proxy, and with open-in-view off the DTO mapping would fail with
     * LazyInitializationException once the repository transaction closes.
     */
    @Query("SELECT v FROM Visit v JOIN FETCH v.patient WHERE v.id = :id")
    java.util.Optional<Visit> findByIdWithPatient(@Param("id") Long id);

    /** All visits of one day, patient eagerly fetched (the day list renders patient data). */
    @Query("SELECT v FROM Visit v JOIN FETCH v.patient WHERE v.visitDate = :date")
    List<Visit> findByVisitDateWithPatient(@Param("date") LocalDate date);

    @Query("SELECT v FROM Visit v JOIN FETCH v.patient WHERE v.visitDate = :date AND v.status = :status")
    List<Visit> findByVisitDateAndStatusWithPatient(@Param("date") LocalDate date,
                                                    @Param("status") Visit.VisitStatus status);

    /** Highest queue number already handed out on that day (0 when the queue is empty). */
    @Query("SELECT COALESCE(MAX(v.queueNo), 0) FROM Visit v WHERE v.visitDate = :date")
    int findMaxQueueNo(@Param("date") LocalDate date);

    /** One patient's visit history, newest first (Item 4 patient-detail section). */
    List<Visit> findByPatientIdOrderByVisitDateDescIdDesc(Long patientId);

    /** Per-day, per-status count — the no-show report of Item 7 builds on this query. */
    long countByVisitDateAndStatus(LocalDate visitDate, Visit.VisitStatus status);

    long countByVisitDate(LocalDate visitDate);

    /* ---------- Item 7 reports: period aggregates (separate scalars only) ---------- */

    long countByVisitDateBetween(LocalDate from, LocalDate to);

    long countByVisitDateBetweenAndStatus(LocalDate from, LocalDate to, Visit.VisitStatus status);

    long countByVisitDateBetweenAndType(LocalDate from, LocalDate to, Visit.VisitType type);

    long countByVisitDateBetweenAndTypeAndStatus(LocalDate from, LocalDate to,
                                                 Visit.VisitType type, Visit.VisitStatus status);

    /** No-show-rate denominator (Item 7): appointments that were expected and resolved / in flow. */
    long countByVisitDateBetweenAndTypeAndStatusIn(LocalDate from, LocalDate to,
                                                   Visit.VisitType type,
                                                   java.util.Collection<Visit.VisitStatus> statuses);

    /** Item C1 anti-abuse: one patient's still-active public bookings on one day. */
    long countByPatientIdAndVisitDateAndBookingSourceAndStatusIn(
            Long patientId, LocalDate visitDate, Visit.BookingSource bookingSource,
            java.util.Collection<Visit.VisitStatus> statuses);

    /** Item C3 reminder job: tomorrow's still-BOOKED appointments, patient fetched. */
    @Query("SELECT v FROM Visit v JOIN FETCH v.patient WHERE v.visitDate = :date "
            + "AND v.type = :type AND v.status = :status")
    List<Visit> findByVisitDateAndTypeAndStatusWithPatient(@Param("date") LocalDate date,
                                                           @Param("type") Visit.VisitType type,
                                                           @Param("status") Visit.VisitStatus status);

    /** Item C3 delay notice: one day's visits in any of the given statuses, patient fetched. */
    @Query("SELECT v FROM Visit v JOIN FETCH v.patient WHERE v.visitDate = :date "
            + "AND v.status IN :statuses")
    List<Visit> findByVisitDateAndStatusInWithPatient(@Param("date") LocalDate date,
                                                      @Param("statuses")
                                                      java.util.Collection<Visit.VisitStatus> statuses);
}
