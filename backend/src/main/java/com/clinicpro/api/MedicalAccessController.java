package com.clinicpro.api;

import com.clinicpro.access.MedicalAccessService;
import com.clinicpro.audit.AuditService;
import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.MedicalAccessGrant;
import com.clinicpro.domain.Role;
import com.clinicpro.repo.MedicalAccessGrantRepository;
import com.clinicpro.repo.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Explicit medical-access permission (spec Core-6 exception, post-plan
 * item). The DOCTOR grants a named staff user (reception / assistant) the
 * right to READ medical content; the grant is a kept database record, the
 * doctor may revoke it at any moment, and revocation is effective on the
 * very next request (MedicalAccessService checks per request — nothing
 * is cached in the token).
 *
 * Grant / revoke are audited (MEDICAL_ACCESS_GRANT / MEDICAL_ACCESS_REVOKE)
 * and every read a granted user makes under the grant is logged by the
 * read paths themselves with the grant id in the target.
 *
 * Admin endpoints are doctor-only twice over: the /api/admin/** URL rule
 * in SecurityConfig AND @PreAuthorize here. No @Transactional on this
 * controller (AuditService writes REQUIRES_NEW; SQLite lock lesson).
 */
@RestController
public class MedicalAccessController {

    private final UserRepository userRepository;
    private final MedicalAccessGrantRepository grantRepository;
    private final MedicalAccessService medicalAccess;
    private final AuditService auditService;

    public MedicalAccessController(UserRepository userRepository,
                                   MedicalAccessGrantRepository grantRepository,
                                   MedicalAccessService medicalAccess,
                                   AuditService auditService) {
        this.userRepository = userRepository;
        this.grantRepository = grantRepository;
        this.medicalAccess = medicalAccess;
        this.auditService = auditService;
    }

    /* ---------- the caller's own state (drives the read-only staff UI) ---------- */

    @GetMapping("/api/medical-access/me")
    public ResponseEntity<?> me(Authentication authentication) {
        AppUser user = medicalAccess.currentUser(authentication);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "UNKNOWN_USER"));
        }
        Optional<MedicalAccessGrant> grant = medicalAccess.activeGrant(user);
        return ResponseEntity.ok(new Dtos.MedicalAccessMeDto(
                grant.isPresent(),
                grant.map(MedicalAccessGrant::getGrantedAt).orElse(null),
                grant.map(g -> g.getGrantedBy().getFullName()).orElse(null)));
    }

    /* ---------- doctor-only management ---------- */

    @GetMapping("/api/admin/medical-access")
    @PreAuthorize("hasRole('DOCTOR')")
    public List<Dtos.MedicalAccessDto> list() {
        Map<Long, MedicalAccessGrant> activeByUser = new HashMap<>();
        Map<Long, LocalDateTime> lastRevokedByUser = new HashMap<>();
        Map<Long, Long> revokeCountByUser = new HashMap<>();
        for (MedicalAccessGrant grant : grantRepository.findAllWithUsers()) {
            Long userId = grant.getUser().getId();
            if (grant.isActive()) {
                activeByUser.putIfAbsent(userId, grant);
            } else {
                revokeCountByUser.merge(userId, 1L, Long::sum);
                lastRevokedByUser.merge(userId, grant.getRevokedAt(),
                        (a, b) -> a.isAfter(b) ? a : b);
            }
        }
        return userRepository.findAll().stream()
                .filter(u -> u.getRole() != Role.DOCTOR)
                .sorted(Comparator.comparing(AppUser::getId))
                .map(u -> toDto(u, activeByUser.get(u.getId()),
                        lastRevokedByUser.get(u.getId()),
                        revokeCountByUser.getOrDefault(u.getId(), 0L)))
                .toList();
    }

    @PostMapping("/api/admin/medical-access/{userId}/grant")
    @PreAuthorize("hasRole('DOCTOR')")
    public ResponseEntity<?> grant(@PathVariable Long userId, Authentication authentication,
                                   HttpServletRequest httpRequest) {
        AppUser target = userRepository.findById(userId).orElse(null);
        if (target == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "USER_NOT_FOUND"));
        }
        if (target.getRole() == Role.DOCTOR) {
            // Doctors read medical content by role; a grant row would be a lie.
            return ResponseEntity.badRequest().body(Map.of("error", "GRANT_NOT_NEEDED"));
        }
        if (!target.isActive()) {
            return ResponseEntity.badRequest().body(Map.of("error", "USER_INACTIVE"));
        }
        if (grantRepository.findActiveByUserId(userId).isPresent()) {
            return ResponseEntity.badRequest().body(Map.of("error", "ALREADY_GRANTED"));
        }
        AppUser actor = medicalAccess.currentUser(authentication);
        MedicalAccessGrant grant = new MedicalAccessGrant();
        grant.setUser(target);
        grant.setGrantedBy(actor);
        MedicalAccessGrant saved = grantRepository.save(grant);
        auditService.log(actor != null ? actor.getId() : null, authentication.getName(),
                "MEDICAL_ACCESS_GRANT", "user:" + userId + " grant:" + saved.getId(),
                httpRequest, true);
        return ResponseEntity.status(HttpStatus.CREATED).body(stateOf(target));
    }

    @PostMapping("/api/admin/medical-access/{userId}/revoke")
    @PreAuthorize("hasRole('DOCTOR')")
    public ResponseEntity<?> revoke(@PathVariable Long userId, Authentication authentication,
                                    HttpServletRequest httpRequest) {
        AppUser target = userRepository.findById(userId).orElse(null);
        if (target == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "USER_NOT_FOUND"));
        }
        Optional<MedicalAccessGrant> active = grantRepository.findActiveByUserId(userId);
        if (active.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "NO_ACTIVE_GRANT"));
        }
        AppUser actor = medicalAccess.currentUser(authentication);
        MedicalAccessGrant grant = active.get();
        grant.setRevokedAt(LocalDateTime.now());
        grant.setRevokedBy(actor);
        grantRepository.save(grant);
        auditService.log(actor != null ? actor.getId() : null, authentication.getName(),
                "MEDICAL_ACCESS_REVOKE", "user:" + userId + " grant:" + grant.getId(),
                httpRequest, true);
        return ResponseEntity.ok(stateOf(target));
    }

    /* ---------- helpers ---------- */

    /** Fresh DTO for one user (used in grant/revoke responses). */
    private Dtos.MedicalAccessDto stateOf(AppUser user) {
        MedicalAccessGrant active = grantRepository.findActiveByUserId(user.getId()).orElse(null);
        LocalDateTime lastRevoked = null;
        long revokeCount = 0;
        for (MedicalAccessGrant grant : grantRepository.findAllWithUsers()) {
            if (!grant.getUser().getId().equals(user.getId()) || grant.isActive()) {
                continue;
            }
            revokeCount++;
            if (lastRevoked == null || grant.getRevokedAt().isAfter(lastRevoked)) {
                lastRevoked = grant.getRevokedAt();
            }
        }
        return toDto(user, active, lastRevoked, revokeCount);
    }

    private Dtos.MedicalAccessDto toDto(AppUser user, MedicalAccessGrant active,
                                        LocalDateTime lastRevokedAt, long revokeCount) {
        return new Dtos.MedicalAccessDto(
                user.getId(), user.getUsername(), user.getFullName(), user.getRole().name(),
                user.isActive(),
                active != null,
                active != null ? active.getGrantedAt() : null,
                active != null ? active.getGrantedBy().getFullName() : null,
                lastRevokedAt, revokeCount);
    }
}
