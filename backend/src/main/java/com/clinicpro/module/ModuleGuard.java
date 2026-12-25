package com.clinicpro.module;

import com.clinicpro.domain.ModuleLicence;
import com.clinicpro.repo.ModuleLicenceRepository;
import org.springframework.stereotype.Service;

/**
 * Server-side module licence gate (Phase 2). Every endpoint of an optional
 * module must call {@link #isEnabled} FIRST and refuse with 403
 * MODULE_DISABLED when the module's licence flag is off — hiding the UI is
 * cosmetic only; this check is the enforcement (spec §5: permissions are
 * enforced in the application core, never UI-only). CORE is not gated here:
 * it is mandatory and cannot be disabled.
 */
@Service
public class ModuleGuard {

    private final ModuleLicenceRepository licenceRepository;

    public ModuleGuard(ModuleLicenceRepository licenceRepository) {
        this.licenceRepository = licenceRepository;
    }

    public boolean isEnabled(ModuleLicence.ModuleCode code) {
        return licenceRepository.findByModuleCode(code)
                .map(ModuleLicence::isEnabled)
                .orElse(false);
    }
}
