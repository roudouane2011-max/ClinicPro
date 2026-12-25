package com.clinicpro.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Dental profile of a patient (Phase 2, Item D1): one row per patient,
 * holding the dentition currently shown on the FDI chart. Switching the
 * dentition never deletes tooth states — states of the other dentition stay
 * stored and the chart read filters by the current dentition's FDI set.
 */
@Entity
@Table(name = "dental_profiles", uniqueConstraints = @UniqueConstraint(columnNames = "patient_id"))
@Getter
@Setter
@NoArgsConstructor
public class DentalProfile {

    public enum Dentition {
        ADULT, CHILD
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false, unique = true)
    private Patient patient;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 8)
    private Dentition dentition = Dentition.ADULT;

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
