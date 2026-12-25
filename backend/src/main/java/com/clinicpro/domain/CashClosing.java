package com.clinicpro.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * The daily cash closing (Item 6, architecture §2 `cash_closings`).
 *
 * The closing is a CONTROL, not a summary printout: the doctor counts the
 * physical cash and enters it; the row is created ONLY when the counted cash
 * equals the sum of the day's receipts EXACTLY (difference == 0). A mismatch
 * is rejected by the service (HTTP 400, no row) — this entity therefore only
 * ever exists with difference = 0, which the column documents.
 *
 * Immutable once created (no update/delete endpoint, no updated_at), and
 * closing a date locks it: no further payment may be issued for that date.
 */
@Entity
@Table(name = "cash_closings")
@Getter
@Setter
@NoArgsConstructor
public class CashClosing {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** The closed business day — one closing per date, ever. */
    @Column(name = "closing_date", nullable = false, unique = true)
    private LocalDate closingDate;

    /** The doctor who performed the closing (doctor-only act, enforced in the API). */
    @Column(name = "closed_by")
    private Long closedBy;

    @Column(name = "receipts_count", nullable = false)
    private int receiptsCount;

    /** Sum of amount_due over the day's receipts, integer DZD. */
    @Column(name = "total_due", nullable = false)
    private int totalDue;

    /** Sum of amount_paid over the day's receipts, integer DZD. */
    @Column(name = "total_paid", nullable = false)
    private int totalPaid;

    /** The physical cash the doctor counted — equal to totalPaid in every stored row. */
    @Column(name = "counted_paid", nullable = false)
    private int countedPaid;

    /** counted_paid - total_paid. Always 0 in a stored row (see class doc). */
    @Column(nullable = false)
    private int difference;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
