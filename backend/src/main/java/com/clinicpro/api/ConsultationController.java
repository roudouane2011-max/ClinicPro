package com.clinicpro.api;

import com.clinicpro.access.MedicalAccessService;
import com.clinicpro.audit.AuditService;
import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.Consultation;
import com.clinicpro.domain.MedicalAccessGrant;
import com.clinicpro.domain.Visit;
import com.clinicpro.repo.ConsultationRepository;
import com.clinicpro.repo.UserRepository;
import com.clinicpro.repo.VisitRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * General consultation sheet (Item 4, spec §2 Core-3).
 *
 * Writes are DOCTOR-ONLY, enforced HERE in the core: the sheet is medical
 * content under the spec's secrecy rule (Core-6 / Law 18-11 art. 24).
 * READS follow the same rule with the spec's one exception, modelled in
 * the post-plan «الإذن الصريح» item: a staff user holding an ACTIVE
 * explicit grant (MedicalAccessService) may READ the sheet; every such
 * read is audited as CONSULTATION_VIEW with the grant id in the target.
 * Without a grant, reception and assistant get 403 on every verb.
 *
 * One sheet per visit: POST creates (409 when one already exists), PUT is an
 * upsert keyed by the visit (creates when absent, updates the same row).
 * Writing is allowed while the visit is IN_CONSULT or DONE (the doctor may
 * finish notes after ending the visit); CANCELLED / NO_SHOW / BOOKED /
 * WAITING visits reject writes with 400.
 *
 * Every successful save is audited (CONSULTATION_SAVE) and every successful
 * read is audited (CONSULTATION_VIEW). No @Transactional on this controller —
 * AuditService writes REQUIRES_NEW and SQLite would lock (Items 1–3 lesson).
 */
@RestController
@RequestMapping("/api/visits/{visitId}/consultation")
public class ConsultationController {

    private final ConsultationRepository consultationRepository;
    private final VisitRepository visitRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final MedicalAccessService medicalAccess;

    public ConsultationController(ConsultationRepository consultationRepository,
                                  VisitRepository visitRepository,
                                  UserRepository userRepository,
                                  AuditService auditService,
                                  MedicalAccessService medicalAccess) {
        this.consultationRepository = consultationRepository;
        this.visitRepository = visitRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.medicalAccess = medicalAccess;
    }

    private boolean isDoctor(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_DOCTOR".equals(a.getAuthority()));
    }

    private AppUser actor(Authentication authentication) {
        return userRepository.findByUsername(authentication.getName()).orElse(null);
    }

    private void audit(Authentication authentication, HttpServletRequest request,
                       String action, Long visitId) {
        auditTarget(authentication, request, action, "visit:" + visitId);
    }

    private void auditTarget(Authentication authentication, HttpServletRequest request,
                             String action, String target) {
        AppUser actor = actor(authentication);
        auditService.log(actor != null ? actor.getId() : null, authentication.getName(),
                action, target, request, true);
    }

