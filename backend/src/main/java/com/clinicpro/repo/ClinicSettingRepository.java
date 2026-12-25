package com.clinicpro.repo;

import com.clinicpro.domain.ClinicSetting;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClinicSettingRepository extends JpaRepository<ClinicSetting, String> {
}
