package com.clinicpro.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * A specialty sheet FILLED against one consultation (Phase 4, Item S2,
 * spec §2 «وحدة التخصصات»): the doctor picked a {@link SpecialtySheet}
 * definition and recorded values for its fields.
 *
 * SNAPSHOT design — the whole point of the item: the sheet's code and
 * bilingual names are copied here at fill time, and every value row
 * ({@link ConsultationSheetValue}) copies its field's key, labels, type,
 * unit, required flag, sort and (for SELECT) option list. Editing,
 * renaming or deleting the DEFINITION afterwards can therefore never
 * rewrite a filled sheet's history, and edits of a filled sheet validate
 * against this snapshot — never against the live definition.
 *
 * One entry per (consultation, sheet): a second fill of the same sheet on
 * the same consultation is refused; the doctor edits the existing entry.
 * This is medical content (Law 18-11 art. 24): doctor-only, enforced in
 * ConsultationSheetController behind the SPECIALTIES module gate.
 */
@Entity
@Table(name = "consultation_sheets",
        uniqueConstraints = @UniqueConstraint(name = "uq_consultation_sheet",
                columnNames = {"consultation_id", "sheet_id"}))
@Getter
@Setter
@NoArgsConstructor
public class ConsultationSheet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "consultation_id", nullable = false)
    private Consultation consultation;

    /** The definition this entry was filled from (kept for identity only — rendering never reads it). */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sheet_id", nullable = false)
    private SpecialtySheet sheet;

    /** Snapshot of the definition's code at fill time (e.g. GYN). */
    @Column(name = "sheet_code", nullable = false, length = 32)
    private String sheetCode;

    /** Snapshot of the definition's Arabic name at fill time. */
    @Column(name = "sheet_name_ar", nullable = false, length = 128)
    private String sheetNameAr;

    /** Snapshot of the definition's French name at fill time. */
    @Column(name = "sheet_name_fr", nullable = false, length = 128)
    private String sheetNameFr;

    @OneToMany(mappedBy = "entry", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sort ASC, id ASC")
    private List<ConsultationSheetValue> values = new ArrayList<>();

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
