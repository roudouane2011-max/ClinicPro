package com.clinicpro.comms;

import com.clinicpro.domain.ClinicSetting;
import com.clinicpro.repo.ClinicSettingRepository;
import org.springframework.stereotype.Service;

/**
 * Typed access to the comms keys of clinic_settings (Phase 3, Item C2).
 * The keys are seeded empty/off by DataSeeder; the SECRETS among them
 * (wa_access_token, sms_api_key) are read here for sending and by the
 * settings endpoint ONLY in masked form — no caller ever renders a raw
 * secret into a response, a log row, or an audit entry.
 */
@Service
public class CommsConfig {

    public static final String WA_ENABLED = "wa_enabled";
    public static final String WA_PHONE_NUMBER_ID = "wa_phone_number_id";
    public static final String WA_ACCESS_TOKEN = "wa_access_token";
    public static final String WA_TEMPLATE_CONFIRMATION = "wa_template_confirmation";
    public static final String WA_TEMPLATE_REMINDER = "wa_template_reminder";
    public static final String WA_TEMPLATE_DELAY = "wa_template_delay";
    public static final String WA_TEMPLATE_LANG = "wa_template_lang";
    public static final String SMS_ENABLED = "sms_enabled";
    public static final String SMS_API_URL = "sms_api_url";
    public static final String SMS_API_KEY = "sms_api_key";
    public static final String SMS_SENDER_ID = "sms_sender_id";

    private final ClinicSettingRepository settingRepository;

    public CommsConfig(ClinicSettingRepository settingRepository) {
        this.settingRepository = settingRepository;
    }

    public String get(String key) {
        return settingRepository.findById(key).map(ClinicSetting::getValue).orElse("");
    }

    public boolean enabled(String key) {
        return "1".equals(get(key).trim());
    }

    public void put(String key, String value) {
        ClinicSetting setting = settingRepository.findById(key)
                .orElseGet(() -> new ClinicSetting(key, ""));
        setting.setValue(value == null ? "" : value);
        settingRepository.save(setting);
    }

    /** The configured WhatsApp template name for a message kind (TEST rides the confirmation template). */
    public String templateFor(com.clinicpro.domain.MessageLog.Kind kind) {
        return switch (kind) {
            case CONFIRMATION, TEST, MANUAL -> get(WA_TEMPLATE_CONFIRMATION);
            case REMINDER -> get(WA_TEMPLATE_REMINDER);
            case DELAY -> get(WA_TEMPLATE_DELAY);
        };
    }
}
