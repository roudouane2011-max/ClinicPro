package com.clinicpro.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * One stage of a {@link TreatmentPlan} (Phase 2, Item D2): a titled piece of
 * work with an integer-DZD price. The WORK status is stored here
 * (PLANNED -> DONE -> BILLED); the PAYMENT status is NOT stored — it is
 * derived from the payments carrying this stage's id (see DentalPlanService):
 * the billing due row plus every attributed installment.
 *
 * Money integrity: once BILLED, title and price are locked (the due row in
 * `payments` is immutable, so the stage it came from must not drift either).
 * A stage may be hard-deleted only while PLANNED — it is then a plan line,
 * not a money record; payment rows are never deleted.
 */
@Entity
@Table(name = "treatment_stages")
@Getter
@Setter
@NoArgsConstructor
public class TreatmentStage {

    public enum StageStatus {
        PLANNED, DONE, BILLED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plan_id", nullable = false)
    private TreatmentPlan plan;

    /** Display order inside the plan (1-based, max+1 on insert). */
    @Column(nullable = false)
    private int seq;

    @Column(nullable = false, length = 255)
    private String title;

    /** Integer dinars, >= 0. A 0-price stage bills as a 0-due row (paid at once). */
    @Column(name = "price_dzd", nullable = false)
    private int priceDzd;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private StageStatus status = StageStatus.PLANNED;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
