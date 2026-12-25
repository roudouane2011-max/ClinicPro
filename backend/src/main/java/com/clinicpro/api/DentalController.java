package com.clinicpro.api;

import com.clinicpro.audit.AuditService;
import com.clinicpro.dental.FdiTeeth;
import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.DentalProfile;
import com.clinicpro.domain.ModuleLicence;
import com.clinicpro.domain.Patient;
import com.clinicpro.domain.ToothCondition;
import com.clinicpro.domain.ToothState;
import com.clinicpro.domain.ToothStateHistory;
import com.clinicpro.module.ModuleGuard;
import com.clinicpro.repo.DentalProfileRepository;
import com.clinicpro.repo.PatientRepository;
import com.clinicpro.repo.ToothStateHistoryRepository;
import com.clinicpro.repo.ToothStateRepository;
import com.clinicpro.repo.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Dental module — interactive FDI tooth chart (Phase 2, Item D1, spec §2).
 *
 * Two gates, in this order, on EVERY endpoint, enforced here in the core:
 *  1. Module licence: the DENTAL flag must be enabled, otherwise 403
 *     MODULE_DISABLED — even for the doctor (ModuleGuard).
 *  2. Role: the chart is clinical content (Law 18-11 art. 24 secrecy, same
 *     rule as the consultation sheet) — DOCTOR only; reception and assistant
 *     get 403 DOCTOR_ONLY on reads and writes alike.
 *
 * State model: tooth_states holds the CURRENT state per (patient, tooth);
 * tooth_state_history is append-only and records every change, with
 * new_condition = null representing a CLEARED tooth (the current row is
 * deleted). Switching the profile dentition never deletes states; chart
 * reads filter by the current dentition's FDI set.
 *
 * Every write is audited (DENTAL_CHART_UPDATE). No @Transactional on this
 * controller — AuditService writes REQUIRES_NEW and SQLite would lock.
 */
@RestController
@RequestMapping("/api/dental/patients/{patientId}")
public class DentalController {

