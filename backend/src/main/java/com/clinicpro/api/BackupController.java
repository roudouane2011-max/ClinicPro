package com.clinicpro.api;

import com.clinicpro.audit.AuditService;
import com.clinicpro.backup.BackupException;
import com.clinicpro.backup.BackupService;
import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.BackupLog;
import com.clinicpro.repo.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Backups (Item 8, spec §2 Core-8). Everything here sits under /api/admin/**,
 * so the URL rule AND the class-level @PreAuthorize make it DOCTOR ONLY —
 * reception/assistant get 403 from the security chain, like the rest of the
 * admin area. A backup contains the clinic's entire health database, so
 * creating, exporting, importing and deleting one are all audited
 * (BACKUP_CREATE / BACKUP_EXPORT / BACKUP_IMPORT_STAGED / BACKUP_DELETE /
 * BACKUP_RESTORE_CANCEL).
 *
 * Restore is never immediate: POST /import only decrypts, validates and
 * STAGES the tree; the swap itself happens in RestoreOnStart at the next
 * application start, with the previous data kept as a safety copy.
 * No @Transactional here (audit REQUIRES_NEW + single-file SQLite rule).
 */
@RestController
@RequestMapping("/api/admin/backup")
@PreAuthorize("hasRole('DOCTOR')")
public class BackupController {

    private final BackupService backupService;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public BackupController(BackupService backupService, UserRepository userRepository,
                            AuditService auditService) {
        this.backupService = backupService;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    private AppUser actor(Authentication authentication) {
        return userRepository.findByUsername(authentication.getName()).orElse(null);
    }

    private void audit(Authentication authentication, HttpServletRequest request,
                       String action, String target) {
        AppUser actor = actor(authentication);
        auditService.log(actor != null ? actor.getId() : null, authentication.getName(),
                action, target, request, true);
    }

    private static ResponseEntity<?> backupError(BackupException e) {
        HttpStatus status = "RESTORE_ALREADY_PENDING".equals(e.getCode())
                ? HttpStatus.CONFLICT : HttpStatus.BAD_REQUEST;
        return ResponseEntity.status(status).body(Map.of("error", e.getCode()));
    }

    /** Manual local backup (the nightly AUTO one uses the same service path). */
    @PostMapping("/now")
    public ResponseEntity<?> backupNow(Authentication authentication, HttpServletRequest httpRequest) {
        AppUser actor = actor(authentication);
        try {
            BackupLog entry = backupService.createLocalBackup(
                    BackupLog.Kind.MANUAL, actor != null ? actor.getId() : null);
            audit(authentication, httpRequest, "BACKUP_CREATE", "backup:" + entry.getId());
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(Dtos.BackupLogDto.from(entry, backupService.fileExists(entry)));
        } catch (BackupException e) {
            return backupError(e);
        }
    }

    /** The backups list (newest first) + whether a restore is currently staged. */
    @GetMapping("/list")
    public Dtos.BackupListDto list() {
        List<Dtos.BackupLogDto> rows = backupService.listNewestFirst().stream()
                .map(entry -> Dtos.BackupLogDto.from(entry, backupService.fileExists(entry)))
                .toList();
        return new Dtos.BackupListDto(backupService.pendingRestoreExists(), rows);
    }

    /** Downloads a LOCAL backup zip. EXPORT rows hold no server file → 404. */
    @GetMapping("/download/{logId}")
    public ResponseEntity<?> download(@PathVariable Long logId, Authentication authentication,
                                      HttpServletRequest httpRequest) {
        Path file = backupService.localBackupFile(logId);
        if (file == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "BACKUP_NOT_FOUND"));
        }
        audit(authentication, httpRequest, "BACKUP_DOWNLOAD", "backup:" + logId);
        Resource resource = new FileSystemResource(file);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + file.getFileName() + "\"")
                .contentLength(file.toFile().length())
                .body(resource);
    }

    /** Deletes a backup: the local file (when one exists) AND its log row. */
    @DeleteMapping("/{logId}")
    public ResponseEntity<?> delete(@PathVariable Long logId, Authentication authentication,
                                    HttpServletRequest httpRequest) {
        try {
            BackupLog removed = backupService.deleteBackup(logId);
            if (removed == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "BACKUP_NOT_FOUND"));
            }
            audit(authentication, httpRequest, "BACKUP_DELETE", "backup:" + logId);
            return ResponseEntity.ok(Map.of("ok", true));
        } catch (BackupException e) {
            return backupError(e);
        }
    }

    /**
     * Encrypted export: the AES-256-GCM archive is streamed to the doctor's
     * browser and NOT kept on the server (health data leaves only in the
     * doctor's hands, under his password — Law 18-07).
     */
    @PostMapping("/export")
    public ResponseEntity<?> export(@Valid @RequestBody Dtos.ExportBackupRequest request,
                                    Authentication authentication, HttpServletRequest httpRequest) {
        AppUser actor = actor(authentication);
        try {
            BackupService.ExportArchive archive = backupService.exportEncrypted(
                    request.password(), actor != null ? actor.getId() : null);
            audit(authentication, httpRequest, "BACKUP_EXPORT", "backup:" + archive.entry().getId());
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"" + archive.fileName() + "\"")
                    .contentLength(archive.bytes().length)
                    .body(new ByteArrayResource(archive.bytes()));
        } catch (BackupException e) {
            return backupError(e);
        }
    }

    /**
     * Import: decrypt + validate + STAGE only. The response tells the UI a
     * restart is required; RestoreOnStart performs the swap at next boot.
     */
    @PostMapping("/import")
    public ResponseEntity<?> importBackup(@RequestParam("file") MultipartFile file,
                                          @RequestParam("password") String password,
                                          Authentication authentication,
                                          HttpServletRequest httpRequest) {
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "EMPTY_FILE"));
        }
        AppUser actor = actor(authentication);
        try {
            BackupLog entry = backupService.stageImport(file.getBytes(), password,
                    actor != null ? actor.getId() : null);
            audit(authentication, httpRequest, "BACKUP_IMPORT_STAGED", "backup:" + entry.getId());
            return ResponseEntity.ok(new Dtos.ImportStageDto(true, true));
        } catch (BackupException e) {
            return backupError(e);
        } catch (IOException e) {
            return ResponseEntity.badRequest().body(Map.of("error", "EMPTY_FILE"));
        }
    }

    /** Cancels a staged restore (the pending tree is deleted; live data untouched). */
    @DeleteMapping("/pending")
    public ResponseEntity<?> cancelPending(Authentication authentication,
                                           HttpServletRequest httpRequest) {
        if (!backupService.cancelPendingRestore()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "NO_PENDING_RESTORE"));
        }
        audit(authentication, httpRequest, "BACKUP_RESTORE_CANCEL", "restore-pending");
        return ResponseEntity.ok(Map.of("ok", true));
    }
}
