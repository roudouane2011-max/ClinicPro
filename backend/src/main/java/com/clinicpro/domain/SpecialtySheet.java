package com.clinicpro.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * A specialty examination sheet DEFINITION (Phase 4, Item S1, spec §2
 * «وحدة التخصصات»): a named, activatable template (نساء وتوليد، أطفال،
 * قلب، عيون…) holding an ordered list of field definitions
 * ({@link SheetField}). This item is definitions + the doctor's editor
 * only — filling a sheet against a consultation is Item S2, which will
 * snapshot the labels into the filled values, so editing or deleting a
 * definition here can never rewrite a filled sheet's history.
 *
 * Four BUILTIN sheets ship as editable starting points (seeded by
 * DataSeeder); a builtin sheet can be renamed / deactivated but never
 * deleted. Sheets the doctor creates are custom (builtin = false, code
 * CUSTOM-<id>) and can be deleted with their fields.
 */
@Entity
@Table(name = "specialty_sheets")
@Getter
@Setter
@NoArgsConstructor
public class SpecialtySheet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Stable identifier: GYN / PAEDS / CARDIO / EYE for builtins, CUSTOM-<id> for doctor-created sheets. */
    @Column(nullable = false, unique = true, length = 32)
    private String code;

    @Column(name = "name_ar", nullable = false, length = 128)
    private String nameAr;

    @Column(name = "name_fr", nullable = false, length = 128)
    private String nameFr;

    /** Inactive sheets stay defined but will not be offered when filling (S2). */
    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "sort_order", nullable = false)
    private int sort;

    /** True for the four shipped templates: renamable / deactivatable, never deletable. */
    @Column(nullable = false)
    private boolean builtin;

    @OneToMany(mappedBy = "sheet", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sort ASC, id ASC")
    private List<SheetField> fields = new ArrayList<>();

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
