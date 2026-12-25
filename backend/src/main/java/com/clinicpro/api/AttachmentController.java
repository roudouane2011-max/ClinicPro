package com.clinicpro.api;

import com.clinicpro.access.MedicalAccessService;
import com.clinicpro.audit.AuditService;
import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.Attachment;
import com.clinicpro.domain.MedicalAccessGrant;
import com.clinicpro.domain.Patient;
import com.clinicpro.domain.Visit;
import com.clinicpro.repo.AttachmentRepository;
import com.clinicpro.repo.PatientRepository;
import com.clinicpro.repo.UserRepository;
import com.clinicpro.repo.VisitRepository;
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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Patient-file attachments (Item 4, spec §2 Core-3: صور وتحاليل PDF).
 *
 * Intake vs content split:
 *  - UPLOAD is open to every authenticated role — the desk receives lab
 *    papers and scans; receiving a document is not reading medical content.
 *  - The metadata LIST (name / type / size / date) is open to every
 *    authenticated role and never carries content.
 *  - DELETE is DOCTOR ONLY. DOWNLOAD is doctor-only with the spec's one
 *    exception: a staff user holding an ACTIVE explicit medical-access
 *    grant (MedicalAccessService) may download; the granted download is
 *    audited with the grant id in the target. The file bytes are medical
 *    content under the same secrecy rule as the consultation sheet.
 *
 * Files are stored under the data root (`<dataDir>/attachments/<uuid>.<ext>`)
 * so the whole of `data/` stays the single data root for cleanup (Item 4)
 * and backup (Item 8). Only PDF / JPEG / PNG, max 10 MB; anything else is a
 * 400. Upload / download / delete are audited (ATTACHMENT_*).
 * No @Transactional here (audit REQUIRES_NEW + SQLite lesson, Items 1–3).
 */
@RestController
public class AttachmentController {

    static final long MAX_SIZE_BYTES = 10L * 1024 * 1024;

    private final AttachmentRepository attachmentRepository;
    private final PatientRepository patientRepository;
    private final VisitRepository visitRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final MedicalAccessService medicalAccess;
    private final Path dataDir;

    public AttachmentController(AttachmentRepository attachmentRepository,
                                  PatientRepository patientRepository,
                                  VisitRepository visitRepository,
                                  UserRepository userRepository,
                                  AuditService auditService,
                                  MedicalAccessService medicalAccess,
                                  @Value("${clinicpro.data-dir:./data}") String dataDir) {
        this.attachmentRepository = attachmentRepository;
        this.patientRepository = patientRepository;
        this.visitRepository = visitRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.medicalAccess = medicalAccess;
        this.dataDir = Path.of(dataDir);
    }

    private boolean isDoctor(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_DOCTOR".equals(a.getAuthority()));
    }

    private void audit(Authentication authentication, HttpServletRequest request,
                       String action, String target) {
        AppUser actor = userRepository.findByUsername(authentication.getName()).orElse(null);
        auditService.log(actor != null ? actor.getId() : null, authentication.getName(),
                action, target, request, true);
    }

