package com.clinicpro.api;

import com.clinicpro.audit.AuditService;
import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.ClinicSetting;
import com.clinicpro.domain.Patient;
import com.clinicpro.domain.Visit;
import com.clinicpro.repo.ClinicSettingRepository;
import com.clinicpro.repo.PatientRepository;
import com.clinicpro.repo.UserRepository;
import com.clinicpro.repo.VisitRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Agenda + waiting-room queue in ONE flow (Item 3, spec §2 Core-2).
 *
 * Modelling notes:
 *  - BOOKED is the one addition to the spec's status list: the pre-arrival
 *    state of a booked appointment. Walk-ins are born WAITING.
 *  - QUEUE RULE: queue_no is a per-day sequence assigned when the patient
 *    ENTERS the waiting flow — at check-in (BOOKED -> WAITING) or at walk-in
 *    creation — as max(queue_no of that visit_date) + 1. Booking alone never
 *    consumes a queue number, so appointments and walk-ins share ONE sequence.
 *  - Starting the consultation (WAITING -> IN_CONSULT) and finishing it
 *    (IN_CONSULT -> DONE) are the doctor's acts, enforced HERE in the core:
 *    any other role gets 403. Marking NO_SHOW / CANCELLED is desk work and is
 *    open to every authenticated role.
 *  - Every status change is written to the audit log (action VISIT_STATUS).
 *
 * NOTE: no @Transactional here on purpose — AuditService writes in a
 * REQUIRES_NEW transaction, and an open controller-level transaction would
 * lock the SQLite file (SQLITE_BUSY). Repository calls are individually
 * transactional, as in Items 1–2.
 */
@RestController
@RequestMapping("/api/visits")
public class VisitController {

    private final VisitRepository visitRepository;
    private final PatientRepository patientRepository;
    private final ClinicSettingRepository settingRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final Object queueLock = new Object();

