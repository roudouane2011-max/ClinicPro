package com.clinicpro.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * One cash receipt (Item 6, spec §2 Core-5 «Caisse», architecture §2
 * `payments`). Amounts are INTEGER dinars — no fractions anywhere, so the
 * daily closing matches the sum of receipts with integer arithmetic only.
 *
 * IMMUTABILITY: a payment row is NEVER edited and NEVER deleted once issued
 * (there is deliberately no update/delete endpoint and no updated_at). A
 * correction is a new receipt; the till history is append-only, exactly like
 * the access log.
 *
 * receipt_no is the running integer WITHIN its calendar year
 * (`receipt_year` is stored alongside purely so the per-year sequence can be
 * unique at the database level too). The number is generated inside
 * CashRegisterService's synchronized create method (max of the year + 1):
 * controllers are not transactional in this codebase (REQUIRES_NEW audit +
 * single-file SQLite), so the service method is the serialisation point.
 *
 * The patient's balance is NEVER stored: it is always computed as
 * SUM(amount_due) - SUM(amount_paid) over this table.
 */
@Entity
@Table(name = "payments",
        uniqueConstraints = @UniqueConstraint(name = "uk_payments_receipt_year_no",
                columnNames = {"receipt_year", "receipt_no"}))
@Getter
@Setter
@NoArgsConstructor
public class Payment {

    /** Phase 1: cash only (architecture §2). Card/cheque are NOT invented here. */
    public enum PaymentMethod {
        CASH
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Running receipt number within {@link #receiptYear} (1-based). */
    @Column(name = "receipt_no", nullable = false)
    private int receiptNo;

    /** Calendar year the receipt number belongs to (bookkeeping for the per-year sequence). */
    @Column(name = "receipt_year", nullable = false)
    private int receiptYear;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private Patient patient;

    /** The visit this payment settles (nullable: a payment can settle old debt with no visit). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "visit_id")
    private Visit visit;

    /**
     * Dental link (Phase 2, Item D2, ADDITIVE): the treatment stage this
     * receipt belongs to. Set on exactly two kinds of rows — the due row
     * issued when a stage is billed (amount_paid = 0) and any later
     * installment the desk attributes to that stage. Null for every ordinary
     * Phase-1 payment; the patient's balance computation does not read it.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "treatment_stage_id")
    private TreatmentStage treatmentStage;

    /** Amount owed recorded by this receipt, integer DZD (>= 0). */
    @Column(name = "amount_due", nullable = false)
    private int amountDue;

    /** Amount actually handed over with this receipt, integer DZD (>= 0). */
    @Column(name = "amount_paid", nullable = false)
    private int amountPaid;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private PaymentMethod method = PaymentMethod.CASH;

    /** Follow-up visit (contrôle) with no fee: amount_due must be 0 (enforced in the service). */
    @Column(name = "is_free_controle", nullable = false)
    private boolean freeControle;

    /** The user (reception or doctor) who took the money. */
    @Column(name = "received_by")
    private Long receivedBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