    private static ResponseEntity<?> doctorOnly() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "DOCTOR_ONLY"));
    }

    /** Whitelisted extension for an upload, or null when the type is not allowed. */
    private static String allowedExtension(String fileName, String contentType) {
        String ext = "";
        if (fileName != null) {
            int dot = fileName.lastIndexOf('.');
            if (dot >= 0 && dot < fileName.length() - 1) {
                ext = fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
            }
        }
        String type = contentType != null ? contentType.toLowerCase(Locale.ROOT) : "";
        return switch (ext) {
            case "pdf" -> "application/pdf".equals(type) ? "pdf" : null;
            case "jpg", "jpeg" -> "image/jpeg".equals(type) ? "jpg" : null;
            case "png" -> "image/png".equals(type) ? "png" : null;
            default -> null;
        };
    }

    private static String mimeFor(String ext) {
        return switch (ext) {
            case "pdf" -> "application/pdf";
            case "png" -> "image/png";
            default -> "image/jpeg";
        };
    }

    @PostMapping("/api/patients/{patientId}/attachments")
    public ResponseEntity<?> upload(@PathVariable Long patientId,
                                    @RequestParam("file") MultipartFile file,
                                    @RequestParam(required = false) Long visitId,
                                    Authentication authentication, HttpServletRequest httpRequest) {
        Patient patient = patientRepository.findByIdAndDeletedAtIsNull(patientId).orElse(null);
        if (patient == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "PATIENT_NOT_FOUND"));
        }
        if (file == null || file.isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", "EMPTY_FILE"));
        }
        if (file.getSize() > MAX_SIZE_BYTES) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", "FILE_TOO_LARGE"));
        }
        String ext = allowedExtension(file.getOriginalFilename(), file.getContentType());
        if (ext == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", "UNSUPPORTED_TYPE"));
        }
        Visit visit = null;
        if (visitId != null) {
            visit = visitRepository.findByIdWithPatient(visitId).orElse(null);
            if (visit == null || !visit.getPatient().getId().equals(patientId)) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(Map.of("error", "VISIT_NOT_OF_PATIENT"));
            }
        }
        String storedName = UUID.randomUUID() + "." + ext;
        Path dir = dataDir.resolve("attachments");
        Path target = dir.resolve(storedName);
        try {
            Files.createDirectories(dir);
            Files.write(target, file.getBytes());
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "STORE_FAILED"));
        }
        Attachment attachment = new Attachment();
        attachment.setPatient(patient);
        attachment.setVisit(visit);
        String original = file.getOriginalFilename();
        attachment.setFileName(original != null && !original.isBlank() ? original : storedName);
        attachment.setStoredPath("attachments/" + storedName);
        attachment.setMime(mimeFor(ext));
        attachment.setSizeBytes(file.getSize());
        AppUser actor = userRepository.findByUsername(authentication.getName()).orElse(null);
        attachment.setUploadedBy(actor != null ? actor.getId() : null);
        attachmentRepository.save(attachment);
        audit(authentication, httpRequest, "ATTACHMENT_UPLOAD", "attachment:" + attachment.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(Dtos.AttachmentDto.from(attachment));
    }

    @GetMapping("/api/patients/{patientId}/attachments")
    public ResponseEntity<?> list(@PathVariable Long patientId) {
        Patient patient = patientRepository.findByIdAndDeletedAtIsNull(patientId).orElse(null);
        if (patient == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "PATIENT_NOT_FOUND"));
        }
        List<Dtos.AttachmentDto> rows = attachmentRepository.findByPatientIdOrderByIdDesc(patientId)
                .stream().map(Dtos.AttachmentDto::from).toList();
        return ResponseEntity.ok(rows);
    }

    @GetMapping("/api/attachments/{id}/download")
    public ResponseEntity<?> download(@PathVariable Long id, Authentication authentication,
                                      HttpServletRequest httpRequest) {
        // Doctor, or staff with an ACTIVE explicit grant (per-request check).
        boolean doctor = isDoctor(authentication);
        MedicalAccessGrant grant = null;
        if (!doctor) {
            grant = medicalAccess.activeGrant(authentication).orElse(null);
            if (grant == null) {
                return doctorOnly();
            }
        }
        Attachment attachment = attachmentRepository.findById(id).orElse(null);
        if (attachment == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "ATTACHMENT_NOT_FOUND"));
        }
        Path file = dataDir.resolve(attachment.getStoredPath());
        byte[] bytes;
        try {
            bytes = Files.readAllBytes(file);
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "FILE_MISSING"));
        }
        audit(authentication, httpRequest, "ATTACHMENT_DOWNLOAD",
                doctor ? "attachment:" + id : "attachment:" + id + " grant:" + grant.getId());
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

    @DeleteMapping("/api/attachments/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id, Authentication authentication,
                                    HttpServletRequest httpRequest) {
        if (!isDoctor(authentication)) {
            return doctorOnly();
        }
        Attachment attachment = attachmentRepository.findById(id).orElse(null);
        if (attachment == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "ATTACHMENT_NOT_FOUND"));
        }
        try {
            Files.deleteIfExists(dataDir.resolve(attachment.getStoredPath()));
        } catch (IOException ignored) {
            // Row deletion proceeds; a leftover file is an orphan, not a leak.
        }
        attachmentRepository.delete(attachment);
        audit(authentication, httpRequest, "ATTACHMENT_DELETE", "attachment:" + id);
        return ResponseEntity.ok(Map.of("ok", true));
    }
}