    public VisitController(VisitRepository visitRepository, PatientRepository patientRepository,
                           ClinicSettingRepository settingRepository, UserRepository userRepository,
                           AuditService auditService) {
        this.visitRepository = visitRepository;
        this.patientRepository = patientRepository;
        this.settingRepository = settingRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    private boolean isDoctor(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_DOCTOR".equals(a.getAuthority()));
    }

    private AppUser actor(Authentication authentication) {
        return userRepository.findByUsername(authentication.getName()).orElse(null);
    }

    private void auditStatus(Authentication authentication, HttpServletRequest request,
                             Visit visit, Visit.VisitStatus from, Visit.VisitStatus to) {
        AppUser actor = actor(authentication);
        auditService.log(actor != null ? actor.getId() : null, authentication.getName(),
                "VISIT_STATUS", "visit:" + visit.getId() + ":" + from + "->" + to, request, true);
    }

    /** Fee snapshot from clinic_settings.default_fee_dzd; null when unset or not numeric. */
    private Integer defaultFee() {
        ClinicSetting setting = settingRepository.findById("default_fee_dzd").orElse(null);
        if (setting == null || setting.getValue() == null || setting.getValue().isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(setting.getValue().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Patient requireActivePatient(Long patientId) {
        return patientRepository.findByIdAndDeletedAtIsNull(patientId).orElse(null);
    }

    private static ResponseEntity<?> patientNotFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "PATIENT_NOT_FOUND"));
    }

    private static ResponseEntity<?> visitNotFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "VISIT_NOT_FOUND"));
    }

    private static ResponseEntity<?> invalidTransition(Visit.VisitStatus from, Visit.VisitStatus to) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of(
                "error", "INVALID_TRANSITION", "from", String.valueOf(from), "to", String.valueOf(to)));
    }

    /** Assigns the next per-day queue number. Caller must hold queueLock. */
    private void assignQueueNo(Visit visit) {
        visit.setQueueNo(visitRepository.findMaxQueueNo(visit.getVisitDate()) + 1);
    }

    /* ---------- Create ---------- */

    @PostMapping
    public ResponseEntity<?> bookAppointment(@Valid @RequestBody Dtos.BookAppointmentRequest request,
                                             Authentication authentication) {
        Patient patient = requireActivePatient(request.patientId());
        if (patient == null) {
            return patientNotFound();
        }
        AppUser actor = actor(authentication);
        Visit visit = new Visit();
        visit.setPatient(patient);
        visit.setVisitDate(request.date());
        visit.setAppointmentTime(request.time());
        visit.setType(Visit.VisitType.APPOINTMENT);
        visit.setStatus(Visit.VisitStatus.BOOKED); // pre-arrival: no queue number yet
        visit.setReason(blankToNull(request.reason()));
        visit.setFeeDzd(defaultFee());
        visit.setCreatedBy(actor != null ? actor.getId() : null);
        visitRepository.save(visit);
        return ResponseEntity.status(HttpStatus.CREATED).body(Dtos.VisitDto.from(visit));
    }

    @PostMapping("/walk-in")
    public ResponseEntity<?> walkIn(@Valid @RequestBody Dtos.WalkInRequest request,
                                    Authentication authentication, HttpServletRequest httpRequest) {
        Patient patient = requireActivePatient(request.patientId());
        if (patient == null) {
            return patientNotFound();
        }
        AppUser actor = actor(authentication);
        Visit visit = new Visit();
        visit.setPatient(patient);
        visit.setVisitDate(LocalDate.now());
        visit.setArrivalTime(LocalTime.now());
        visit.setType(Visit.VisitType.WALK_IN);
        visit.setStatus(Visit.VisitStatus.WAITING); // a walk-in is born checked-in
        visit.setReason(blankToNull(request.reason()));
        visit.setFeeDzd(defaultFee());
        visit.setCreatedBy(actor != null ? actor.getId() : null);
        synchronized (queueLock) {
            assignQueueNo(visit);
            visitRepository.save(visit);
        }
        auditStatus(authentication, httpRequest, visit, null, Visit.VisitStatus.WAITING);
        return ResponseEntity.status(HttpStatus.CREATED).body(Dtos.VisitDto.from(visit));
    }

    /* ---------- Flow transitions ---------- */

    @PostMapping("/{id}/check-in")
    public ResponseEntity<?> checkIn(@PathVariable Long id, Authentication authentication,
                                     HttpServletRequest httpRequest) {
        Visit visit = visitRepository.findByIdWithPatient(id).orElse(null);
        if (visit == null) {
            return visitNotFound();
        }
        if (visit.getStatus() != Visit.VisitStatus.BOOKED) {
            return invalidTransition(visit.getStatus(), Visit.VisitStatus.WAITING);
        }
        Visit.VisitStatus from = visit.getStatus();
        visit.setStatus(Visit.VisitStatus.WAITING);
        visit.setArrivalTime(LocalTime.now());
        synchronized (queueLock) {
            assignQueueNo(visit);
            visitRepository.save(visit);
        }
        auditStatus(authentication, httpRequest, visit, from, Visit.VisitStatus.WAITING);
        return ResponseEntity.ok(Dtos.VisitDto.from(visit));
    }

    @PostMapping("/{id}/status")
    public ResponseEntity<?> changeStatus(@PathVariable Long id,
                                          @Valid @RequestBody Dtos.VisitStatusRequest request,
                                          Authentication authentication,
                                          HttpServletRequest httpRequest) {
        Visit visit = visitRepository.findByIdWithPatient(id).orElse(null);
        if (visit == null) {
            return visitNotFound();
        }
        Visit.VisitStatus target;
        try {
            target = Visit.VisitStatus.valueOf(request.status().trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", "UNKNOWN_STATUS", "status", request.status()));
        }
        Visit.VisitStatus from = visit.getStatus();

        // Doctor-only transitions (checked before validity so a reception
        // attempt at the doctor's act is always 403, never 400).
        if ((target == Visit.VisitStatus.IN_CONSULT || target == Visit.VisitStatus.DONE)
                && !isDoctor(authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "DOCTOR_ONLY"));
        }

        boolean valid = switch (target) {
            case IN_CONSULT -> from == Visit.VisitStatus.WAITING;
            case DONE -> from == Visit.VisitStatus.IN_CONSULT;
            case NO_SHOW, CANCELLED -> from == Visit.VisitStatus.BOOKED || from == Visit.VisitStatus.WAITING;
            // WAITING is reached only via /check-in (it assigns the queue number);
            // BOOKED is a creation state. Neither is a legal /status target.
            case WAITING, BOOKED -> false;
        };
        if (!valid) {
            return invalidTransition(from, target);
        }
        visit.setStatus(target);
        visitRepository.save(visit);
        auditStatus(authentication, httpRequest, visit, from, target);
        return ResponseEntity.ok(Dtos.VisitDto.from(visit));
    }

    /* ---------- Day list (single flow) ---------- */

    /**
     * The day's single flow, ordered: the waiting flow first (IN_CONSULT and
     * WAITING by queue number), then BOOKED appointments by scheduled time,
     * then finished states (DONE / NO_SHOW / CANCELLED) by queue number.
     */
    @GetMapping
    public List<Dtos.VisitDto> dayList(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String status) {
        LocalDate day = date != null ? date : LocalDate.now();
        List<Visit> visits;
        if (status != null && !status.isBlank()) {
            Visit.VisitStatus parsed;
            try {
                parsed = Visit.VisitStatus.valueOf(status.trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                return List.of();
            }
            visits = visitRepository.findByVisitDateAndStatusWithPatient(day, parsed);
        } else {
            visits = visitRepository.findByVisitDateWithPatient(day);
        }
        visits.sort(Comparator
                .comparingInt((Visit v) -> flowGroup(v.getStatus()))
                .thenComparing(v -> v.getQueueNo() == null ? Integer.MAX_VALUE : v.getQueueNo())
                .thenComparing(v -> v.getAppointmentTime() == null ? java.time.LocalTime.MAX : v.getAppointmentTime())
                .thenComparing(Visit::getId));
        return visits.stream().map(Dtos.VisitDto::from).toList();
    }

    private static int flowGroup(Visit.VisitStatus status) {
        return switch (status) {
            case IN_CONSULT, WAITING -> 0;
            case BOOKED -> 1;
            case DONE, NO_SHOW, CANCELLED -> 2;
        };
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
