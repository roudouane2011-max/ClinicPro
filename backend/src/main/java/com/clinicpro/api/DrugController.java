package com.clinicpro.api;

import com.clinicpro.audit.AuditService;
import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.DrugCatalog;
import com.clinicpro.repo.DrugCatalogRepository;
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
 * National drug catalog (Item 5, spec §2 Core-4, architecture §2
 * `drug_catalog`).
 *
 * Reads are open to every authenticated role: the catalog is reference data
 * with NO patient content (the desk may look a drug up). Writes are the
 * DOCTOR's administration, enforced HERE in the core (403 for other roles):
 * create, edit, and deactivate (DELETE flips active=false — a catalog entry
 * is never physically deleted, so old prescriptions keep their provenance).
 *
 * The catalog ships EMPTY by design: no national list is invented; the
 * clinic's doctor builds it. No @Transactional on this controller — audit
 * writes are REQUIRES_NEW (Items 1–4 lesson).
 */
@RestController
@RequestMapping("/api/drugs")
public class DrugController {

    private final DrugCatalogRepository drugRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public DrugController(DrugCatalogRepository drugRepository, UserRepository userRepository,
                          AuditService auditService) {
        this.drugRepository = drugRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    private boolean isDoctor(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_DOCTOR".equals(a.getAuthority()));
    }

    private void audit(Authentication authentication, HttpServletRequest request,
                       String action, Long drugId) {
        AppUser actor = userRepository.findByUsername(authentication.getName()).orElse(null);
        auditService.log(actor != null ? actor.getId() : null, authentication.getName(),
                action, "drug:" + drugId, request, true);
    }

    private static ResponseEntity<?> doctorOnly() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "DOCTOR_ONLY"));
    }

    private static ResponseEntity<?> notFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "DRUG_NOT_FOUND"));
    }

    @GetMapping
    public List<Dtos.DrugDto> list(@RequestParam(required = false) String q,
                                   @RequestParam(defaultValue = "false") boolean activeOnly) {
        String query = q != null ? q.trim() : "";
        String like = query.isEmpty() ? null : "%" + query.toLowerCase() + "%";
        return drugRepository.search(like, activeOnly).stream().map(Dtos.DrugDto::from).toList();
    }

    @PostMapping
    public ResponseEntity<?> create(@Valid @RequestBody Dtos.DrugRequest request,
                                    Authentication authentication, HttpServletRequest httpRequest) {
        if (!isDoctor(authentication)) {
            return doctorOnly();
        }
        DrugCatalog drug = new DrugCatalog();
        applyRequest(drug, request, true);
        drugRepository.save(drug);
        audit(authentication, httpRequest, "DRUG_CREATE", drug.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(Dtos.DrugDto.from(drug));
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable Long id,
                                    @Valid @RequestBody Dtos.DrugRequest request,
                                    Authentication authentication, HttpServletRequest httpRequest) {
        if (!isDoctor(authentication)) {
            return doctorOnly();
        }
        DrugCatalog drug = drugRepository.findById(id).orElse(null);
        if (drug == null) {
            return notFound();
        }
        applyRequest(drug, request, false);
        drugRepository.save(drug);
        audit(authentication, httpRequest, "DRUG_UPDATE", drug.getId());
        return ResponseEntity.ok(Dtos.DrugDto.from(drug));
    }

    /** Deactivation only: active=false. The row (and its history) stays. */
    @DeleteMapping("/{id}")
    public ResponseEntity<?> deactivate(@PathVariable Long id,
                                        Authentication authentication, HttpServletRequest httpRequest) {
        if (!isDoctor(authentication)) {
            return doctorOnly();
        }
        DrugCatalog drug = drugRepository.findById(id).orElse(null);
        if (drug == null) {
            return notFound();
        }
        drug.setActive(false);
        drugRepository.save(drug);
        audit(authentication, httpRequest, "DRUG_DEACTIVATE", drug.getId());
        return ResponseEntity.ok(Dtos.DrugDto.from(drug));
    }

    private void applyRequest(DrugCatalog drug, Dtos.DrugRequest request, boolean creating) {
        drug.setDci(request.dci().trim());
        drug.setBrandName(request.brandName().trim());
        drug.setForm(request.form().trim());
        drug.setDosage(request.dosage().trim());
        drug.setDefaultInstructions(blankToNull(request.defaultInstructions()));
        if (request.active() != null) {
            drug.setActive(request.active());
        } else if (creating) {
            drug.setActive(true);
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
