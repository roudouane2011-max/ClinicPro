package com.clinicpro.api;

import com.clinicpro.audit.AuditService;
import com.clinicpro.cash.CashException;
import com.clinicpro.dental.DentalException;
import com.clinicpro.dental.DentalPlanService;
import com.clinicpro.dental.FdiTeeth;
import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.ModuleLicence;
import com.clinicpro.domain.Patient;
import com.clinicpro.domain.Payment;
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

import java.util.List;
import java.util.Map;

/**
 * Dental module — treatment plans (Phase 2, Item D2, spec §2 «خطط علاج
 * بمراحل وأسعار وأقساط مرتبطة بالصندوق»).
 *
 * Gates, in this order, on EVERY endpoint, enforced here in the core:
 *  1. Module licence: DENTAL must be enabled, otherwise 403 MODULE_DISABLED
 *     — even for the doctor (ModuleGuard, reused from Item D1).
 *  2. Role: plans are DOCTOR-managed (create/edit/bill/complete/cancel are
 *     doctor-only, 403 DOCTOR_ONLY). READS are open to DOCTOR + RECEPTION —
 *     the desk runs the till and needs the amounts (the Item 7 reports
 *     reasoning); ASSISTANT gets 403 DOCTOR_OR_RECEPTION_ONLY on reads too.
 *
 * All money rules live in DentalPlanService / CashRegisterService; this
 * controller stays non-transactional like the rest of the codebase
 * (REQUIRES_NEW audit + single-file SQLite).
 *
 * Audit actions (PLAN_* family): PLAN_CREATE, PLAN_UPDATE, PLAN_COMPLETE,
 * PLAN_CANCEL, PLAN_STAGE_CREATE, PLAN_STAGE_UPDATE, PLAN_STAGE_DELETE,
 * PLAN_STAGE_DONE, PLAN_STAGE_BILL.
 */
@RestController
@RequestMapping("/api/dental")
public class DentalPlanController {

