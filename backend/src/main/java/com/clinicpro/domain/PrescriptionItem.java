package com.clinicpro.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One line of a prescription (Item 5, architecture §2 `prescription_items`).
 *
 * The drug's identity is stored as SNAPSHOT text (dci / brand / form copied
 * from the catalog at creation time) so a prescription NEVER changes when
 * the catalog entry is later edited or deactivated. drug_id is kept only as
 * a provenance link and may be null for free-text items (free_text = true),
 * where the entered name lives in dci_snapshot exactly as typed.
 */
@Entity
@Table(name = "prescription_items")
@Getter
@Setter
@NoArgsConstructor
public class PrescriptionItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "prescription_id", nullable = false)
    private Prescription prescription;

    /** Catalog entry this line came from; null for free-text lines. */
    @Column(name = "drug_id")
    private Long drugId;

    /** True when the doctor typed the drug name instead of picking the catalog. */
    @Column(name = "free_text", nullable = false)
    private boolean freeText;

    @Column(name = "dci_snapshot", length = 255)
    private String dciSnapshot;

    @Column(name = "brand_snapshot", length = 255)
    private String brandSnapshot;

    @Column(name = "form_snapshot", length = 128)
    private String formSnapshot;

    @Column(length = 64)
    private String dosage;

    @Column(length = 128)
    private String frequency;

    @Column(length = 64)
    private String duration;

    @Column(length = 64)
    private String quantity;

    @Column(length = 512)
    private String instructions;
}
