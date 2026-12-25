package com.clinicpro.api;

import com.clinicpro.audit.AuditService;
import com.clinicpro.dental.DentalException;
import com.clinicpro.dental.DentalLabService;
import com.clinicpro.dental.DentalPlanService;
import com.clinicpro.dental.FdiTeeth;
import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.LabWork;
import com.clinicpro.domain.ModuleLicence;
import com.clinicpro.domain.Patient;
import com.clinicpro.domain.TreatmentPlan;
import com.clinicpro.domain.TreatmentStage;
import com.clinicpro.module.ModuleGuard;
import com.clinicpro.repo.PatientRepository;
import com.clinicpro.repo.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Dental module — laboratory works (Phase 2, Item D3, spec §2 «متابعة أعمال
 * المخبر (إرسال/استلام)»).
 *
 * Gates, in this order, on EVERY endpoint, enforced here in the core:
 *  1. Module licence: DENTAL must be enabled, otherwise 403 MODULE_DISABLED
 *     — even for the doctor (ModuleGuard, reused from Item D1).
 *  2. Role: lab tracking is LOGISTICS (patient name + work type, no
 *     diagnosis — like the waiting queue), so READS are open to all three
 *     roles; CREATE / UPDATE / RECEIVE are DOCTOR + RECEPTION (the desk
 *     sends and receives the parcels), 403 DOCTOR_OR_RECEPTION_ONLY;
 *     DELETE is DOCTOR-only (mistake correction), 403 DOCTOR_ONLY.
 *
 * Status is derived in DentalLabService (SENT / RECEIVED / OVERDUE), never
 * stored. This controller stays non-transactional like the rest of the
 * codebase (REQUIRES_NEW audit + single-file SQLite).
 *
 * Audit actions: LAB_CREATE, LAB_UPDATE, LAB_RECEIVE, LAB_DELETE.
 */
@RestController
@RequestMapping("/api/dental")
public class DentalLabController {

