package com.clinicpro.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * General consultation sheet (Item 4, spec §2 Core-3, architecture §2
 * `consultations`). ONE sheet per visit (visit_id unique): the doctor writes
 * the complaint, the clinical examination, the diagnosis and the plan, plus
 * short-string vitals.
 *
 * The whole sheet is medical content (Law 18-11 art. 24 secrecy): it is read
 * and written by the DOCTOR role only, enforced in ConsultationController.
 * The architecture row says "the assistant with explicit recorded permission"
 * may also write; that permission mechanism is NOT modelled in Phase 1
 * (open point, see Item 4 report) — no permission system is invented here.
 */
@Entity
@Table(name = "consultations", uniqueConstraints = @UniqueConstraint(columnNames = "visit_id"))
@Getter
@Setter
@NoArgsConstructor
public class Consultation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "visit_id", nullable = false, unique = true)
    private Visit visit;

    /** Denormalised patient link (history queries without joining through visits). */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private Patient patient;

    @Column(columnDefinition = "TEXT")
    private String complaint;

    @Column(columnDefinition = "TEXT")
    private String examination;

    @Column(columnDefinition = "TEXT")
    private String diagnosis;

    @Column(columnDefinition = "TEXT")
    private String plan;

    /* Vitals — short free strings exactly as the architecture row specifies
       (e.g. temperature "38.5", blood pressure "12/8", weight "72 kg"). */
    @Column(length = 32)
    private String temperature;

    @Column(name = "blood_pressure", length = 32)
    private String bloodPressure;

    @Column(length = 32)
    private String pulse;

    @Column(length = 32)
    private String weight;

    @Column(length = 32)
    private String height;

    /** The doctor who wrote the sheet. */
    @Column(name = "doctor_id")
    private Long doctorId;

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
