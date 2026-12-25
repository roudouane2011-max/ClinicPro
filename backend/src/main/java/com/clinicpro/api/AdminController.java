package com.clinicpro.api;

import com.clinicpro.audit.AuditService;
import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.ClinicSetting;
import com.clinicpro.domain.Role;
import com.clinicpro.repo.AccessLogRepository;
import com.clinicpro.repo.ClinicSettingRepository;
import com.clinicpro.repo.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Doctor-only administration. Enforced twice: URL rule (/api/admin/** hasRole DOCTOR
 * in SecurityConfig) and @PreAuthorize here — never by hiding UI elements.
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('DOCTOR')")
public class AdminController {

    /** Item 5b: clinic logo upload ceiling (the file is a letterhead image). */
    static final long MAX_LOGO_BYTES = 2L * 1024 * 1024;

    private final UserRepository userRepository;
    private final AccessLogRepository accessLogRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final ClinicSettingRepository settingRepository;
    private final Path dataDir;

    public AdminController(UserRepository userRepository, AccessLogRepository accessLogRepository,
                           PasswordEncoder passwordEncoder, AuditService auditService,
                           ClinicSettingRepository settingRepository,
                           @Value("${clinicpro.data-dir:./data}") String dataDir) {
        this.userRepository = userRepository;
        this.accessLogRepository = accessLogRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.settingRepository = settingRepository;
        this.dataDir = Path.of(dataDir);
    }

    @GetMapping("/users")
    public List<Dtos.UserDto> listUsers() {
        return userRepository.findAll().stream().map(Dtos.UserDto::from).toList();
    }

    @PostMapping("/users")
    public ResponseEntity<?> createUser(@Valid @RequestBody Dtos.CreateUserRequest request,
                                        Authentication authentication, HttpServletRequest httpRequest) {
        String username = request.username().trim();
        if (userRepository.existsByUsername(username)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "USERNAME_TAKEN"));
        }
        Role role;
        try {
            role = Role.valueOf(request.role().trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", "INVALID_ROLE"));
        }
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFullName(request.fullName().trim());
        user.setRole(role);
        user.setLanguage(request.language() != null ? request.language() : "ar");
        user.setActive(true);
        user.setMustChangePassword(true);
        AppUser saved = userRepository.save(user);

        AppUser actor = userRepository.findByUsername(authentication.getName()).orElse(null);
        auditService.log(actor != null ? actor.getId() : null, authentication.getName(),
                "USER_CREATE", "user:" + saved.getId(), httpRequest, true);
        return ResponseEntity.status(HttpStatus.CREATED).body(Dtos.UserDto.from(saved));
    }

    @PatchMapping("/users/{id}")
    public ResponseEntity<?> updateUser(@PathVariable Long id,
                                        @RequestBody Dtos.UpdateUserRequest request,
                                        Authentication authentication, HttpServletRequest httpRequest) {
        AppUser user = userRepository.findById(id).orElse(null);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "USER_NOT_FOUND"));
        }
        if (request.active() != null) {
            user.setActive(request.active());
            userRepository.save(user);
            AppUser actor = userRepository.findByUsername(authentication.getName()).orElse(null);
            auditService.log(actor != null ? actor.getId() : null, authentication.getName(),
                    request.active() ? "USER_ACTIVATE" : "USER_DEACTIVATE",
                    "user:" + user.getId(), httpRequest, true);
        }
        return ResponseEntity.ok(Dtos.UserDto.from(user));
    }

    /* ---------- Clinic settings (Item 5 write path over the Item 1 keys) ----------
       The identity printed on prescriptions and receipts (architecture §2
       clinic_settings). Doctor-only like everything under /api/admin. Only
       the fields actually sent are updated; a sent empty string clears a key. */

    @GetMapping("/settings")
    public Dtos.ClinicSettingsDto getSettings() {
        return new Dtos.ClinicSettingsDto(
                settingValue("clinic_name"), settingValue("doctor_name"), settingValue("specialty"),
                settingValue("phone"), settingValue("address"), settingValue("default_fee_dzd"),
                settingValue("prescription_header"), settingValue("prescription_footer"),
                settingValue("clinic_hours"),
                settingValue("prescription_template").isBlank()
                        ? "CLASSIC" : settingValue("prescription_template"),
                settingValue("clinic_logo"));
    }

    @PutMapping("/settings")
    public ResponseEntity<?> updateSettings(@Valid @RequestBody Dtos.ClinicSettingsRequest request,
                                            Authentication authentication,
                                            HttpServletRequest httpRequest) {
        // Item 5b: the print-template choice is a closed set — anything else is a 400.
        String template = null;
        if (request.prescriptionTemplate() != null) {
            template = request.prescriptionTemplate().trim().toUpperCase(Locale.ROOT);
            if (!template.isEmpty() && !template.equals("CLASSIC") && !template.equals("LUXE")) {
                return ResponseEntity.badRequest().body(Map.of("error", "INVALID_TEMPLATE"));
            }
            if (template.isEmpty()) {
                template = "CLASSIC";
            }
        }
        putSetting("clinic_name", request.clinicName());
        putSetting("doctor_name", request.doctorName());
        putSetting("specialty", request.specialty());
        putSetting("phone", request.phone());
        putSetting("address", request.address());
        putSetting("default_fee_dzd", request.defaultFeeDzd());
        putSetting("prescription_header", request.prescriptionHeader());
        putSetting("prescription_footer", request.prescriptionFooter());
        putSetting("clinic_hours", request.clinicHours());
        putSetting("prescription_template", template);
        AppUser actor = userRepository.findByUsername(authentication.getName()).orElse(null);
        auditService.log(actor != null ? actor.getId() : null, authentication.getName(),
                "SETTINGS_UPDATE", "clinic_settings", httpRequest, true);
        return ResponseEntity.ok(getSettings());
    }

    /* ---------- Clinic logo (Item 5b) ----------
       The letterhead logo is an image UPLOADED by each clinic (owner rule:
       never a built-in graphic). Stored under the data root
       (`<dataDir>/branding/logo.<ext>`) so the Item 8 backup of data/
       covers it; the relative path + content type live in clinic_settings
       (`clinic_logo` / `clinic_logo_type`). PNG/JPEG only, max 2 MB.
       Doctor-only like everything under /api/admin. Audited SETTINGS_LOGO. */

    @PostMapping("/settings/logo")
    public ResponseEntity<?> uploadLogo(@RequestParam("file") MultipartFile file,
                                        Authentication authentication, HttpServletRequest httpRequest) {
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "EMPTY_FILE"));
        }
        if (file.getSize() > MAX_LOGO_BYTES) {
            return ResponseEntity.badRequest().body(Map.of("error", "FILE_TOO_LARGE"));
        }
        String ext = logoExtension(file.getOriginalFilename(), file.getContentType());
        if (ext == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "UNSUPPORTED_TYPE"));
        }
        Path dir = dataDir.resolve("branding");
        Path target = dir.resolve("logo." + ext);
        try {
            Files.createDirectories(dir);
            // One logo per clinic: drop a previous file with the other extension.
            Files.deleteIfExists(dir.resolve("logo.png"));
            Files.deleteIfExists(dir.resolve("logo.jpg"));
            Files.write(target, file.getBytes());
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "STORE_FAILED"));
        }
        putSetting("clinic_logo", "branding/logo." + ext);
        putSetting("clinic_logo_type", "png".equals(ext) ? "image/png" : "image/jpeg");
        AppUser actor = userRepository.findByUsername(authentication.getName()).orElse(null);
        auditService.log(actor != null ? actor.getId() : null, authentication.getName(),
                "SETTINGS_LOGO", "clinic_logo", httpRequest, true);
        return ResponseEntity.ok(getSettings());
    }

    @DeleteMapping("/settings/logo")
    public ResponseEntity<?> deleteLogo(Authentication authentication, HttpServletRequest httpRequest) {
        String stored = settingValue("clinic_logo");
        if (!stored.isBlank()) {
            try {
                Files.deleteIfExists(dataDir.resolve(stored));
            } catch (IOException e) {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body(Map.of("error", "STORE_FAILED"));
            }
        }
        putSetting("clinic_logo", "");
        putSetting("clinic_logo_type", "");
        AppUser actor = userRepository.findByUsername(authentication.getName()).orElse(null);
        auditService.log(actor != null ? actor.getId() : null, authentication.getName(),
                "SETTINGS_LOGO", "clinic_logo", httpRequest, true);
        return ResponseEntity.ok(getSettings());
    }

    /** Whitelisted extension for a logo upload, or null when not PNG/JPEG. */
    private static String logoExtension(String fileName, String contentType) {
        String ext = "";
        if (fileName != null) {
            int dot = fileName.lastIndexOf('.');
            if (dot >= 0 && dot < fileName.length() - 1) {
                ext = fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
            }
        }
        String type = contentType != null ? contentType.toLowerCase(Locale.ROOT) : "";
        return switch (ext) {
            case "png" -> "image/png".equals(type) ? "png" : null;
            case "jpg", "jpeg" -> "image/jpeg".equals(type) ? "jpg" : null;
            default -> null;
        };
    }

    private String settingValue(String key) {
        return settingRepository.findById(key).map(ClinicSetting::getValue).orElse("");
    }

    private void putSetting(String key, String value) {
        if (value == null) {
            return; // field not sent: leave the stored value untouched
        }
        ClinicSetting setting = settingRepository.findById(key)
                .orElseGet(() -> new ClinicSetting(key, ""));
        setting.setValue(value.trim());
        settingRepository.save(setting);
    }

    @GetMapping("/access-log")
    public List<Dtos.AccessLogDto> accessLog(
            @RequestParam(defaultValue = "100") int limit,
            Authentication authentication, HttpServletRequest httpRequest) {
        int capped = Math.max(1, Math.min(limit, 500));
        AppUser actor = userRepository.findByUsername(authentication.getName()).orElse(null);
        auditService.log(actor != null ? actor.getId() : null, authentication.getName(),
                "ACCESS_LOG_VIEW", null, httpRequest, true);
        return accessLogRepository.findAllByOrderByIdDesc(PageRequest.of(0, capped))
                .stream().map(Dtos.AccessLogDto::from).toList();
    }
}