    private static ResponseEntity<?> doctorOnly() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "DOCTOR_ONLY"));
    }

    private static ResponseEntity<?> visitNotFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "VISIT_NOT_FOUND"));
    }

    private boolean writableState(Visit visit) {
        return visit.getStatus() == Visit.VisitStatus.IN_CONSULT
                || visit.getStatus() == Visit.VisitStatus.DONE;
    }

    @GetMapping
    public ResponseEntity<?> get(@PathVariable Long visitId, Authentication authentication,
                                 HttpServletRequest httpRequest) {
        // Read gate: the doctor, or a staff user with an ACTIVE explicit
        // grant (checked per request — a revocation bites on the next call).
        boolean doctor = isDoctor(authentication);
        MedicalAccessGrant grant = null;
        if (!doctor) {
            grant = medicalAccess.activeGrant(authentication).orElse(null);
            if (grant == null) {
                return doctorOnly();
            }
        }
        Visit visit = visitRepository.findByIdWithPatient(visitId).orElse(null);
        if (visit == null) {
            return visitNotFound();
        }
        Consultation sheet = consultationRepository.findByVisitId(visitId).orElse(null);
        if (sheet == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "NO_CONSULTATION"));
        }
        if (doctor) {
            audit(authentication, httpRequest, "CONSULTATION_VIEW", visitId);
        } else {
            // A granted read is recorded AS a granted read (Law 18-07 trail):
            // same action as the doctor's own views, grant id in the target.
            auditTarget(authentication, httpRequest, "CONSULTATION_VIEW",
                    "visit:" + visitId + " grant:" + grant.getId());
        }
        return ResponseEntity.ok(Dtos.ConsultationDto.from(sheet));
    }

    @PostMapping
    public ResponseEntity<?> create(@PathVariable Long visitId,
                                    @Valid @RequestBody Dtos.ConsultationRequest request,
                                    Authentication authentication, HttpServletRequest httpRequest) {
        if (!isDoctor(authentication)) {
            return doctorOnly();
        }
        Visit visit = visitRepository.findByIdWithPatient(visitId).orElse(null);
        if (visit == null) {
            return visitNotFound();
        }
        if (!writableState(visit)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of(
                    "error", "INVALID_VISIT_STATE", "status", String.valueOf(visit.getStatus())));
        }
        if (consultationRepository.existsByVisitId(visitId)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "CONSULTATION_EXISTS"));
        }
        Consultation sheet = new Consultation();
        sheet.setVisit(visit);
        sheet.setPatient(visit.getPatient());
        applyRequest(sheet, request);
        AppUser actor = actor(authentication);
        sheet.setDoctorId(actor != null ? actor.getId() : null);
        consultationRepository.save(sheet);
        audit(authentication, httpRequest, "CONSULTATION_SAVE", visitId);
        return ResponseEntity.status(HttpStatus.CREATED).body(Dtos.ConsultationDto.from(sheet));
    }

    @PutMapping
    public ResponseEntity<?> upsert(@PathVariable Long visitId,
                                    @Valid @RequestBody Dtos.ConsultationRequest request,
                                    Authentication authentication, HttpServletRequest httpRequest) {
        if (!isDoctor(authentication)) {
            return doctorOnly();
        }
        Visit visit = visitRepository.findByIdWithPatient(visitId).orElse(null);
        if (visit == null) {
            return visitNotFound();
        }
        if (!writableState(visit)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of(
                    "error", "INVALID_VISIT_STATE", "status", String.valueOf(visit.getStatus())));
        }
        Consultation sheet = consultationRepository.findByVisitId(visitId).orElse(null);
        boolean created = sheet == null;
        if (created) {
            sheet = new Consultation();
            sheet.setVisit(visit);
            sheet.setPatient(visit.getPatient());
        }
        applyRequest(sheet, request);
        AppUser actor = actor(authentication);
        sheet.setDoctorId(actor != null ? actor.getId() : null);
        consultationRepository.save(sheet);
        audit(authentication, httpRequest, "CONSULTATION_SAVE", visitId);
        return ResponseEntity.status(created ? HttpStatus.CREATED : HttpStatus.OK)
                .body(Dtos.ConsultationDto.from(sheet));
    }

    private void applyRequest(Consultation sheet, Dtos.ConsultationRequest request) {
        sheet.setComplaint(blankToNull(request.complaint()));
        sheet.setExamination(blankToNull(request.examination()));
        sheet.setDiagnosis(blankToNull(request.diagnosis()));
        sheet.setPlan(blankToNull(request.plan()));
        sheet.setTemperature(blankToNull(request.temperature()));
        sheet.setBloodPressure(blankToNull(request.bloodPressure()));
        sheet.setPulse(blankToNull(request.pulse()));
        sheet.setWeight(blankToNull(request.weight()));
        sheet.setHeight(blankToNull(request.height()));
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
