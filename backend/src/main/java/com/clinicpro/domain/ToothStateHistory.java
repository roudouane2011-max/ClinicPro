package com.clinicpro.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Append-only history of tooth state changes (Phase 2, Item D1). One row is
 * written on EVERY change of a tooth's current state: creation (old = null),
 * update (old -> new) and clearing (new = null, which represents CLEARED).
 * Rows are never edited or deleted.
 */
@Entity
@Table(name = "tooth_state_history")
@Getter
@Setter
@NoArgsConstructor
public class ToothStateHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private Patient patient;

    @Column(name = "tooth_fdi", nullable = false)
    private int toothFdi;

    @Enumerated(EnumType.STRING)
    @Column(name = "old_condition", length = 16)
    private ToothCondition oldCondition;

    /** Null means the tooth's state was CLEARED (current row deleted). */
    @Enumerated(EnumType.STRING)
    @Column(name = "new_condition", length = 16)
    private ToothCondition newCondition;

    @Column(length = 255)
    private String note;

    /** The doctor who made the change. */
    @Column(name = "changed_by")
    private Long changedBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
