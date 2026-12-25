package com.clinicpro.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * One backup event (Item 8, spec §2 Core-8 «نسخ احتياطي محلي مجدول + تصدير
 * واستيراد», architecture §2 `backup_log`, §1 Law 18-07 protection rules).
 *
 * kind:
 *  - AUTO   — the scheduled nightly local backup (created_by = null, system).
 *  - MANUAL — a local backup the doctor triggered from the backups screen.
 *  - EXPORT — an AES-256-GCM encrypted archive DOWNLOADED by the doctor. No
 *             copy is kept on the server: file_path holds only the download
 *             file name, so there is nothing to download again from the list.
 *  - IMPORT — an encrypted archive the doctor uploaded and STAGED for
 *             restore-on-start; file_path holds "restore-pending".
 *
 * For AUTO/MANUAL rows, file_path is relative to the data root
 * ("backups/backup-yyyyMMdd-HHmmss.zip"). When retention pruning removes an
 * old local file, its ROW is kept (the audit trail of backups taken must not
 * silently shrink); the list endpoint reports fileExists=false for it and
 * the UI labels it «محذوفة (تقليم)».
 *
 * Append-only in spirit like payments/access_log: rows are deleted only by
 * the explicit doctor action DELETE /api/admin/backup/{id} (audited).
 */
@Entity
@Table(name = "backup_log")
@Getter
@Setter
@NoArgsConstructor
public class BackupLog {

    public enum Kind {
        AUTO, MANUAL, EXPORT, IMPORT
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Kind kind;

    /** Path relative to the data root for local backups; the download name for EXPORT. */
    @Column(name = "file_path", nullable = false, length = 512)
    private String filePath;

    /** True for EXPORT/IMPORT rows (AES-256-GCM archives); false for local zip backups. */
    @Column(nullable = false)
    private boolean encrypted;

    /** Size of the produced file in bytes (the encrypted size for EXPORT). */
    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    /** The doctor who triggered it; null for AUTO (system schedule). */
    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
