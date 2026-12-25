package com.clinicpro.api;

import com.clinicpro.audit.AuditService;
import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.ClinicSetting;
import com.clinicpro.domain.ModuleLicence;
import com.clinicpro.module.ModuleGuard;
import com.clinicpro.repo.ClinicSettingRepository;
import com.clinicpro.repo.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;

/**
 * The doctor's public booking link (Phase 3, Item C1). The link is a random
 * slug stored in clinic_settings (`booking_slug`); whoever holds the link
 * can open the clinic's public booking page, so managing it is DOCTOR-only
 * and every regeneration is audited. Regenerating invalidates the old link
 * immediately (the public side resolves the slug against this one value).
 *
 * Two gates, in this order, on EVERY endpoint (the dental pattern):
 *  1. Module licence: BOOKING_COMMS must be enabled, else 403 MODULE_DISABLED.
 *  2. Role: DOCTOR only, else 403 DOCTOR_ONLY.
 */
@RestController
@RequestMapping("/api/booking")
public class BookingLinkController {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final ModuleGuard moduleGuard;
    private final ClinicSettingRepository settingRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public BookingLinkController(ModuleGuard moduleGuard,
                                 ClinicSettingRepository settingRepository,
                                 UserRepository userRepository,
                                 AuditService auditService) {
        this.moduleGuard = moduleGuard;
        this.settingRepository = settingRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    private ResponseEntity<?> gate(Authentication authentication) {
        if (!moduleGuard.isEnabled(ModuleLicence.ModuleCode.BOOKING_COMMS)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "MODULE_DISABLED", "module", "BOOKING_COMMS"));
        }
        boolean doctor = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_DOCTOR".equals(a.getAuthority()));
        if (!doctor) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "DOCTOR_ONLY"));
        }
        return null;
    }

    private String currentSlug() {
        return settingRepository.findById("booking_slug")
                .map(ClinicSetting::getValue).orElse("");
    }

    private Dtos.BookingLinkDto linkDto() {
        String slug = currentSlug();
        return new Dtos.BookingLinkDto(slug, slug.isBlank() ? null : "/book/" + slug);
    }

    @GetMapping("/link")
    public ResponseEntity<?> link(Authentication authentication) {
        ResponseEntity<?> denied = gate(authentication);
        if (denied != null) {
            return denied;
        }
        return ResponseEntity.ok(linkDto());
    }

    @PostMapping("/link/regenerate")
    public ResponseEntity<?> regenerate(Authentication authentication, HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gate(authentication);
        if (denied != null) {
            return denied;
        }
        // 15 CSPRNG bytes -> a 20-char URL-safe slug (unguessable link token).
        byte[] bytes = new byte[15];
        RANDOM.nextBytes(bytes);
        String slug = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        ClinicSetting setting = settingRepository.findById("booking_slug")
                .orElseGet(() -> new ClinicSetting("booking_slug", ""));
        setting.setValue(slug);
        settingRepository.save(setting);

        AppUser actor = userRepository.findByUsername(authentication.getName()).orElse(null);
        auditService.log(actor != null ? actor.getId() : null, authentication.getName(),
                "BOOKING_LINK_REGENERATE", "booking_link", httpRequest, true);
        return ResponseEntity.ok(linkDto());
    }
}