    private final ModuleGuard moduleGuard;
    private final DentalLabService labService;
    private final DentalPlanService planService;
    private final PatientRepository patientRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public DentalLabController(ModuleGuard moduleGuard,
                               DentalLabService labService,
                               DentalPlanService planService,
                               PatientRepository patientRepository,
                               UserRepository userRepository,
                               AuditService auditService) {
        this.moduleGuard = moduleGuard;
        this.labService = labService;
        this.planService = planService;
        this.patientRepository = patientRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    /* ---------- gates & helpers ---------- */

    private boolean hasRole(Authentication authentication, String role) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> ("ROLE_" + role).equals(a.getAuthority()));
    }

    /** Module gate only — reads are open to every authenticated role. */
    private ResponseEntity<?> gateModule() {
        if (!moduleGuard.isEnabled(ModuleLicence.ModuleCode.DENTAL)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "MODULE_DISABLED", "module", "DENTAL"));
        }
        return null;
    }

    /** Module gate, then the doctor-or-reception write gate. Null = allowed. */
    private ResponseEntity<?> gateDeskWrite(Authentication authentication) {
        ResponseEntity<?> denied = gateModule();
        if (denied != null) {
            return denied;
        }
        if (!hasRole(authentication, "DOCTOR") && !hasRole(authentication, "RECEPTION")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "DOCTOR_OR_RECEPTION_ONLY"));
        }
        return null;
    }

    /** Module gate, then the doctor-only gate (delete). Null = allowed. */
    private ResponseEntity<?> gateDoctor(Authentication authentication) {
        ResponseEntity<?> denied = gateModule();
        if (denied != null) {
            return denied;
        }
        if (!hasRole(authentication, "DOCTOR")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "DOCTOR_ONLY"));
        }
        return null;
    }

    private Patient patientOrNull(Long patientId) {
        return patientId == null ? null
                : patientRepository.findByIdAndDeletedAtIsNull(patientId).orElse(null);
    }

    private static ResponseEntity<?> patientNotFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "PATIENT_NOT_FOUND"));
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

    /** Optional tooth: when present it must be a real FDI number (either dentition). */
    private boolean toothInvalid(Integer toothFdi) {
        return toothFdi != null && !FdiTeeth.ADULT.contains(toothFdi) && !FdiTeeth.CHILD.contains(toothFdi);
    }

    private static ResponseEntity<?> invalidTooth() {
        return ResponseEntity.badRequest().body(Map.of("error", "INVALID_TOOTH"));
    }

    private static ResponseEntity<?> patientMismatch() {
        return ResponseEntity.badRequest().body(Map.of("error", "PATIENT_MISMATCH"));
    }

    /* ---------- DTO assembly (derived status — computed per read) ---------- */

    private Dtos.LabWorkDto workDto(LabWork work) {
        Patient patient = work.getPatient();
        return new Dtos.LabWorkDto(work.getId(), patient.getId(),
                patient.getLastName() + " " + patient.getFirstName(),
                work.getPlan() != null ? work.getPlan().getId() : null,
                work.getStage() != null ? work.getStage().getId() : null,
                work.getLabName(), work.getWorkDescription(), work.getToothFdi(),
                work.getSentDate(), work.getExpectedDate(), work.getReceivedDate(),
                labService.statusOf(work), labService.overdueOf(work), work.getNotes(),
                work.getCreatedBy(), work.getCreatedAt(), work.getUpdatedAt());
    }

    private List<Dtos.LabWorkDto> filter(List<LabWork> works, String status, String lab) {
        return works.stream()
                .filter(w -> status == null || status.isBlank()
                        || (status.equalsIgnoreCase("OVERDUE") ? labService.overdueOf(w)
                            : labService.statusOf(w).equalsIgnoreCase(status)))
                .filter(w -> lab == null || lab.isBlank()
                        || w.getLabName().toLowerCase().contains(lab.trim().toLowerCase()))
                .map(this::workDto)
                .toList();
    }

    /* ---------- endpoints ---------- */

    @PostMapping("/lab-works")
    public ResponseEntity<?> createWork(@Valid @RequestBody Dtos.LabWorkRequest request,
                                        Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gateDeskWrite(authentication);
        if (denied != null) {
            return denied;
        }
        Patient patient = patientOrNull(request.patientId());
        if (patient == null) {
            return patientNotFound();
        }
        if (toothInvalid(request.toothFdi())) {
            return invalidTooth();
        }
        try {
            TreatmentPlan plan = null;
            TreatmentStage stage = null;
            if (request.planId() != null) {
                plan = planService.planOrThrow(request.planId());
                if (!plan.getPatient().getId().equals(patient.getId())) {
                    return patientMismatch();
                }
            }
            if (request.stageId() != null) {
                stage = planService.stageOrThrow(request.stageId());
                if (!stage.getPlan().getPatient().getId().equals(patient.getId())) {
                    return patientMismatch();
                }
                if (plan != null && !stage.getPlan().getId().equals(plan.getId())) {
                    return patientMismatch();
                }
            }
            LabWork work = labService.create(actor(authentication), patient, plan, stage,
                    request.labName(), request.workDescription(), request.toothFdi(),
                    request.sentDate(), request.expectedDate(), request.notes());
            audit(authentication, httpRequest, "LAB_CREATE",
                    "labwork:" + work.getId() + " patient:" + patient.getId());
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(workDto(labService.workOrThrow(work.getId())));
        } catch (DentalException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }

    @GetMapping("/lab-works")
    public ResponseEntity<?> listWorks(@RequestParam(required = false) String status,
                                       @RequestParam(required = false) Long patientId,
                                       @RequestParam(required = false) String lab) {
        ResponseEntity<?> denied = gateModule();
        if (denied != null) {
            return denied;
        }
        List<LabWork> works = patientId != null
                ? labService.worksOfPatient(patientId) : labService.allWorks();
        return ResponseEntity.ok(filter(works, status, lab));
    }

    @GetMapping("/patients/{patientId}/lab-works")
    public ResponseEntity<?> listPatientWorks(@PathVariable Long patientId) {
        ResponseEntity<?> denied = gateModule();
        if (denied != null) {
            return denied;
        }
        if (patientOrNull(patientId) == null) {
            return patientNotFound();
        }
        return ResponseEntity.ok(labService.worksOfPatient(patientId).stream()
                .map(this::workDto).toList());
    }

    @PutMapping("/lab-works/{workId}")
    public ResponseEntity<?> updateWork(@PathVariable Long workId,
                                        @Valid @RequestBody Dtos.LabWorkUpdateRequest request,
                                        Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gateDeskWrite(authentication);
        if (denied != null) {
            return denied;
        }
        if (toothInvalid(request.toothFdi())) {
            return invalidTooth();
        }
        try {
            LabWork work = labService.update(labService.workOrThrow(workId),
                    request.labName(), request.workDescription(), request.toothFdi(),
                    request.sentDate(), request.expectedDate(), request.notes());
            audit(authentication, httpRequest, "LAB_UPDATE", "labwork:" + work.getId());
            return ResponseEntity.ok(workDto(labService.workOrThrow(work.getId())));
        } catch (DentalException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }

    @PostMapping("/lab-works/{workId}/receive")
    public ResponseEntity<?> receiveWork(@PathVariable Long workId,
                                         @RequestBody(required = false) Dtos.LabWorkReceiveRequest request,
                                         Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gateDeskWrite(authentication);
        if (denied != null) {
            return denied;
        }
        try {
            LocalDate received = request != null && request.receivedDate() != null
                    ? request.receivedDate() : LocalDate.now();
            LabWork work = labService.receive(labService.workOrThrow(workId), received);
            audit(authentication, httpRequest, "LAB_RECEIVE", "labwork:" + work.getId());
            return ResponseEntity.ok(workDto(labService.workOrThrow(work.getId())));
        } catch (DentalException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }

    @DeleteMapping("/lab-works/{workId}")
    public ResponseEntity<?> deleteWork(@PathVariable Long workId,
                                        Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gateDoctor(authentication);
        if (denied != null) {
            return denied;
        }
        try {
            LabWork work = labService.workOrThrow(workId);
            Long patientId = work.getPatient().getId();
            labService.delete(work);
            audit(authentication, httpRequest, "LAB_DELETE",
                    "labwork:" + workId + " patient:" + patientId);
            return ResponseEntity.ok(Map.of("deleted", true, "workId", workId));
        } catch (DentalException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }
}
