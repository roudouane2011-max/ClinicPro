package com.clinicpro.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * One piece of dental laboratory work (Phase 2, Item D3, spec §2
 * «متابعة أعمال المخبر (إرسال/استلام)»): an impression / prosthesis sent to an
 * external lab and later received back. Pure logistics — the spec's lab
 * bullet is send/receive tracking only, so there are deliberately NO money
 * fields here (lab costs are not part of this item).
 *
 * The STATUS is DERIVED, never stored: SENT while received_date is null,
 * RECEIVED once it is set; OVERDUE is derived on top (SENT and the expected
 * date has passed). A received work is history: it can no longer be edited
 * or deleted (see DentalLabService).
 *
 * The plan/stage link is optional context (which treatment this piece
 * belongs to); when only a stage is given, the plan is the stage's plan.
 */
@Entity
@Table(name = "lab_works")
@Getter
@Setter
@NoArgsConstructor
public class LabWork {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private Patient patient;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plan_id")
    private TreatmentPlan plan;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stage_id")
    private TreatmentStage stage;

    /** The external laboratory the work was sent to (free text). */
    @Column(name = "lab_name", nullable = false, length = 255)
    private String labName;

    /** What was sent, free text («تاج زيركون سن 26»). */
    @Column(name = "work_description", nullable = false, length = 255)
    private String workDescription;

    /** Optional FDI tooth the work concerns (adult or child numbering). */
    @Column(name = "tooth_fdi")
    private Integer toothFdi;

    /** The day the work left the clinic (defaults to today at creation). */
    @Column(name = "sent_date", nullable = false)
    private LocalDate sentDate;

    /** Promised return date, when the lab gave one. Drives OVERDUE. */
    @Column(name = "expected_date")
    private LocalDate expectedDate;

    /** Set when the work comes back; null while it is still at the lab. */
    @Column(name = "received_date")
    private LocalDate receivedDate;

    @Column(length = 1000)
    private String notes;

    /** The user who registered the send (doctor or reception). */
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
