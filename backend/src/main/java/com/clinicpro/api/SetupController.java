package com.clinicpro.api;

import com.clinicpro.audit.AuditService;
import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.Role;
import com.clinicpro.repo.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/setup")
public class SetupController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public SetupController(UserRepository userRepository, PasswordEncoder passwordEncoder,
                           AuditService auditService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @GetMapping("/status")
    public Map<String, Boolean> status() {
        return Map.of("setupRequired", userRepository.count() == 0);
    }

    /**
     * First-run only: creates the very first account, always with the DOCTOR role.
     * Rejected with 409 as soon as any user exists.
     */
    @PostMapping("/first-doctor")
    public ResponseEntity<?> firstDoctor(@Valid @RequestBody Dtos.SetupDoctorRequest request,
                                         HttpServletRequest httpRequest) {
        if (userRepository.count() > 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "SETUP_ALREADY_DONE"));
        }
        AppUser doctor = new AppUser();
        doctor.setUsername(request.username().trim());
        doctor.setPasswordHash(passwordEncoder.encode(request.password()));
        doctor.setFullName(request.fullName().trim());
        doctor.setRole(Role.DOCTOR);
        doctor.setLanguage(request.language() != null ? request.language() : "ar");
        doctor.setActive(true);
        doctor.setMustChangePassword(false);
        AppUser saved = userRepository.save(doctor);
        auditService.log(saved.getId(), saved.getUsername(), "SETUP_FIRST_DOCTOR",
                "user:" + saved.getId(), httpRequest, true);
        return ResponseEntity.status(HttpStatus.CREATED).body(Dtos.UserDto.from(saved));
    }
}
