package com.clinicpro.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * One field DEFINITION inside a {@link SpecialtySheet} (Phase 4, Item S1).
 *
 * The {@code fieldKey} is the stable identifier Item S2 stores filled
 * values under; it is unique per sheet and IMMUTABLE once created (labels
 * may be corrected freely — filled values snapshot the label at fill
 * time, so a rename never rewrites history).
 *
 * {@code options} is only meaningful for SELECT fields and holds a JSON
 * array of {"value","ar","fr"} objects, e.g.
 * [{"value":"A+","ar":"A+","fr":"A+"}]. It is null for every other type.
 */
@Entity
@Table(name = "sheet_fields",
        uniqueConstraints = @UniqueConstraint(name = "uq_sheet_field_key",
                columnNames = {"sheet_id", "field_key"}))
@Getter
@Setter
@NoArgsConstructor
public class SheetField {

    public enum FieldType {
        TEXT, NUMBER, TEXTAREA, SELECT, CHECKBOX, DATE
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sheet_id", nullable = false)
    private SpecialtySheet sheet;

    /** Stable per-sheet identifier (lowercase snake_case), immutable after creation. */
    @Column(name = "field_key", nullable = false, length = 64)
    private String fieldKey;

    @Column(name = "label_ar", nullable = false, length = 128)
    private String labelAr;

    @Column(name = "label_fr", nullable = false, length = 128)
    private String labelFr;

    @Enumerated(EnumType.STRING)
    @Column(name = "field_type", nullable = false, length = 16)
    private FieldType fieldType;

    /** SELECT choices as a JSON array of {"value","ar","fr"}; null for other types. */
    @Column(length = 4000)
    private String options;

    /** Display unit for measurements («kg», «°C», «mmHg»…), optional. */
    @Column(length = 16)
    private String unit;

    @Column(nullable = false)
    private boolean required;

    @Column(name = "sort_order", nullable = false)
    private int sort;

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
