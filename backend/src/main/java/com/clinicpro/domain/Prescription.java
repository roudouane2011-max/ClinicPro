package com.clinicpro.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * A prescription written during a consultation (Item 5, spec §2 Core-4,
 * architecture §2 `prescriptions`). Medical content: DOCTOR only, enforced
 * in PrescriptionController (same secrecy rule as the consultation sheet).
 *
 * A prescription is immutable once created — there is deliberately no
 * updated_at and no edit endpoint: a correction is a NEW prescription, and
 * «re-prescribe» duplicates an old one onto a new consultation. The only
 * mutable counter is printed_count, incremented by every print (reprints
 * are counted, per the architecture row).
 */
@Entity
@Table(name = "prescriptions")
@Getter
@Setter
@NoArgsConstructor
public class Prescription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "consultation_id", nullable = false)
    private Consultation consultation;

    /** Denormalised patient link (history queries without joining through consultations). */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private Patient patient;

    /** The doctor who wrote the prescription. */
    @Column(name = "doctor_id")
    private Long doctorId;

    @Column(name = "printed_count", nullable = false)
    private int printedCount = 0;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
