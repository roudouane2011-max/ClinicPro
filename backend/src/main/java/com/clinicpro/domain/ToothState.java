package com.clinicpro.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * CURRENT state of one tooth of one patient (Phase 2, Item D1).
 * Unique per (patient, tooth): a write upserts this row; the previous value
 * is preserved in {@link ToothStateHistory}. Clearing a tooth deletes this
 * row (the history keeps the CLEARED entry).
 */
@Entity
@Table(name = "tooth_states",
        uniqueConstraints = @UniqueConstraint(columnNames = {"patient_id", "tooth_fdi"}))
@Getter
@Setter
@NoArgsConstructor
public class ToothState {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private Patient patient;

    /** FDI tooth number (adult 11-48 / child 51-85 quadrants). */
    @Column(name = "tooth_fdi", nullable = false)
    private int toothFdi;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ToothCondition condition;

    @Column(length = 255)
    private String note;

    /** The doctor who last set this state. */
    @Column(name = "updated_by")
    private Long updatedBy;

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
