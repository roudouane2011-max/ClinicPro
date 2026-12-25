package com.clinicpro.repo;

import com.clinicpro.domain.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    /** Highest receipt number already handed out in that calendar year (0 when none). */
    @Query("SELECT COALESCE(MAX(p.receiptNo), 0) FROM Payment p WHERE p.receiptYear = :year")
    int findMaxReceiptNo(@Param("year") int year);

    /* ---------- Patient balance: ALWAYS computed, never stored ---------- */

    @Query("SELECT COALESCE(SUM(p.amountDue), 0) FROM Payment p WHERE p.patient.id = :patientId")
    long sumDueByPatient(@Param("patientId") Long patientId);

    @Query("SELECT COALESCE(SUM(p.amountPaid), 0) FROM Payment p WHERE p.patient.id = :patientId")
    long sumPaidByPatient(@Param("patientId") Long patientId);

    /**
     * Sums over the patient's receipts up to and including one receipt (ids are
     * issued in creation order), i.e. the balance movement AS OF that receipt —
     * what the printed receipt shows as «remaining balance after this payment».
     */
    @Query("SELECT COALESCE(SUM(p.amountDue), 0) FROM Payment p "
            + "WHERE p.patient.id = :patientId AND p.id <= :paymentId")
    long sumDueByPatientUpTo(@Param("patientId") Long patientId, @Param("paymentId") Long paymentId);

    @Query("SELECT COALESCE(SUM(p.amountPaid), 0) FROM Payment p "
            + "WHERE p.patient.id = :patientId AND p.id <= :paymentId")
    long sumPaidByPatientUpTo(@Param("patientId") Long patientId, @Param("paymentId") Long paymentId);

    /* ---------- Lists (patient + visit fetched: open-in-view is OFF) ---------- */

    @Query("SELECT p FROM Payment p JOIN FETCH p.patient LEFT JOIN FETCH p.visit "
            + "WHERE p.id = :id")
    Optional<Payment> findByIdFull(@Param("id") Long id);

    @Query("SELECT p FROM Payment p JOIN FETCH p.patient LEFT JOIN FETCH p.visit "
            + "WHERE p.patient.id = :patientId ORDER BY p.id ASC")
    List<Payment> findByPatientIdFull(@Param("patientId") Long patientId);

    @Query("SELECT p FROM Payment p JOIN FETCH p.patient LEFT JOIN FETCH p.visit "
            + "WHERE p.createdAt >= :from AND p.createdAt < :to ORDER BY p.id ASC")
    List<Payment> findByDayFull(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /* ---------- Day totals for the closing control (exact integer sums) ---------- */

    /**
     * Day aggregates over one business day [from, to) as three separate scalar
     * queries. SUM over INTEGER columns — the closing compares these figures to
     * the counted cash with zero tolerance. (A single multi-column Object[]
     * query collapsed the row to length 1 through Spring Data — live-proven —
     * so the aggregates are deliberately separate scalars.)
     */
    @Query("SELECT COUNT(p) FROM Payment p WHERE p.createdAt >= :from AND p.createdAt < :to")
    long countForDay(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("SELECT COALESCE(SUM(p.amountDue), 0) FROM Payment p WHERE p.createdAt >= :from AND p.createdAt < :to")
    long sumDueForDay(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("SELECT COALESCE(SUM(p.amountPaid), 0) FROM Payment p WHERE p.createdAt >= :from AND p.createdAt < :to")
    long sumPaidForDay(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /* ---------- Item D2: per-stage collected amount (derived payment state) ---------- */

    /**
     * What was actually collected FOR one treatment stage: SUM(amount_paid)
     * over every receipt attributed to it (the billing due row contributes 0).
     * One scalar per stage — the multi-column aggregate collapse lesson of
     * Item 6 applies here too, so plan totals loop over stages instead.
     */
    @Query("SELECT COALESCE(SUM(p.amountPaid), 0) FROM Payment p WHERE p.treatmentStage.id = :stageId")
    long sumPaidByTreatmentStage(@Param("stageId") Long stageId);

    /* ---------- Item 7 reports: ALL-TIME totals (current outstanding balance) ---------- */

    @Query("SELECT COALESCE(SUM(p.amountDue), 0) FROM Payment p")
    long sumDueAll();

    @Query("SELECT COALESCE(SUM(p.amountPaid), 0) FROM Payment p")
    long sumPaidAll();
}
