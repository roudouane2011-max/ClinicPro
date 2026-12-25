package com.clinicpro.api;

import com.clinicpro.audit.AuditService;
import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.ModuleLicence;
import com.clinicpro.repo.ModuleLicenceRepository;
import com.clinicpro.repo.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Module licence flags. The local table is an offline mirror of DeveloperCenter
 * (the source of truth); the PATCH only flips the local mirror flag.
 */
@RestController
@RequestMapping("/api/modules")
public class ModuleController {

    private final ModuleLicenceRepository licenceRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public ModuleController(ModuleLicenceRepository licenceRepository, UserRepository userRepository,
                            AuditService auditService) {
        this.licenceRepository = licenceRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @GetMapping
    public List<Dtos.ModuleDto> list() {
        return licenceRepository.findAll().stream().map(Dtos.ModuleDto::from).toList();
    }

    @PatchMapping("/{code}")
    @PreAuthorize("hasRole('DOCTOR')")
    public ResponseEntity<?> updateFlag(@PathVariable String code,
                                        @RequestBody Dtos.ModuleFlagRequest request,
                                        Authentication authentication, HttpServletRequest httpRequest) {
        ModuleLicence.ModuleCode moduleCode;
        try {
            moduleCode = ModuleLicence.ModuleCode.valueOf(code.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", "INVALID_MODULE"));
        }
        if (moduleCode == ModuleLicence.ModuleCode.CORE && !request.enabled()) {
            return ResponseEntity.badRequest().body(Map.of("error", "CORE_CANNOT_BE_DISABLED"));
        }
        ModuleLicence licence = licenceRepository.findByModuleCode(moduleCode).orElse(null);
        if (licence == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "MODULE_NOT_FOUND"));
        }
        licence.setEnabled(request.enabled());
        licence.setSyncedAt(LocalDateTime.now());
        licenceRepository.save(licence);

        AppUser actor = userRepository.findByUsername(authentication.getName()).orElse(null);
        auditService.log(actor != null ? actor.getId() : null, authentication.getName(),
                "MODULE_FLAG_CHANGE", "module:" + moduleCode.name(), httpRequest, true);
        return ResponseEntity.ok(Dtos.ModuleDto.from(licence));
    }
}
