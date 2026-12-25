package com.clinicpro.api;

import com.clinicpro.audit.AuditService;
import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.Attachment;
import com.clinicpro.domain.ModuleLicence;
import com.clinicpro.domain.TreatmentPlan;
import com.clinicpro.module.ModuleGuard;
import com.clinicpro.repo.AttachmentRepository;
import com.clinicpro.repo.TreatmentPlanRepository;
import com.clinicpro.repo.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Dental module — before/after photos per treatment case (Phase 2, Item D4,
 * spec §2 «صور قبل/بعد لكل حالة»). A «case» is a D2 treatment plan; its photos
 * are {@link Attachment} rows carrying plan + photoKind in the SAME store as
 * the Phase-1 patient attachments (`data/attachments/`, UUID names), so the
 * Item 8 backup unit already archives them — no new storage, no new backup
 * code. Ordinary attachments (plan/kind NULL) are untouched.
 *
 * Gates, in this order, on EVERY endpoint, enforced here in the core:
 *  1. Module licence: DENTAL must be enabled, otherwise 403 MODULE_DISABLED
 *     — even for the doctor (ModuleGuard, reused from Item D1).
 *  2. The Phase-1 attachment split: UPLOAD and the metadata LIST are open to
 *     every authenticated role (the assistant takes the photos chairside;
 *     metadata is desk data), while DOWNLOAD (the clinical image bytes) and
 *     DELETE are DOCTOR ONLY (403 DOCTOR_ONLY).
 *
 * Photos are IMAGES ONLY (JPG/PNG, max 10 MB like attachments): a PDF here is
 * a 400 INVALID_TYPE — lab PDFs keep flowing through the Phase-1 endpoint.
 * Audit actions (PHOTO_* family): PHOTO_UPLOAD, PHOTO_DOWNLOAD, PHOTO_DELETE.
 * No @Transactional here (audit REQUIRES_NEW + SQLite lesson, Items 1–3).
 */
@RestController
@RequestMapping("/api/dental")
public class DentalPhotoController {

    private final ModuleGuard moduleGuard;
    private final TreatmentPlanRepository planRepository;
    private final AttachmentRepository attachmentRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final Path dataDir;

    public DentalPhotoController(ModuleGuard moduleGuard,
                                 TreatmentPlanRepository planRepository,
                                 AttachmentRepository attachmentRepository,
                                 UserRepository userRepository,
                                 AuditService auditService,
                                 @Value("${clinicpro.data-dir:./data}") String dataDir) {
        this.moduleGuard = moduleGuard;
        this.planRepository = planRepository;
        this.attachmentRepository = attachmentRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.dataDir = Path.of(dataDir);
    }

    /* ---------- gates & helpers ---------- */

