package com.clinicpro.api;

import com.clinicpro.domain.ClinicSetting;
import com.clinicpro.repo.ClinicSettingRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Clinic branding reads (Item 5b). The logo itself is uploaded by the doctor
 * through /api/admin/settings/logo (see AdminController); this endpoint only
 * SERVES the stored image to any authenticated user — the settings preview
 * and the print flow need it, and it carries no patient data. When the
 * clinic has uploaded no logo the answer is 404 and print templates omit
 * the logo block entirely (owner rule: never a built-in graphic).
 */
@RestController
public class BrandingController {

    private final ClinicSettingRepository settingRepository;
    private final Path dataDir;

    public BrandingController(ClinicSettingRepository settingRepository,
                              @Value("${clinicpro.data-dir:./data}") String dataDir) {
        this.settingRepository = settingRepository;
        this.dataDir = Path.of(dataDir);
    }

    @GetMapping("/api/branding/logo")
    public ResponseEntity<byte[]> logo() {
        String stored = settingRepository.findById("clinic_logo")
                .map(ClinicSetting::getValue).orElse("");
        if (stored == null || stored.isBlank()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        Path file = dataDir.resolve(stored);
        if (!Files.isRegularFile(file)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        byte[] bytes;
        try {
            bytes = Files.readAllBytes(file);
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
        String type = settingRepository.findById("clinic_logo_type")
                .map(ClinicSetting::getValue).orElse("");
        MediaType mediaType = "image/png".equals(type) ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok()
                .contentType(mediaType)
                .cacheControl(CacheControl.noCache())
                .body(bytes);
    }
}
