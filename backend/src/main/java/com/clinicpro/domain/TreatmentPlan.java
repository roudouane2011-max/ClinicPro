package com.clinicpro.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * A dental treatment plan for one patient (Phase 2, Item D2, spec §2
 * «خطط علاج بمراحل وأسعار وأقساط مرتبطة بالصندوق»). A plan is a titled list of
 * priced stages ({@link TreatmentStage}); the money itself never lives here —
 * billing a stage issues a real {@link Payment} due row, and every total on
 * a plan is DERIVED from its stages and their payments, never stored.
 *
 * Lifecycle: ACTIVE -> COMPLETED (only when every stage is BILLED) or
 * ACTIVE -> CANCELLED (any time; dues already billed stay owed — cancelling
 * a plan never erases a payment row, payments are immutable).
 */
@Entity
@Table(name = "treatment_plans")
@Getter
@Setter
@NoArgsConstructor
public class TreatmentPlan {

    public enum PlanStatus {
        ACTIVE, COMPLETED, CANCELLED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private Patient patient;

    @Column(nullable = false, length = 255)
    private String title;

    /** Optional FDI tooth the plan concerns (adult or child numbering). */
    @Column(name = "tooth_fdi")
    private Integer toothFdi;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private PlanStatus status = PlanStatus.ACTIVE;

    /** The doctor who created the plan. */
    @Column(name = "created_by")
    private Long createdBy;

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