    /** Module gate first on every endpoint. Null = allowed. */
    private ResponseEntity<?> gateModule() {
        if (!moduleGuard.isEnabled(ModuleLicence.ModuleCode.DENTAL)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "MODULE_DISABLED", "module", "DENTAL"));
        }
        return null;
    }

    private boolean isDoctor(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_DOCTOR".equals(a.getAuthority()));
    }

    private static ResponseEntity<?> doctorOnly() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "DOCTOR_ONLY"));
    }

    private static ResponseEntity<?> planNotFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "PLAN_NOT_FOUND"));
    }

    private static ResponseEntity<?> photoNotFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "ATTACHMENT_NOT_FOUND"));
    }

    /** Plan with its patient fetched (open-in-view is OFF); null when missing. */
    private TreatmentPlan planOrNull(Long planId) {
        return planRepository.findByIdFull(planId).orElse(null);
    }

    private void audit(Authentication authentication, HttpServletRequest request,
                       String action, String target) {
        AppUser actor = userRepository.findByUsername(authentication.getName()).orElse(null);
        auditService.log(actor != null ? actor.getId() : null, authentication.getName(),
                action, target, request, true);
    }

    /** Image-only extension whitelist for photos (NO pdf — unlike attachments). */
    private static String imageExtension(String fileName, String contentType) {
        String ext = "";
        if (fileName != null) {
            int dot = fileName.lastIndexOf('.');
            if (dot >= 0 && dot < fileName.length() - 1) {
                ext = fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
            }
        }
        String type = contentType != null ? contentType.toLowerCase(Locale.ROOT) : "";
        return switch (ext) {
            case "jpg", "jpeg" -> "image/jpeg".equals(type) ? "jpg" : null;
            case "png" -> "image/png".equals(type) ? "png" : null;
            default -> null;
        };
    }

    private static Attachment.PhotoKind parseKind(String kind) {
        if (kind == null) {
            return null;
        }
        try {
            return Attachment.PhotoKind.valueOf(kind.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /* ---------- endpoints ---------- */

    @PostMapping("/plans/{planId}/photos")
    public ResponseEntity<?> upload(@PathVariable Long planId,
                                    @RequestParam("file") MultipartFile file,
                                    @RequestParam(required = false) String kind,
                                    Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gateModule();
        if (denied != null) {
            return denied;
        }
        TreatmentPlan plan = planOrNull(planId);
        if (plan == null) {
            return planNotFound();
        }
        Attachment.PhotoKind photoKind = parseKind(kind);
        if (photoKind == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", "INVALID_PHOTO_KIND"));
        }
        if (file == null || file.isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", "EMPTY_FILE"));
        }
        if (file.getSize() > AttachmentController.MAX_SIZE_BYTES) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", "FILE_TOO_LARGE"));
        }
        String ext = imageExtension(file.getOriginalFilename(), file.getContentType());
        if (ext == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", "INVALID_TYPE"));
        }
        String storedName = UUID.randomUUID() + "." + ext;
        Path dir = dataDir.resolve("attachments");
        try {
            Files.createDirectories(dir);
            Files.write(dir.resolve(storedName), file.getBytes());
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "STORE_FAILED"));
        }
        Attachment attachment = new Attachment();
        attachment.setPatient(plan.getPatient());
        attachment.setPlan(plan);
        attachment.setPhotoKind(photoKind);
        String original = file.getOriginalFilename();
        attachment.setFileName(original != null && !original.isBlank() ? original : storedName);
        attachment.setStoredPath("attachments/" + storedName);
        attachment.setMime("png".equals(ext) ? "image/png" : "image/jpeg");
        attachment.setSizeBytes(file.getSize());
        AppUser actor = userRepository.findByUsername(authentication.getName()).orElse(null);
        attachment.setUploadedBy(actor != null ? actor.getId() : null);
        attachmentRepository.save(attachment);
        audit(authentication, httpRequest, "PHOTO_UPLOAD",
                "plan:" + planId + " attachment:" + attachment.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(Dtos.PlanPhotoDto.from(attachment));
    }

    /** Metadata grouped BEFORE first, then AFTER; chronological inside a kind. */
    @GetMapping("/plans/{planId}/photos")
    public ResponseEntity<?> list(@PathVariable Long planId) {
        ResponseEntity<?> denied = gateModule();
        if (denied != null) {
            return denied;
        }
        if (planOrNull(planId) == null) {
            return planNotFound();
        }
        List<Dtos.PlanPhotoDto> rows = new ArrayList<>();
        for (Attachment.PhotoKind kind : List.of(Attachment.PhotoKind.BEFORE, Attachment.PhotoKind.AFTER)) {
            attachmentRepository.findPlanPhotosByKind(planId, kind)
                    .forEach(a -> rows.add(Dtos.PlanPhotoDto.from(a)));
        }
        return ResponseEntity.ok(rows);
    }

    @GetMapping("/plans/{planId}/photos/{attachmentId}/download")
    public ResponseEntity<?> download(@PathVariable Long planId, @PathVariable Long attachmentId,
                                      Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gateModule();
        if (denied != null) {
            return denied;
        }
        if (!isDoctor(authentication)) {
            return doctorOnly();
        }
        Attachment attachment = attachmentRepository.findByIdAndPlanId(attachmentId, planId).orElse(null);
        if (attachment == null) {
            return photoNotFound();
        }
        byte[] bytes;
        try {
            bytes = Files.readAllBytes(dataDir.resolve(attachment.getStoredPath()));
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "FILE_MISSING"));
        }
        audit(authentication, httpRequest, "PHOTO_DOWNLOAD",
                "plan:" + planId + " attachment:" + attachmentId);
        String encodedName = java.net.URLEncoder.encode(attachment.getFileName(), StandardCharsets.UTF_8)
                .replace("+", "%20");
        Resource resource = new ByteArrayResource(bytes);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(attachment.getMime()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename*=UTF-8''" + encodedName)
                .contentLength(bytes.length)
                .body(resource);
    }

    @DeleteMapping("/plans/{planId}/photos/{attachmentId}")
    public ResponseEntity<?> delete(@PathVariable Long planId, @PathVariable Long attachmentId,
                                    Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gateModule();
        if (denied != null) {
            return denied;
        }
        if (!isDoctor(authentication)) {
            return doctorOnly();
        }
        Attachment attachment = attachmentRepository.findByIdAndPlanId(attachmentId, planId).orElse(null);
        if (attachment == null) {
            return photoNotFound();
        }
        try {
            Files.deleteIfExists(dataDir.resolve(attachment.getStoredPath()));
        } catch (IOException ignored) {
            // Row deletion proceeds; a leftover file is an orphan, not a leak.
        }
        attachmentRepository.delete(attachment);
        audit(authentication, httpRequest, "PHOTO_DELETE",
                "plan:" + planId + " attachment:" + attachmentId);
        return ResponseEntity.ok(Map.of("ok", true));
    }
}
