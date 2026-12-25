package com.clinicpro.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One filled value inside a {@link ConsultationSheet} entry (Phase 4,
 * Item S2). A row exists for EVERY field of the sheet at fill time —
 * fields the doctor left blank are stored with a null {@code valueText},
 * so history rendering never needs the definition.
 *
 * Everything about the field is a SNAPSHOT taken at fill time: key,
 * bilingual labels, type, unit, required flag, display sort and — for
 * SELECT fields — the full option list (same JSON encoding as the
 * definition: [{"value","ar","fr"}]). Later definition edits (rename,
 * option relabel, field deletion, field addition) leave this row
 * untouched, and edits of the entry validate against these snapshots.
 *
 * {@code valueText} is the raw value as text: a NUMBER as typed, a DATE
 * as ISO yyyy-MM-dd, a CHECKBOX as "true"/"false", a SELECT as the chosen
 * option's VALUE. For SELECT, the chosen option's bilingual labels are
 * additionally snapshotted into valueLabelAr / valueLabelFr so the
 * display survives an option relabel or removal in the definition.
 */
@Entity
@Table(name = "consultation_sheet_values")
@Getter
@Setter
@NoArgsConstructor
public class ConsultationSheetValue {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "entry_id", nullable = false)
    private ConsultationSheet entry;

    /** Snapshot of the field's stable key. */
    @Column(name = "field_key", nullable = false, length = 64)
    private String fieldKey;

    /** Snapshot of the field's Arabic label at fill time. */
    @Column(name = "label_ar", nullable = false, length = 128)
    private String labelAr;

    /** Snapshot of the field's French label at fill time. */
    @Column(name = "label_fr", nullable = false, length = 128)
    private String labelFr;

    /** Snapshot of the field's type at fill time. */
    @Enumerated(EnumType.STRING)
    @Column(name = "field_type", nullable = false, length = 16)
    private SheetField.FieldType fieldType;

    /** Snapshot of the field's unit (nullable). */
    @Column(length = 16)
    private String unit;

    /** Snapshot of the field's required flag — PUT edits enforce THIS, not the definition's. */
    @Column(nullable = false)
    private boolean required;

    /** Snapshot of the field's display sort at fill time. */
    @Column(name = "sort_order", nullable = false)
    private int sort;

    /** Snapshot of the SELECT option list JSON at fill time; null for other types. */
    @Column(columnDefinition = "TEXT")
    private String options;

    /** The recorded value as text (see class doc); null when the field was left blank. */
    @Column(name = "value_text", columnDefinition = "TEXT")
    private String valueText;

    /** SELECT only: snapshot of the chosen option's Arabic label. */
    @Column(name = "value_label_ar", length = 128)
    private String valueLabelAr;

    /** SELECT only: snapshot of the chosen option's French label. */
    @Column(name = "value_label_fr", length = 128)
    private String valueLabelFr;
}
