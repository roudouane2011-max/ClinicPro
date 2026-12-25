package com.clinicpro.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * National drug catalog entry (Item 5, spec §2 Core-4, architecture §2
 * `drug_catalog`). The catalog ships EMPTY: EL GOLEA DEV does not invent a
 * national list — each clinic's doctor administers it (add / edit /
 * deactivate). Deactivation is a flag, never a delete, so historical
 * prescription snapshots keep their meaning.
 *
 * Prescription items copy dci / brand / form into snapshot columns at
 * creation time; editing or deactivating a catalog entry afterwards NEVER
 * changes an already-written prescription (see PrescriptionItem).
 */
@Entity
@Table(name = "drug_catalog")
@Getter
@Setter
@NoArgsConstructor
public class DrugCatalog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** International nonproprietary name (DCI), e.g. "Paracetamol". */
    @Column(nullable = false, length = 128)
    private String dci;

    /** Commercial brand name, e.g. "Doliprane". */
    @Column(name = "brand_name", nullable = false, length = 128)
    private String brandName;

    /** Pharmaceutical form, free short text, e.g. "comprimé", "sirop". */
    @Column(nullable = false, length = 64)
    private String form;

    /** Strength as written on the box, e.g. "1000 mg". */
    @Column(nullable = false, length = 64)
    private String dosage;

    /** Default usage instructions proposed when the drug is picked. */
    @Column(name = "default_instructions", length = 512)
    private String defaultInstructions;

    @Column(nullable = false)
    private boolean active = true;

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