    private final ModuleGuard moduleGuard;
    private final DentalPlanService planService;
    private final PatientRepository patientRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public DentalPlanController(ModuleGuard moduleGuard,
                                DentalPlanService planService,
                                PatientRepository patientRepository,
                                UserRepository userRepository,
                                AuditService auditService) {
        this.moduleGuard = moduleGuard;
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

    /** Module gate first, then the doctor-only write gate. Null = allowed. */
    private ResponseEntity<?> gateWrite(Authentication authentication) {
        if (!moduleGuard.isEnabled(ModuleLicence.ModuleCode.DENTAL)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "MODULE_DISABLED", "module", "DENTAL"));
        }
        if (!hasRole(authentication, "DOCTOR")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "DOCTOR_ONLY"));
        }
        return null;
    }

    /** Module gate first, then the doctor-or-reception read gate. Null = allowed. */
    private ResponseEntity<?> gateRead(Authentication authentication) {
        if (!moduleGuard.isEnabled(ModuleLicence.ModuleCode.DENTAL)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "MODULE_DISABLED", "module", "DENTAL"));
        }
        if (!hasRole(authentication, "DOCTOR") && !hasRole(authentication, "RECEPTION")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "DOCTOR_OR_RECEPTION_ONLY"));
        }
        return null;
    }

    private Patient patientOrNull(Long patientId) {
        return patientRepository.findByIdAndDeletedAtIsNull(patientId).orElse(null);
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

    /** Optional plan tooth: when present it must be a real FDI number (either dentition). */
    private boolean toothInvalid(Integer toothFdi) {
        return toothFdi != null && !FdiTeeth.ADULT.contains(toothFdi) && !FdiTeeth.CHILD.contains(toothFdi);
    }

    private static ResponseEntity<?> invalidTooth() {
        return ResponseEntity.badRequest().body(Map.of("error", "INVALID_TOOTH"));
    }

    /* ---------- DTO assembly (derived money — computed per read) ---------- */

    private Dtos.TreatmentStageDto stageDto(TreatmentStage stage) {
        long collected = planService.collectedOf(stage.getId());
        long remaining = stage.getStatus() == TreatmentStage.StageStatus.BILLED
                ? Math.max(0, stage.getPriceDzd() - collected) : 0;
        return new Dtos.TreatmentStageDto(stage.getId(), stage.getPlan().getId(), stage.getSeq(),
                stage.getTitle(), stage.getPriceDzd(), stage.getStatus().name(),
                planService.paymentStateOf(stage), collected, remaining,
                stage.getCreatedAt(), stage.getUpdatedAt());
    }

    private Dtos.TreatmentPlanDto planDto(TreatmentPlan plan) {
        List<TreatmentStage> stages = planService.stagesOf(plan.getId());
        long[] totals = planService.totalsOf(stages);
        List<Dtos.TreatmentStageDto> stageDtos = stages.stream().map(this::stageDto).toList();
        return new Dtos.TreatmentPlanDto(plan.getId(), plan.getPatient().getId(), plan.getTitle(),
                plan.getToothFdi(), plan.getStatus().name(), plan.getCreatedBy(),
                totals[0], totals[1], totals[2], totals[3], stageDtos,
                plan.getCreatedAt(), plan.getUpdatedAt());
    }

    /* ---------- plans ---------- */

    @PostMapping("/patients/{patientId}/plans")
    public ResponseEntity<?> createPlan(@PathVariable Long patientId,
                                        @Valid @RequestBody Dtos.TreatmentPlanRequest request,
                                        Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gateWrite(authentication);
        if (denied != null) {
            return denied;
        }
        Patient patient = patientOrNull(patientId);
        if (patient == null) {
            return patientNotFound();
        }
        if (toothInvalid(request.toothFdi())) {
            return invalidTooth();
        }
        TreatmentPlan plan = planService.createPlan(actor(authentication), patient,
                request.title(), request.toothFdi());
        audit(authentication, httpRequest, "PLAN_CREATE", "plan:" + plan.getId());
        // Re-read full (patient fetched) for the DTO.
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(planDto(planService.planOrThrow(plan.getId())));
    }

    @GetMapping("/patients/{patientId}/plans")
    public ResponseEntity<?> listPlans(@PathVariable Long patientId, Authentication authentication) {
        ResponseEntity<?> denied = gateRead(authentication);
        if (denied != null) {
            return denied;
        }
        if (patientOrNull(patientId) == null) {
            return patientNotFound();
        }
        List<TreatmentPlan> plans = planService.plansOfPatient(patientId);
        return ResponseEntity.ok(plans.stream().map(this::planDto).toList());
    }

    @GetMapping("/plans/{planId}")
    public ResponseEntity<?> getPlan(@PathVariable Long planId, Authentication authentication) {
        ResponseEntity<?> denied = gateRead(authentication);
        if (denied != null) {
            return denied;
        }
        try {
            return ResponseEntity.ok(planDto(planService.planOrThrow(planId)));
        } catch (DentalException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }

    @PutMapping("/plans/{planId}")
    public ResponseEntity<?> updatePlan(@PathVariable Long planId,
                                        @Valid @RequestBody Dtos.TreatmentPlanRequest request,
                                        Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gateWrite(authentication);
        if (denied != null) {
            return denied;
        }
        if (toothInvalid(request.toothFdi())) {
            return invalidTooth();
        }
        try {
            TreatmentPlan plan = planService.updatePlan(planService.planOrThrow(planId),
                    request.title(), request.toothFdi());
            audit(authentication, httpRequest, "PLAN_UPDATE", "plan:" + plan.getId());
            return ResponseEntity.ok(planDto(planService.planOrThrow(plan.getId())));
        } catch (DentalException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }

    @PostMapping("/plans/{planId}/complete")
    public ResponseEntity<?> completePlan(@PathVariable Long planId,
                                          Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gateWrite(authentication);
        if (denied != null) {
            return denied;
        }
        try {
            TreatmentPlan plan = planService.completePlan(planService.planOrThrow(planId));
            audit(authentication, httpRequest, "PLAN_COMPLETE", "plan:" + plan.getId());
            return ResponseEntity.ok(planDto(planService.planOrThrow(plan.getId())));
        } catch (DentalException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }

    @PostMapping("/plans/{planId}/cancel")
    public ResponseEntity<?> cancelPlan(@PathVariable Long planId,
                                        Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gateWrite(authentication);
        if (denied != null) {
            return denied;
        }
        try {
            TreatmentPlan plan = planService.cancelPlan(planService.planOrThrow(planId));
            audit(authentication, httpRequest, "PLAN_CANCEL", "plan:" + plan.getId());
            return ResponseEntity.ok(planDto(planService.planOrThrow(plan.getId())));
        } catch (DentalException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }

    /* ---------- stages ---------- */

    @PostMapping("/plans/{planId}/stages")
    public ResponseEntity<?> addStage(@PathVariable Long planId,
                                      @Valid @RequestBody Dtos.TreatmentStageRequest request,
                                      Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gateWrite(authentication);
        if (denied != null) {
            return denied;
        }
        try {
            TreatmentStage stage = planService.addStage(planService.planOrThrow(planId),
                    request.title(), request.priceDzd());
            audit(authentication, httpRequest, "PLAN_STAGE_CREATE",
                    "plan:" + planId + " stage:" + stage.getId());
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(stageDto(planService.stageOrThrow(stage.getId())));
        } catch (DentalException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }

    @PutMapping("/stages/{stageId}")
    public ResponseEntity<?> updateStage(@PathVariable Long stageId,
                                         @Valid @RequestBody Dtos.TreatmentStageRequest request,
                                         Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gateWrite(authentication);
        if (denied != null) {
            return denied;
        }
        try {
            TreatmentStage stage = planService.updateStage(planService.stageOrThrow(stageId),
                    request.title(), request.priceDzd());
            audit(authentication, httpRequest, "PLAN_STAGE_UPDATE", "stage:" + stage.getId());
            return ResponseEntity.ok(stageDto(planService.stageOrThrow(stage.getId())));
        } catch (DentalException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }

    @DeleteMapping("/stages/{stageId}")
    public ResponseEntity<?> deleteStage(@PathVariable Long stageId,
                                         Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gateWrite(authentication);
        if (denied != null) {
            return denied;
        }
        try {
            TreatmentStage stage = planService.stageOrThrow(stageId);
            Long planId = stage.getPlan().getId();
            planService.deleteStage(stage);
            audit(authentication, httpRequest, "PLAN_STAGE_DELETE",
                    "plan:" + planId + " stage:" + stageId);
            return ResponseEntity.ok(Map.of("deleted", true, "stageId", stageId));
        } catch (DentalException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }

    @PostMapping("/stages/{stageId}/done")
    public ResponseEntity<?> markDone(@PathVariable Long stageId,
                                      Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gateWrite(authentication);
        if (denied != null) {
            return denied;
        }
        try {
            TreatmentStage stage = planService.markDone(planService.stageOrThrow(stageId));
            audit(authentication, httpRequest, "PLAN_STAGE_DONE", "stage:" + stage.getId());
            return ResponseEntity.ok(stageDto(planService.stageOrThrow(stage.getId())));
        } catch (DentalException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }

    @PostMapping("/stages/{stageId}/bill")
    public ResponseEntity<?> billStage(@PathVariable Long stageId,
                                       Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gateWrite(authentication);
        if (denied != null) {
            return denied;
        }
        try {
            TreatmentStage stage = planService.stageOrThrow(stageId);
            Payment due = planService.billStage(actor(authentication), stage);
            audit(authentication, httpRequest, "PLAN_STAGE_BILL",
                    "stage:" + stageId + " payment:" + due.getId() + " receipt:" + due.getReceiptNo());
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(new Dtos.StageBillResultDto(stageId, due.getId(), due.getReceiptNo(),
                            due.getReceiptYear(), due.getAmountDue(), due.getAmountPaid()));
        } catch (DentalException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        } catch (CashException e) {
            // DAY_CLOSED from the till — same body style as the cash endpoints.
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }
}
