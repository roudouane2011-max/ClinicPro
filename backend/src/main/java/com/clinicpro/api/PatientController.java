package com.clinicpro.api;

import com.clinicpro.access.MedicalAccessService;
import com.clinicpro.audit.AuditService;
import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.Consultation;
import com.clinicpro.domain.MedicalAccessGrant;
import com.clinicpro.domain.Patient;
import com.clinicpro.domain.Visit;
import com.clinicpro.repo.ConsultationRepository;
import com.clinicpro.repo.PatientRepository;
import com.clinicpro.repo.UserRepository;
import com.clinicpro.repo.VisitRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Patient file (Item 2). Medical secrecy is enforced HERE, in the core:
 *  - responses are mapped to PatientFullDto (with secretNotes) only for DOCTOR,
 *    and to PatientPublicDto (the secretNotes key does not exist) for other roles;
 *  - a non-doctor's secretNotes in a create/update payload is silently dropped,
 *    so reception can never read or overwrite the doctor's secret notes;
 *  - soft delete is doctor-only (@PreAuthorize) and never removes the row.
 * Authentication for /api/** comes from SecurityConfig (unchanged).
 */
@RestController
@RequestMapping("/api/patients")
public class PatientController {

    private static final int MAX_LIST_SIZE = 200;

    private final PatientRepository patientRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final VisitRepository visitRepository;
    private final ConsultationRepository consultationRepository;
    private final MedicalAccessService medicalAccess;
    private final Object fileNoLock = new Object();

    public PatientController(PatientRepository patientRepository, UserRepository userRepository,
                             AuditService auditService, VisitRepository visitRepository,
                             ConsultationRepository consultationRepository,
                             MedicalAccessService medicalAccess) {
        this.patientRepository = patientRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.visitRepository = visitRepository;
        this.consultationRepository = consultationRepository;
        this.medicalAccess = medicalAccess;
    }

    private boolean isDoctor(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_DOCTOR".equals(a.getAuthority()));
    }

    private Object toDto(Patient patient, boolean doctor) {
        return doctor ? Dtos.PatientFullDto.from(patient) : Dtos.PatientPublicDto.from(patient);
    }

    private void audit(Authentication authentication, HttpServletRequest request,
                       String action, Long patientId, boolean success) {
        AppUser actor = userRepository.findByUsername(authentication.getName()).orElse(null);
        auditService.log(actor != null ? actor.getId() : null, authentication.getName(),
                action, "patient:" + patientId, request, success);
    }

