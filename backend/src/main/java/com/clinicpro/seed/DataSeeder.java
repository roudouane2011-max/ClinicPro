package com.clinicpro.seed;

import com.clinicpro.domain.ClinicSetting;
import com.clinicpro.domain.ModuleLicence;
import com.clinicpro.repo.ClinicSettingRepository;
import com.clinicpro.repo.ModuleLicenceRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class DataSeeder implements CommandLineRunner {

    private final ModuleLicenceRepository licenceRepository;
    private final ClinicSettingRepository settingRepository;
    private final StarterSheets starterSheets;

    public DataSeeder(ModuleLicenceRepository licenceRepository,
                      ClinicSettingRepository settingRepository,
                      StarterSheets starterSheets) {
        this.licenceRepository = licenceRepository;
        this.settingRepository = settingRepository;
        this.starterSheets = starterSheets;
    }

    @Override
    public void run(String... args) {
        // Module licence mirror: CORE always enabled, optional modules off until
        // activated through DeveloperCenter.
        seedModule(ModuleLicence.ModuleCode.CORE, true);
        seedModule(ModuleLicence.ModuleCode.DENTAL, false);
        seedModule(ModuleLicence.ModuleCode.BOOKING_COMMS, false);
        seedModule(ModuleLicence.ModuleCode.SPECIALTIES, false);

        // Clinic identity keys (empty until the doctor fills them in settings).
        Map<String, String> defaults = new LinkedHashMap<>();
        defaults.put("clinic_name", "");
        defaults.put("doctor_name", "");
        defaults.put("specialty", "");
        defaults.put("phone", "");
        defaults.put("address", "");
        defaults.put("default_fee_dzd", "");
        defaults.put("prescription_header", "");
        defaults.put("prescription_footer", "");
        // Item 5b: working hours + the luxury print template choice + uploaded logo.
        defaults.put("clinic_hours", "");
        defaults.put("prescription_template", "CLASSIC");
        defaults.put("clinic_logo", "");
        defaults.put("clinic_logo_type", "");
        // Phase 3, Item C1: the public booking link slug (empty = no public page).
        defaults.put("booking_slug", "");
        // Phase 3, Item C2: messaging core — channels off and unconfigured
        // until the doctor fills them in (secrets live only in these rows).
        defaults.put("wa_enabled", "0");
        defaults.put("wa_phone_number_id", "");
        defaults.put("wa_access_token", "");
        defaults.put("wa_template_confirmation", "");
        defaults.put("wa_template_reminder", "");
        defaults.put("wa_template_delay", "");
        defaults.put("wa_template_lang", "fr");
        defaults.put("sms_enabled", "0");
        defaults.put("sms_api_url", "");
        defaults.put("sms_api_key", "");
        defaults.put("sms_sender_id", "");
        defaults.forEach((key, value) -> {
            if (!settingRepository.existsById(key)) {
                settingRepository.save(new ClinicSetting(key, value));
            }
        });

        // Phase 4, Item S1: the four shipped specialty-sheet templates,
        // seeded atomically (one transaction) by StarterSheets.
        starterSheets.seedAll();
    }

    private void seedModule(ModuleLicence.ModuleCode code, boolean enabled) {
        if (!licenceRepository.existsByModuleCode(code)) {
            ModuleLicence licence = new ModuleLicence();
            licence.setModuleCode(code);
            licence.setEnabled(enabled);
            licenceRepository.save(licence);
        }
    }
}
