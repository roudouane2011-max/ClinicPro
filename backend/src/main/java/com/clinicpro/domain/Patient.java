package com.clinicpro.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Patient file (spec §2 Core-1, architecture §2 `patients`).
 * Soft delete only: deleted_at is set, the row is never physically removed.
 * secret_notes is medical secrecy (Law 18-11 art. 24): it is only ever exposed
 * to the DOCTOR role, enforced in the API layer via separate DTOs.
 */
@Entity
@Table(name = "patients")
@Getter
@Setter
@NoArgsConstructor
public class Patient {

    public enum Sex {
        M, F
    }

    public enum Coverage {
        CNAS, CASNOS, NONE
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Sequential file number, unique forever (never reused, even after soft delete). */
    @Column(name = "file_no", nullable = false, unique = true)
    private Long fileNo;

    @Column(name = "last_name", nullable = false, length = 64)
    private String lastName;

    @Column(name = "first_name", nullable = false, length = 64)
    private String firstName;

    @Column(name = "birth_date")
    private LocalDate birthDate;

    @Enumerated(EnumType.STRING)
    @Column(length = 1)
    private Sex sex;

    @Column(nullable = false, length = 32)
    private String phone;

    @Column(length = 32)
    private String phone2;

    @Column(length = 64)
    private String wilaya;

    @Column(length = 64)
    private String commune;

    @Column(length = 255)
    private String address;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Coverage coverage = Coverage.NONE;

    @Column(name = "coverage_no", length = 64)
    private String coverageNo;

    @Column(name = "blood_group", length = 8)
    private String bloodGroup;

    @Column(columnDefinition = "TEXT")
    private String allergies;

    @Column(name = "chronic_notes", columnDefinition = "TEXT")
    private String chronicNotes;

    /** Doctor-only secret notes. Never mapped into PatientPublicDto. */
    @Column(name = "secret_notes", columnDefinition = "TEXT")
    private String secretNotes;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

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
