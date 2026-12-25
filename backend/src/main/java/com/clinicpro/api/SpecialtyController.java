package com.clinicpro.api;

import com.clinicpro.audit.AuditService;
import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.ModuleLicence;
import com.clinicpro.domain.SheetField;
import com.clinicpro.domain.SpecialtySheet;
import com.clinicpro.module.ModuleGuard;
import com.clinicpro.repo.UserRepository;
import com.clinicpro.specialty.SpecialtyException;
import com.clinicpro.specialty.SpecialtyService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Specialty sheets — DEFINITIONS and the doctor's field editor
 * (Phase 4, Item S1, spec §2 «وحدة التخصصات»). Filling a sheet against a
 * consultation is Item S2 and lives elsewhere; nothing here touches
 * patient data.
 *
 * Gates, in this order, on EVERY endpoint, enforced here in the core:
 *  1. Module licence: SPECIALTIES must be enabled, otherwise 403
 *     MODULE_DISABLED — even for the doctor (ModuleGuard).
 *  2. Role: sheet management is the DOCTOR's alone — reads included
 *     (reception / assistant get 403 DOCTOR_ONLY). What other roles may
 *     see of a sheet arrives with S2's filling flow, not here.
 *
 * Audit actions: SHEET_CREATE, SHEET_UPDATE, SHEET_DELETE, FIELD_CREATE,
 * FIELD_UPDATE (also used for reorder), FIELD_DELETE.
 */
@RestController
@RequestMapping("/api/specialties")
public class SpecialtyController {

    private final ModuleGuard moduleGuard;
    private final SpecialtyService specialtyService;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public SpecialtyController(ModuleGuard moduleGuard,
                               SpecialtyService specialtyService,
                               UserRepository userRepository,
                               AuditService auditService) {
        this.moduleGuard = moduleGuard;
        this.specialtyService = specialtyService;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    /* ---------- gates & helpers ---------- */

    /** Module gate, then the doctor-only gate. Null = allowed. */
    private ResponseEntity<?> gate(Authentication authentication) {
        if (!moduleGuard.isEnabled(ModuleLicence.ModuleCode.SPECIALTIES)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "MODULE_DISABLED", "module", "SPECIALTIES"));
        }
        boolean doctor = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_DOCTOR".equals(a.getAuthority()));
        if (!doctor) {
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

    /* ---------- sheets ---------- */

    @GetMapping("/sheets")
    public ResponseEntity<?> listSheets(Authentication authentication) {
        ResponseEntity<?> denied = gate(authentication);
        if (denied != null) {
            return denied;
        }
        List<Dtos.SpecialtySheetDto> sheets = specialtyService.allSheets().stream()
                .map(specialtyService::sheetDto).toList();
        return ResponseEntity.ok(sheets);
    }

    @PostMapping("/sheets")
    public ResponseEntity<?> createSheet(@Valid @RequestBody Dtos.SheetCreateRequest request,
                                         Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gate(authentication);
        if (denied != null) {
            return denied;
        }
        SpecialtySheet sheet = specialtyService.createSheet(request.nameAr(), request.nameFr());
        audit(authentication, httpRequest, "SHEET_CREATE",
                "sheet:" + sheet.getId() + " code:" + sheet.getCode());
        return ResponseEntity.status(HttpStatus.CREATED).body(specialtyService.sheetDto(sheet));
    }

    @PutMapping("/sheets/{sheetId}")
    public ResponseEntity<?> updateSheet(@PathVariable Long sheetId,
                                         @Valid @RequestBody Dtos.SheetUpdateRequest request,
                                         Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gate(authentication);
        if (denied != null) {
            return denied;
        }
        try {
            SpecialtySheet sheet = specialtyService.updateSheet(
                    specialtyService.sheetOrThrow(sheetId),
                    request.nameAr(), request.nameFr(), request.active());
            audit(authentication, httpRequest, "SHEET_UPDATE", "sheet:" + sheet.getId());
            return ResponseEntity.ok(specialtyService.sheetDto(sheet));
        } catch (SpecialtyException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }

    @DeleteMapping("/sheets/{sheetId}")
    public ResponseEntity<?> deleteSheet(@PathVariable Long sheetId,
                                         Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gate(authentication);
        if (denied != null) {
            return denied;
        }
        try {
            SpecialtySheet sheet = specialtyService.sheetOrThrow(sheetId);
            String code = sheet.getCode();
            specialtyService.deleteSheet(sheet);
            audit(authentication, httpRequest, "SHEET_DELETE",
                    "sheet:" + sheetId + " code:" + code);
            return ResponseEntity.ok(Map.of("deleted", true, "sheetId", sheetId));
        } catch (SpecialtyException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }

    /* ---------- fields ---------- */

    @PostMapping("/sheets/{sheetId}/fields")
    public ResponseEntity<?> createField(@PathVariable Long sheetId,
                                         @Valid @RequestBody Dtos.SheetFieldCreateRequest request,
                                         Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gate(authentication);
        if (denied != null) {
            return denied;
        }
        try {
            SpecialtySheet sheet = specialtyService.sheetOrThrow(sheetId);
            SheetField field = specialtyService.createField(sheet, request.key(), request.labelAr(),
                    request.labelFr(), request.type(), request.options(), request.unit(),
                    request.required());
            audit(authentication, httpRequest, "FIELD_CREATE",
                    "field:" + field.getId() + " sheet:" + sheetId);
            return ResponseEntity.status(HttpStatus.CREATED).body(specialtyService.fieldDto(field));
        } catch (SpecialtyException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }

    @PutMapping("/fields/{fieldId}")
    public ResponseEntity<?> updateField(@PathVariable Long fieldId,
                                         @Valid @RequestBody Dtos.SheetFieldUpdateRequest request,
                                         Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gate(authentication);
        if (denied != null) {
            return denied;
        }
        try {
            SheetField field = specialtyService.updateField(
                    specialtyService.fieldOrThrow(fieldId), request.key(), request.labelAr(),
                    request.labelFr(), request.type(), request.options(), request.unit(),
                    request.required(), request.sort());
            audit(authentication, httpRequest, "FIELD_UPDATE",
                    "field:" + field.getId() + " sheet:" + field.getSheet().getId());
            return ResponseEntity.ok(specialtyService.fieldDto(field));
        } catch (SpecialtyException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }

    @DeleteMapping("/fields/{fieldId}")
    public ResponseEntity<?> deleteField(@PathVariable Long fieldId,
                                         Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gate(authentication);
        if (denied != null) {
            return denied;
        }
        try {
            SheetField field = specialtyService.fieldOrThrow(fieldId);
            Long sheetId = field.getSheet().getId();
            specialtyService.deleteField(field);
            audit(authentication, httpRequest, "FIELD_DELETE",
                    "field:" + fieldId + " sheet:" + sheetId);
            return ResponseEntity.ok(Map.of("deleted", true, "fieldId", fieldId));
        } catch (SpecialtyException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }

    @PostMapping("/sheets/{sheetId}/fields/reorder")
    public ResponseEntity<?> reorderFields(@PathVariable Long sheetId,
                                           @Valid @RequestBody Dtos.SheetReorderRequest request,
                                           Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gate(authentication);
        if (denied != null) {
            return denied;
        }
        try {
            SpecialtySheet sheet = specialtyService.reorderFields(
                    specialtyService.sheetOrThrow(sheetId), request.fieldIds());
            audit(authentication, httpRequest, "FIELD_UPDATE", "sheet:" + sheetId + ":reorder");
            return ResponseEntity.ok(specialtyService.sheetDto(sheet));
        } catch (SpecialtyException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }
}
