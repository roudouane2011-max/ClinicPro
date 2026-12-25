package com.clinicpro.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Patient-file attachment (Item 4, spec §2 Core-3: صور وتحاليل PDF,
 * architecture §2 `attachments`). Metadata lives in this table; the bytes live
 * on disk under the data root (`data/attachments/`), referenced by storedPath
 * (relative, generated unique file name — the original name is NEVER used as
 * a path). The file CONTENT is medical content: download is doctor-only,
 * enforced in AttachmentController. Metadata (name/size/date) is desk data
 * and may be listed by any authenticated role.
 *
 * Phase 2, Item D4 (additive): a row may ALSO be a before/after photo of a
 * dental treatment case — {@link #plan} + {@link #photoKind} are set together
 * for plan photos and stay NULL for ordinary Phase-1 attachments, whose
 * behaviour is unchanged. Plan photos live in the same `attachments/` store,
 * so the Item 8 backup unit (clinicpro.db + attachments/ + branding/)
 * already covers them.
 */
@Entity
@Table(name = "attachments")
@Getter
@Setter
@NoArgsConstructor
public class Attachment {

    /** Before/after marker of a plan photo (Item D4); null on ordinary attachments. */
    public enum PhotoKind {
        BEFORE, AFTER
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private Patient patient;

    /** Optional link to the visit the document belongs to. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "visit_id")
    private Visit visit;

    /**
     * Optional link to the dental treatment plan (the «case») this photo
     * documents (Item D4). Set only together with {@link #photoKind}.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plan_id")
    private TreatmentPlan plan;

    /** BEFORE / AFTER for plan photos; NULL for ordinary attachments. */
    @Enumerated(EnumType.STRING)
    @Column(name = "photo_kind", length = 8)
    private PhotoKind photoKind;

    /** Original file name as uploaded (display only). */
    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    /** Path relative to the data dir, e.g. "attachments/<uuid>.pdf". */
    @Column(name = "stored_path", nullable = false, length = 255)
    private String storedPath;

    @Column(nullable = false, length = 128)
    private String mime;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Column(name = "uploaded_by")
    private Long uploadedBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
