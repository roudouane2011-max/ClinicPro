package com.clinicpro.access;

import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.MedicalAccessGrant;
import com.clinicpro.domain.Role;
import com.clinicpro.repo.MedicalAccessGrantRepository;
import com.clinicpro.repo.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * The single server-side gate for "may this user READ medical content?"
 * (spec Core-6 exception, post-plan item «الإذن الصريح»). Every read path
 * that serves consultation content to non-doctors goes through here —
 * never through UI state and never through the token: the grant is looked
 * up in the database on EVERY request, so a revocation is effective on
 * the very next call.
 *
 * Doctors always pass (their access is by role, not by grant). Staff
 * (RECEPTION / ASSISTANT) pass only with an ACTIVE grant row.
 * The patient's secretNotes are NOT covered by this gate at all: they
 * stay mapped out of every non-doctor DTO, grant or no grant.
 */
@Service
public class MedicalAccessService {

    private final UserRepository userRepository;
    private final MedicalAccessGrantRepository grantRepository;

    public MedicalAccessService(UserRepository userRepository,
                                MedicalAccessGrantRepository grantRepository) {
        this.userRepository = userRepository;
        this.grantRepository = grantRepository;
    }

    public boolean isDoctor(AppUser user) {
        return user != null && user.getRole() == Role.DOCTOR;
    }

    public boolean isDoctor(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_DOCTOR".equals(a.getAuthority()));
    }

    /** The user's active grant, if any. Doctors never hold one (granting is refused). */
    public Optional<MedicalAccessGrant> activeGrant(AppUser user) {
        if (user == null || isDoctor(user)) {
            return Optional.empty();
        }
        return grantRepository.findActiveByUserId(user.getId());
    }

    /** Doctor by role, or staff holding an active explicit grant. */
    public boolean canViewMedicalContent(AppUser user) {
        return isDoctor(user) || activeGrant(user).isPresent();
    }

    public AppUser currentUser(Authentication authentication) {
        if (authentication == null) {
            return null;
        }
        return userRepository.findByUsername(authentication.getName()).orElse(null);
    }

    public boolean canViewMedicalContent(Authentication authentication) {
        return canViewMedicalContent(currentUser(authentication));
    }

    /** Active grant of the caller, for audit targets ("... grant:{id}"). Empty for doctors. */
    public Optional<MedicalAccessGrant> activeGrant(Authentication authentication) {
        return activeGrant(currentUser(authentication));
    }
}
