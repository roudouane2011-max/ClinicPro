package com.clinicpro.api;

import com.clinicpro.access.MedicalAccessService;
import com.clinicpro.audit.AuditService;
import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.ConsultationSheet;
import com.clinicpro.domain.MedicalAccessGrant;
import com.clinicpro.domain.ModuleLicence;
import com.clinicpro.module.ModuleGuard;
import com.clinicpro.repo.UserRepository;
import com.clinicpro.specialty.ConsultationSheetService;
import com.clinicpro.specialty.SpecialtyException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Filled specialty sheets on a consultation (Phase 4, Item S2, spec §2
 * «وحدة التخصصات»). A filled sheet is consultation CONTENT — the same
 * secrecy class as the general consultation sheet (spec §5, Law 18-11
 * art. 24) — so every verb is doctor-only.
 *
 * Gates, in this order, on EVERY endpoint, enforced here in the core:
 *  1. Module licence: SPECIALTIES must be enabled, otherwise 403
 *     MODULE_DISABLED — even for the doctor and even for granted staff
 *     (ModuleGuard). Filled data follows the same licence model as the
 *     dental chart: with the module off, it is not served at all.
 *  2. Role: writes are DOCTOR only (403 DOCTOR_ONLY). READS follow the
 *     spec's explicit-permission exception: the doctor, or a staff user
 *     holding an ACTIVE grant (MedicalAccessService) — and a granted read
 *     is audited as SHEET_VIEW with the grant id in the target. Without a
 *     grant, reception and assistant never receive filled values — the
 *     patient-history endpoint does not embed them either.
 *
 * No @Transactional on this controller — AuditService writes REQUIRES_NEW
 * and SQLite would lock (Items 1–3 lesson); transactions live in
 * ConsultationSheetService.
 *
 * Audit actions: SHEET_FILL, SHEET_FILL_UPDATE, SHEET_FILL_DELETE
 * (target names the consultation, per the item brief).
 */
@RestController
@RequestMapping("/api/consultations/{consultationId}/sheets")
public class ConsultationSheetController {

    private final ModuleGuard moduleGuard;
    private final ConsultationSheetService fillService;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final MedicalAccessService medicalAccess;

    public ConsultationSheetController(ModuleGuard moduleGuard,
                                       ConsultationSheetService fillService,
                                       UserRepository userRepository,
                                       AuditService auditService,
                                       MedicalAccessService medicalAccess) {
        this.moduleGuard = moduleGuard;
        this.fillService = fillService;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.medicalAccess = medicalAccess;
    }

    /* ---------- gates & helpers ---------- */

    private ResponseEntity<?> moduleGate() {
        if (!moduleGuard.isEnabled(ModuleLicence.ModuleCode.SPECIALTIES)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "MODULE_DISABLED", "module", "SPECIALTIES"));
        }
        return null;
    }

    private static boolean isDoctor(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_DOCTOR".equals(a.getAuthority()));
    }

    /** Write gate: module, then DOCTOR only. Null = allowed. */
    private ResponseEntity<?> gate(Authentication authentication) {
        ResponseEntity<?> denied = moduleGate();
        if (denied != null) {
            return denied;
        }
        if (!isDoctor(authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "DOCTOR_ONLY"));
        }
        return null;
    }

    /** Read gate: module, then doctor OR an active explicit grant. Null = allowed. */
    private ResponseEntity<?> gateRead(Authentication authentication) {
        ResponseEntity<?> denied = moduleGate();
        if (denied != null) {
            return denied;
        }
        if (!medicalAccess.canViewMedicalContent(authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "DOCTOR_ONLY"));
        }
        return null;
    }

    private void audit(Authentication authentication, HttpServletRequest request,
                       String action, String target) {
        AppUser actor = userRepository.findByUsername(authentication.getName()).orElse(null);
        auditService.log(actor != null ? actor.getId() : null, authentication.getName(),
                action, target, request, true);
    }

    /* ---------- endpoints ---------- */

    @GetMapping
    public ResponseEntity<?> list(@PathVariable Long consultationId, Authentication authentication,
                                  HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gateRead(authentication);
        if (denied != null) {
            return denied;
        }
        try {
            List<Dtos.ConsultationSheetDto> entries = fillService.entriesFor(consultationId).stream()
                    .map(fillService::entryDto).toList();
            if (!isDoctor(authentication)) {
                // Granted staff read: recorded with the grant id (Law 18-07).
                MedicalAccessGrant grant = medicalAccess.activeGrant(authentication).orElse(null);
                if (grant != null) {
                    audit(authentication, httpRequest, "SHEET_VIEW",
                            "consultation:" + consultationId + " grant:" + grant.getId());
                }
            }
            return ResponseEntity.ok(entries);
        } catch (SpecialtyException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }

    @PostMapping
    public ResponseEntity<?> fill(@PathVariable Long consultationId,
                                  @Valid @RequestBody Dtos.SheetFillRequest request,
                                  Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gate(authentication);
        if (denied != null) {
            return denied;
        }
        try {
            ConsultationSheet entry = fillService.fill(
                    consultationId, request.sheetId(), request.values());
            audit(authentication, httpRequest, "SHEET_FILL",
                    "consultation:" + consultationId + " sheet:" + request.sheetId()
                            + " entry:" + entry.getId());
            return ResponseEntity.status(HttpStatus.CREATED).body(fillService.entryDto(entry));
        } catch (SpecialtyException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }

    @PutMapping("/{entryId}")
    public ResponseEntity<?> update(@PathVariable Long consultationId, @PathVariable Long entryId,
                                    @RequestBody Dtos.SheetFillUpdateRequest request,
                                    Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gate(authentication);
        if (denied != null) {
            return denied;
        }
        try {
            ConsultationSheet entry = fillService.entryOrThrow(consultationId, entryId);
            ConsultationSheet updated = fillService.updateValues(
                    entry, request != null ? request.values() : null);
            audit(authentication, httpRequest, "SHEET_FILL_UPDATE",
                    "consultation:" + consultationId + " entry:" + entryId);
            return ResponseEntity.ok(fillService.entryDto(updated));
        } catch (SpecialtyException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }

    @DeleteMapping("/{entryId}")
    public ResponseEntity<?> delete(@PathVariable Long consultationId, @PathVariable Long entryId,
                                    Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gate(authentication);
        if (denied != null) {
            return denied;
        }
        try {
            ConsultationSheet entry = fillService.entryOrThrow(consultationId, entryId);
            fillService.deleteEntry(entry);
            audit(authentication, httpRequest, "SHEET_FILL_DELETE",
                    "consultation:" + consultationId + " entry:" + entryId);
            return ResponseEntity.ok(Map.of("deleted", true, "entryId", entryId));
        } catch (SpecialtyException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }
}