    private final ModuleGuard moduleGuard;
    private final PatientRepository patientRepository;
    private final DentalProfileRepository profileRepository;
    private final ToothStateRepository stateRepository;
    private final ToothStateHistoryRepository historyRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public DentalController(ModuleGuard moduleGuard,
                            PatientRepository patientRepository,
                            DentalProfileRepository profileRepository,
                            ToothStateRepository stateRepository,
                            ToothStateHistoryRepository historyRepository,
                            UserRepository userRepository,
                            AuditService auditService) {
        this.moduleGuard = moduleGuard;
        this.patientRepository = patientRepository;
        this.profileRepository = profileRepository;
        this.stateRepository = stateRepository;
        this.historyRepository = historyRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    /* ---------- gates & helpers ---------- */

    private ResponseEntity<?> gate(Authentication authentication) {
        if (!moduleGuard.isEnabled(ModuleLicence.ModuleCode.DENTAL)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "MODULE_DISABLED", "module", "DENTAL"));
        }
        boolean doctor = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_DOCTOR".equals(a.getAuthority()));
        if (!doctor) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "DOCTOR_ONLY"));
        }
        return null;
    }

    private Patient patientOrNull(Long patientId) {
        return patientRepository.findByIdAndDeletedAtIsNull(patientId).orElse(null);
    }

    private static ResponseEntity<?> patientNotFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "PATIENT_NOT_FOUND"));
    }

    private DentalProfile.Dentition dentitionOf(Long patientId) {
        return profileRepository.findByPatientId(patientId)
                .map(DentalProfile::getDentition)
                .orElse(DentalProfile.Dentition.ADULT);
    }

    private AppUser actor(Authentication authentication) {
        return userRepository.findByUsername(authentication.getName()).orElse(null);
    }

    private void audit(Authentication authentication, HttpServletRequest request,
                       Long patientId, String targetSuffix) {
        AppUser actor = actor(authentication);
        auditService.log(actor != null ? actor.getId() : null, authentication.getName(),
                "DENTAL_CHART_UPDATE", "patient:" + patientId + targetSuffix, request, true);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /* ---------- chart ---------- */

    @GetMapping("/chart")
    public ResponseEntity<?> chart(@PathVariable Long patientId, Authentication authentication) {
        ResponseEntity<?> denied = gate(authentication);
        if (denied != null) {
            return denied;
        }
        if (patientOrNull(patientId) == null) {
            return patientNotFound();
        }
        DentalProfile.Dentition dentition = dentitionOf(patientId);
        Set<Integer> fdiSet = FdiTeeth.forDentition(dentition);
        List<Dtos.ToothStateDto> states = stateRepository.findByPatientIdOrderByToothFdiAsc(patientId)
                .stream()
                .filter(s -> fdiSet.contains(s.getToothFdi()))
                .map(Dtos.ToothStateDto::from)
                .toList();
        return ResponseEntity.ok(new Dtos.DentalChartDto(patientId, dentition.name(), states));
    }

    @PutMapping("/profile")
    public ResponseEntity<?> profile(@PathVariable Long patientId,
                                     @Valid @RequestBody Dtos.DentalProfileRequest request,
                                     Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gate(authentication);
        if (denied != null) {
            return denied;
        }
        Patient patient = patientOrNull(patientId);
        if (patient == null) {
            return patientNotFound();
        }
        DentalProfile.Dentition dentition;
        try {
            dentition = DentalProfile.Dentition.valueOf(request.dentition().trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", "INVALID_DENTITION"));
        }
        DentalProfile profile = profileRepository.findByPatientId(patientId).orElse(null);
        boolean created = profile == null;
        if (created) {
            profile = new DentalProfile();
            profile.setPatient(patient);
        }
        profile.setDentition(dentition);
        profileRepository.save(profile);
        audit(authentication, httpRequest, patientId, "/profile");
        return ResponseEntity.status(created ? HttpStatus.CREATED : HttpStatus.OK)
                .body(new Dtos.DentalProfileDto(patientId, dentition.name()));
    }

    @PutMapping("/teeth/{fdi}")
    public ResponseEntity<?> setTooth(@PathVariable Long patientId, @PathVariable int fdi,
                                      @Valid @RequestBody Dtos.ToothStateRequest request,
                                      Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gate(authentication);
        if (denied != null) {
            return denied;
        }
        Patient patient = patientOrNull(patientId);
        if (patient == null) {
            return patientNotFound();
        }
        ToothCondition condition;
        try {
            condition = ToothCondition.valueOf(request.condition().trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", "INVALID_CONDITION"));
        }
        DentalProfile.Dentition dentition = dentitionOf(patientId);
        if (!FdiTeeth.isValid(dentition, fdi)) {
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "INVALID_TOOTH_FOR_DENTITION", "dentition", dentition.name()));
        }
        AppUser actor = actor(authentication);
        Long actorId = actor != null ? actor.getId() : null;

        ToothState state = stateRepository.findByPatientIdAndToothFdi(patientId, fdi).orElse(null);
        boolean created = state == null;
        ToothCondition old = created ? null : state.getCondition();
        if (created) {
            state = new ToothState();
            state.setPatient(patient);
            state.setToothFdi(fdi);
        }
        state.setCondition(condition);
        state.setNote(blankToNull(request.note()));
        state.setUpdatedBy(actorId);
        stateRepository.save(state);

        ToothStateHistory history = new ToothStateHistory();
        history.setPatient(patient);
        history.setToothFdi(fdi);
        history.setOldCondition(old);
        history.setNewCondition(condition);
        history.setNote(state.getNote());
        history.setChangedBy(actorId);
        historyRepository.save(history);

        audit(authentication, httpRequest, patientId, "/tooth:" + fdi);
        return ResponseEntity.status(created ? HttpStatus.CREATED : HttpStatus.OK)
                .body(Dtos.ToothStateDto.from(state));
    }

    @DeleteMapping("/teeth/{fdi}")
    public ResponseEntity<?> clearTooth(@PathVariable Long patientId, @PathVariable int fdi,
                                        Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gate(authentication);
        if (denied != null) {
            return denied;
        }
        Patient patient = patientOrNull(patientId);
        if (patient == null) {
            return patientNotFound();
        }
        ToothState state = stateRepository.findByPatientIdAndToothFdi(patientId, fdi).orElse(null);
        if (state == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "TOOTH_STATE_NOT_FOUND"));
        }
        AppUser actor = actor(authentication);
        Long actorId = actor != null ? actor.getId() : null;

        ToothStateHistory history = new ToothStateHistory();
        history.setPatient(patient);
        history.setToothFdi(fdi);
        history.setOldCondition(state.getCondition());
        history.setNewCondition(null); // CLEARED
        history.setNote(null);
        history.setChangedBy(actorId);
        historyRepository.save(history);
        stateRepository.delete(state);

        audit(authentication, httpRequest, patientId, "/tooth:" + fdi + "/clear");
        return ResponseEntity.ok(Map.of("cleared", true, "toothFdi", fdi));
    }

    @GetMapping("/history")
    public ResponseEntity<?> history(@PathVariable Long patientId,
                                     @RequestParam(required = false) Integer tooth,
                                     Authentication authentication) {
        ResponseEntity<?> denied = gate(authentication);
        if (denied != null) {
            return denied;
        }
        if (patientOrNull(patientId) == null) {
            return patientNotFound();
        }
        List<ToothStateHistory> rows = tooth != null
                ? historyRepository.findByPatientIdAndToothFdiOrderByIdDesc(patientId, tooth)
                : historyRepository.findByPatientIdOrderByIdDesc(patientId);
        List<Dtos.ToothHistoryDto> body = rows.stream()
                .map(h -> Dtos.ToothHistoryDto.from(h, nameOf(h.getChangedBy())))
                .toList();
        return ResponseEntity.ok(body);
    }

    private String nameOf(Long userId) {
        if (userId == null) {
            return null;
        }
        return userRepository.findById(userId).map(AppUser::getFullName).orElse(null);
    }
}
