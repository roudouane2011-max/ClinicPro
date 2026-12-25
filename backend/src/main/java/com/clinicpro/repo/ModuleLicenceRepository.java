package com.clinicpro.repo;

import com.clinicpro.domain.ModuleLicence;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ModuleLicenceRepository extends JpaRepository<ModuleLicence, Long> {
    Optional<ModuleLicence> findByModuleCode(ModuleLicence.ModuleCode moduleCode);
    boolean existsByModuleCode(ModuleLicence.ModuleCode moduleCode);
}