    @GetMapping
    public List<?> list(@RequestParam(required = false) String q, Authentication authentication) {
        boolean doctor = isDoctor(authentication);
        String query = q != null ? q.trim() : "";
        String qLike = query.isEmpty() ? null : "%" + query.toLowerCase() + "%";
        String qRaw = query.isEmpty() ? null : "%" + query + "%";
        Long fileNo = null;
        if (!query.isEmpty()) {
            try {
                fileNo = Long.parseLong(query);
            } catch (NumberFormatException ignored) {
                // not a file number: name/phone matching still applies
            }
        }
        List<Patient> patients = patientRepository.search(qLike, qRaw, fileNo,
                PageRequest.of(0, MAX_LIST_SIZE));
        return patients.stream().map(p -> toDto(p, doctor)).toList();
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getOne(@PathVariable Long id, Authentication authentication,
                                    HttpServletRequest httpRequest) {
        Patient patient = patientRepository.findByIdAndDeletedAtIsNull(id).orElse(null);
        if (patient == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "PATIENT_NOT_FOUND"));
        }
        // Opening a patient file is a sensitive action (Law 18-07): always audited.
        audit(authentication, httpRequest, "PATIENT_VIEW", patient.getId(), true);
        return ResponseEntity.ok(toDto(patient, isDoctor(authentication)));
    }

    // NOTE: no @Transactional here on purpose — AuditService writes in a REQUIRES_NEW
    // transaction, and an open controller-level transaction would lock the SQLite file
    // (SQLITE_BUSY). Repository calls are individually transactional, as in Item 1.
    @PostMapping
    public ResponseEntity<?> create(@Valid @RequestBody Dtos.PatientRequest request,
                                    Authentication authentication, HttpServletRequest httpRequest) {
        boolean doctor = isDoctor(authentication);
        Patient patient = new Patient();
        applyRequest(patient, request, doctor);
        synchronized (fileNoLock) {
            patient.setFileNo(patientRepository.findMaxFileNo() + 1);
            patientRepository.save(patient);
        }
        audit(authentication, httpRequest, "PATIENT_CREATE", patient.getId(), true);
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(patient, doctor));
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable Long id,
                                    @Valid @RequestBody Dtos.PatientRequest request,
                                    Authentication authentication, HttpServletRequest httpRequest) {
        Patient patient = patientRepository.findByIdAndDeletedAtIsNull(id).orElse(null);
        if (patient == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "PATIENT_NOT_FOUND"));
        }
        boolean doctor = isDoctor(authentication);
        applyRequest(patient, request, doctor);
        patientRepository.save(patient);
        audit(authentication, httpRequest, "PATIENT_UPDATE", patient.getId(), true);
        return ResponseEntity.ok(toDto(patient, doctor));
    }

    /**
     * Visit history of one patient (Item 4). Visit METADATA is desk data, open
     * to every authenticated role; consultation CONTENT (the diagnosis line)
     * is served only to the doctor and — under the spec's explicit-permission
     * exception — to a staff user holding an ACTIVE grant: those rows are
     * mapped to PatientVisitHistoryDoctorDto, which carries the diagnosis,
     * while everyone else's rows use PatientVisitHistoryDto, which has no
     * diagnosis component at all. Both variants expose hasConsultation.
     * When a granted staff user is actually served at least one diagnosis,
     * the read is audited as a granted CONSULTATION_VIEW.
     */
    @GetMapping("/{id}/visits")
    public ResponseEntity<?> visitHistory(@PathVariable Long id, Authentication authentication,
                                          HttpServletRequest httpRequest) {
        Patient patient = patientRepository.findByIdAndDeletedAtIsNull(id).orElse(null);
        if (patient == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "PATIENT_NOT_FOUND"));
        }
        List<Visit> visits = visitRepository.findByPatientIdOrderByVisitDateDescIdDesc(id);
        Map<Long, Consultation> sheetsByVisit = new HashMap<>();
        if (!visits.isEmpty()) {
            List<Long> visitIds = visits.stream().map(Visit::getId).toList();
            for (Consultation sheet : consultationRepository.findByVisitIdIn(visitIds)) {
                sheetsByVisit.put(sheet.getVisit().getId(), sheet);
            }
        }
        boolean doctor = isDoctor(authentication);
        MedicalAccessGrant grant = doctor ? null
                : medicalAccess.activeGrant(authentication).orElse(null);
        boolean canMedical = doctor || grant != null;
        List<?> rows = visits.stream().map(v -> {
            Consultation sheet = sheetsByVisit.get(v.getId());
            boolean has = sheet != null;
            return canMedical
                    ? Dtos.PatientVisitHistoryDoctorDto.from(v, has, has ? sheet.getDiagnosis() : null)
                    : Dtos.PatientVisitHistoryDto.from(v, has);
        }).toList();
        if (grant != null && sheetsByVisit.values().stream()
                .anyMatch(s -> s.getDiagnosis() != null && !s.getDiagnosis().isBlank())) {
            AppUser actor = userRepository.findByUsername(authentication.getName()).orElse(null);
            auditService.log(actor != null ? actor.getId() : null, authentication.getName(),
                    "CONSULTATION_VIEW", "patient:" + id + " history grant:" + grant.getId(),
                    httpRequest, true);
        }
        return ResponseEntity.ok(rows);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('DOCTOR')")
    public ResponseEntity<?> softDelete(@PathVariable Long id, Authentication authentication,
                                        HttpServletRequest httpRequest) {
        Patient patient = patientRepository.findByIdAndDeletedAtIsNull(id).orElse(null);
        if (patient == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "PATIENT_NOT_FOUND"));
        }
        patient.setDeletedAt(LocalDateTime.now());
        patientRepository.save(patient);
        audit(authentication, httpRequest, "PATIENT_DELETE", patient.getId(), true);
        return ResponseEntity.ok(Map.of("ok", true));
    }

    /**
     * Copies the request into the entity. secretNotes is copied ONLY for the doctor:
     * for any other role the stored value is left untouched, whatever the payload says.
     */
    private void applyRequest(Patient patient, Dtos.PatientRequest request, boolean doctor) {
        patient.setLastName(request.lastName().trim());
        patient.setFirstName(request.firstName().trim());
        patient.setBirthDate(request.birthDate());
        patient.setSex(request.sex() != null ? Patient.Sex.valueOf(request.sex()) : null);
        patient.setPhone(request.phone().trim());
        patient.setPhone2(blankToNull(request.phone2()));
        patient.setWilaya(blankToNull(request.wilaya()));
        patient.setCommune(blankToNull(request.commune()));
        patient.setAddress(blankToNull(request.address()));
        patient.setCoverage(request.coverage() != null
                ? Patient.Coverage.valueOf(request.coverage()) : Patient.Coverage.NONE);
        patient.setCoverageNo(blankToNull(request.coverageNo()));
        patient.setBloodGroup(blankToNull(request.bloodGroup()));
        patient.setAllergies(blankToNull(request.allergies()));
        patient.setChronicNotes(blankToNull(request.chronicNotes()));
        if (doctor) {
            patient.setSecretNotes(blankToNull(request.secretNotes()));
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
