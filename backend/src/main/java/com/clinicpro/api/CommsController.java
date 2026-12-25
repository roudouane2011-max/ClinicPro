package com.clinicpro.api;

import com.clinicpro.audit.AuditService;
import com.clinicpro.comms.CommsConfig;
import com.clinicpro.comms.CommsException;
import com.clinicpro.comms.MessageService;
import com.clinicpro.comms.TriggerService;
import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.MessageLog;
import com.clinicpro.domain.ModuleLicence;
import com.clinicpro.domain.Patient;
import com.clinicpro.domain.Visit;
import com.clinicpro.module.ModuleGuard;
import com.clinicpro.repo.ClinicSettingRepository;
import com.clinicpro.repo.MessageLogRepository;
import com.clinicpro.repo.UserRepository;
import com.clinicpro.repo.VisitRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Booking & Comms module — messaging core (Phase 3, Item C2, spec §2:
 * WhatsApp via Meta Cloud API, SMS fallback, full message log).
 *
 * Gates, in this order, on EVERY endpoint, enforced here in the core:
 *  1. Module licence: BOOKING_COMMS must be enabled, otherwise 403
 *     MODULE_DISABLED — even for the doctor (ModuleGuard).
 *  2. Role: settings + test send are DOCTOR-only (they hold credentials);
 *     the log is readable by DOCTOR + RECEPTION (the desk follows up on
 *     reminders); ASSISTANT gets 403.
 *
 * Item C3 adds the triggers under the same gates: the manual confirmation,
 * the delay blast and the log resend are DOCTOR + RECEPTION (the desk
 * runs them); every send goes through MessageService's fallback chain.
 *
 * SECRETS: the WhatsApp token and the SMS key are write-only through this
 * API. GET renders them as {set, last4} only; a PUT field that is null or
 * EMPTY keeps the stored value, the literal «__CLEAR__» wipes it. No
 * response, audit entry, or error from this controller ever contains one.
 *
 * Audit actions: COMMS_SETTINGS_UPDATE (target only — never values) and
 * DELAY_NOTIFY (minutes + outcome counts — never names or numbers).
 * Sends are not audited: the message_log row IS their record.
 */
@RestController
@RequestMapping("/api/comms")
public class CommsController {

    /** The literal PUT value that wipes a stored secret. */
    static final String CLEAR = "__CLEAR__";

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ModuleGuard moduleGuard;
    private final CommsConfig config;
    private final MessageService messageService;
    private final TriggerService triggerService;
    private final MessageLogRepository messageLogRepository;
    private final ClinicSettingRepository settingRepository;
    private final UserRepository userRepository;
    private final VisitRepository visitRepository;
    private final AuditService auditService;

    public CommsController(ModuleGuard moduleGuard, CommsConfig config,
                           MessageService messageService,
                           TriggerService triggerService,
                           MessageLogRepository messageLogRepository,
                           ClinicSettingRepository settingRepository,
                           UserRepository userRepository,
                           VisitRepository visitRepository,
                           AuditService auditService) {
        this.moduleGuard = moduleGuard;
        this.config = config;
        this.messageService = messageService;
        this.triggerService = triggerService;
        this.messageLogRepository = messageLogRepository;
        this.settingRepository = settingRepository;
        this.userRepository = userRepository;
        this.visitRepository = visitRepository;
        this.auditService = auditService;
    }

    /* ---------- gates & helpers ---------- */

    private boolean hasRole(Authentication authentication, String role) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> ("ROLE_" + role).equals(a.getAuthority()));
    }

    private ResponseEntity<?> gateModule() {
        if (!moduleGuard.isEnabled(ModuleLicence.ModuleCode.BOOKING_COMMS)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "MODULE_DISABLED", "module", "BOOKING_COMMS"));
        }
        return null;
    }

    private ResponseEntity<?> gateDoctor(Authentication authentication) {
        ResponseEntity<?> denied = gateModule();
        if (denied != null) {
            return denied;
        }
        if (!hasRole(authentication, "DOCTOR")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "DOCTOR_ONLY"));
        }
        return null;
    }

    private ResponseEntity<?> gateLogRead(Authentication authentication) {
        ResponseEntity<?> denied = gateModule();
        if (denied != null) {
            return denied;
        }
        if (!hasRole(authentication, "DOCTOR") && !hasRole(authentication, "RECEPTION")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "DOCTOR_OR_RECEPTION_ONLY"));
        }
        return null;
    }

    /** Item C3 trigger actions (confirm / delay / resend): module, then DOCTOR + RECEPTION. */
    private ResponseEntity<?> gateDesk(Authentication authentication) {
        return gateLogRead(authentication);
    }

    private AppUser actor(Authentication authentication) {
        return userRepository.findByUsername(authentication.getName()).orElse(null);
    }

    private static String last4(String secret) {
        String s = secret == null ? "" : secret.trim();
        return s.length() >= 4 ? s.substring(s.length() - 4) : null;
    }

    /* ---------- settings ---------- */

    private Dtos.CommsSettingsDto settingsDto() {
        String token = config.get(CommsConfig.WA_ACCESS_TOKEN);
        String key = config.get(CommsConfig.SMS_API_KEY);
        return new Dtos.CommsSettingsDto(
                config.enabled(CommsConfig.WA_ENABLED),
                config.get(CommsConfig.WA_PHONE_NUMBER_ID),
                !token.isBlank(), last4(token),
                config.get(CommsConfig.WA_TEMPLATE_CONFIRMATION),
                config.get(CommsConfig.WA_TEMPLATE_REMINDER),
                config.get(CommsConfig.WA_TEMPLATE_DELAY),
                config.get(CommsConfig.WA_TEMPLATE_LANG),
                config.enabled(CommsConfig.SMS_ENABLED),
                config.get(CommsConfig.SMS_API_URL),
                !key.isBlank(), last4(key),
                config.get(CommsConfig.SMS_SENDER_ID));
    }

    @GetMapping("/settings")
    public ResponseEntity<?> getSettings(Authentication authentication) {
        ResponseEntity<?> denied = gateDoctor(authentication);
        if (denied != null) {
            return denied;
        }
        return ResponseEntity.ok(settingsDto());
    }

    @PutMapping("/settings")
    public ResponseEntity<?> updateSettings(@RequestBody Dtos.CommsSettingsRequest request,
                                            Authentication authentication,
                                            HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gateDoctor(authentication);
        if (denied != null) {
            return denied;
        }
        if (request.waEnabled() != null) {
            config.put(CommsConfig.WA_ENABLED, request.waEnabled() ? "1" : "0");
        }
        putText(CommsConfig.WA_PHONE_NUMBER_ID, request.waPhoneNumberId());
        putSecret(CommsConfig.WA_ACCESS_TOKEN, request.waAccessToken());
        putText(CommsConfig.WA_TEMPLATE_CONFIRMATION, request.waTemplateConfirmation());
        putText(CommsConfig.WA_TEMPLATE_REMINDER, request.waTemplateReminder());
        putText(CommsConfig.WA_TEMPLATE_DELAY, request.waTemplateDelay());
        if (request.waTemplateLang() != null) {
            String lang = request.waTemplateLang().trim();
            config.put(CommsConfig.WA_TEMPLATE_LANG, lang.isEmpty() ? "fr" : lang);
        }
        if (request.smsEnabled() != null) {
            config.put(CommsConfig.SMS_ENABLED, request.smsEnabled() ? "1" : "0");
        }
        putText(CommsConfig.SMS_API_URL, request.smsApiUrl());
        putSecret(CommsConfig.SMS_API_KEY, request.smsApiKey());
        putText(CommsConfig.SMS_SENDER_ID, request.smsSenderId());

        AppUser actor = actor(authentication);
        auditService.log(actor != null ? actor.getId() : null, authentication.getName(),
                "COMMS_SETTINGS_UPDATE", "clinic_settings:comms", httpRequest, true);
        return ResponseEntity.ok(settingsDto());
    }

    /** Plain field: null = untouched, anything else (incl. empty) is stored trimmed. */
    private void putText(String key, String value) {
        if (value != null) {
            config.put(key, value.trim());
        }
    }

    /** Secret field: null or EMPTY = keep, «__CLEAR__» = wipe, else replace. */
    private void putSecret(String key, String value) {
        if (value == null || value.isEmpty()) {
            return;
        }
        config.put(key, CLEAR.equals(value) ? "" : value.trim());
    }

    /* ---------- test send ---------- */

    /**
     * Manual test send (kind TEST) from the settings screen. WhatsApp TEST
     * rides the CONFIRMATION template with sample parameters: «مريض تجريبي»,
     * the clinic's own name (fallback ClinicPro), tomorrow's date, 09:30.
     * The HTTP result is 200 with the completed log row — SENT or FAILED is
     * the row's status; only a malformed request (bad channel / phone) is 400.
     */
    @PostMapping("/test")
    public ResponseEntity<?> testSend(@RequestBody Dtos.CommsTestRequest request,
                                      Authentication authentication) {
        ResponseEntity<?> denied = gateDoctor(authentication);
        if (denied != null) {
            return denied;
        }
        MessageLog.Channel channel;
        try {
            channel = MessageLog.Channel.valueOf(
                    request.channel() == null ? "" : request.channel().trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", "INVALID_CHANNEL"));
        }
        String clinic = settingRepository.findById("clinic_name")
                .map(s -> s.getValue() == null ? "" : s.getValue().trim()).orElse("");
        List<String> sampleParams = List.of(
                "مريض تجريبي",
                clinic.isEmpty() ? "ClinicPro" : clinic,
                LocalDate.now().plusDays(1).format(DATE_FMT),
                "09:30");
        try {
            MessageLog row = messageService.send(actor(authentication), null, null,
                    channel, MessageLog.Kind.TEST, request.phone(), sampleParams);
            return ResponseEntity.ok(Dtos.MessageLogDto.from(
                    messageLogRepository.findById(row.getId()).orElse(row)));
        } catch (CommsException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }

    /* ---------- log ---------- */

    @GetMapping("/log")
    public ResponseEntity<?> listLog(@RequestParam(required = false) String status,
                                     @RequestParam(required = false) String channel,
                                     @RequestParam(required = false) String kind,
                                     @RequestParam(required = false) Integer limit,
                                     Authentication authentication) {
        ResponseEntity<?> denied = gateLogRead(authentication);
        if (denied != null) {
            return denied;
        }
        int cap = limit == null ? 50 : Math.max(1, Math.min(200, limit));
        List<Dtos.MessageLogDto> rows = messageLogRepository.findAllWithPatientOrderByIdDesc()
                .stream()
                .filter(m -> status == null || status.isBlank()
                        || m.getStatus().name().equalsIgnoreCase(status.trim()))
                .filter(m -> channel == null || channel.isBlank()
                        || m.getChannel().name().equalsIgnoreCase(channel.trim()))
                .filter(m -> kind == null || kind.isBlank()
                        || m.getKind().name().equalsIgnoreCase(kind.trim()))
                .limit(cap)
                .map(Dtos.MessageLogDto::from)
                .toList();
        return ResponseEntity.ok(rows);
    }

    /* ---------- Item C3: triggers ---------- */

    /**
     * Manual confirmation for one desk appointment: any APPOINTMENT visit
     * still in BOOKED state (public bookings confirm automatically; desk
     * bookings only when the desk presses «تأكيد»). The response is the
     * list of log rows the fallback chain created (1–2).
     */
    @PostMapping("/visits/{visitId}/confirm")
    public ResponseEntity<?> confirmVisit(@PathVariable Long visitId,
                                          Authentication authentication) {
        ResponseEntity<?> denied = gateDesk(authentication);
        if (denied != null) {
            return denied;
        }
        Optional<Visit> found = visitRepository.findByIdWithPatient(visitId);
        if (found.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "VISIT_NOT_FOUND"));
        }
        Visit visit = found.get();
        if (visit.getType() != Visit.VisitType.APPOINTMENT) {
            return ResponseEntity.badRequest().body(Map.of("error", "NOT_AN_APPOINTMENT"));
        }
        if (visit.getStatus() != Visit.VisitStatus.BOOKED) {
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "VISIT_NOT_BOOKABLE_STATE", "status", visit.getStatus().name()));
        }
        Patient patient = visit.getPatient();
        if (patient.getPhone() == null || patient.getPhone().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "NO_PHONE"));
        }
        try {
            // Re-fetch each row with its patient + visit joined: the send
            // path's saves MERGE the row, so the returned instance carries
            // a lazy patient proxy that DTO mapping cannot read outside a
            // session (open-in-view is off).
            List<Dtos.MessageLogDto> rows = triggerService.confirmVisit(actor(authentication), visit)
                    .stream()
                    .map(r -> messageLogRepository.findByIdWithPatientAndVisit(r.getId()).orElse(r))
                    .map(Dtos.MessageLogDto::from)
                    .toList();
            return ResponseEntity.ok(rows);
        } catch (CommsException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }

    /**
     * Delay blast to everyone expected today. Audited as DELAY_NOTIFY with
     * the minutes and the per-visit outcome counts (no names, no numbers).
     */
    @PostMapping("/delay")
    public ResponseEntity<?> delayNotify(@RequestBody Dtos.DelayNotifyRequest request,
                                         Authentication authentication,
                                         HttpServletRequest httpRequest) {
        ResponseEntity<?> denied = gateDesk(authentication);
        if (denied != null) {
            return denied;
        }
        Integer minutes = request != null ? request.minutes() : null;
        if (minutes == null || minutes < 5 || minutes > 240) {
            return ResponseEntity.badRequest().body(Map.of("error", "INVALID_DELAY"));
        }
        AppUser actor = actor(authentication);
        TriggerService.DelayResult result = triggerService.notifyDelay(actor, minutes);
        auditService.log(actor != null ? actor.getId() : null, authentication.getName(),
                "DELAY_NOTIFY",
                "minutes=" + minutes + " targeted=" + result.targeted()
                        + " sent=" + result.sent() + " failed=" + result.failed()
                        + " skipped=" + result.skipped(),
                httpRequest, true);
        return ResponseEntity.ok(new Dtos.DelayNotifyResultDto(
                result.targeted(), result.sent(), result.failed(), result.skipped()));
    }

    /**
     * Resend of ONE failed log row: a NEW row on the SAME channel + kind;
     * the original is never modified. Parameters are recomputed from the
     * linked visit (a confirmation/reminder re-renders from the visit's
     * current date/time; a delay reuses the delay text stored in the
     * original row's params summary); a TEST row resends as a fresh TEST
     * to the same phone with the standard sample parameters.
     */
    @PostMapping("/log/{id}/resend")
    public ResponseEntity<?> resend(@PathVariable Long id,
                                    Authentication authentication) {
        ResponseEntity<?> denied = gateDesk(authentication);
        if (denied != null) {
            return denied;
        }
        Optional<MessageLog> found = messageLogRepository.findByIdWithPatientAndVisit(id);
        if (found.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "LOG_NOT_FOUND"));
        }
        MessageLog original = found.get();
        if (original.getStatus() != MessageLog.Status.FAILED) {
            return ResponseEntity.badRequest().body(Map.of("error", "NOT_FAILED"));
        }
        Visit visit = original.getVisit();
        Patient patient = visit != null ? visit.getPatient() : original.getPatient();
        try {
            MessageLog row = messageService.send(actor(authentication), patient, visit,
                    original.getChannel(), original.getKind(),
                    original.getRecipientPhone(), resendParams(original));
            return ResponseEntity.ok(Dtos.MessageLogDto.from(
                    messageLogRepository.findByIdWithPatientAndVisit(row.getId()).orElse(row)));
        } catch (CommsException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }

    /** The parameters a resend sends with (see resend's javadoc for the rules). */
    private List<String> resendParams(MessageLog original) {
        if (original.getKind() == MessageLog.Kind.TEST || original.getVisit() == null) {
            if (original.getKind() == MessageLog.Kind.TEST) {
                return List.of(
                        "مريض تجريبي",
                        triggerService.clinicName(),
                        LocalDate.now().plusDays(1).format(DATE_FMT),
                        "09:30");
            }
            String summary = original.getParamsSummary();
            return summary == null || summary.isBlank()
                    ? List.of() : List.of(summary.split(" \\| "));
        }
        Visit visit = original.getVisit();
        Patient patient = visit.getPatient();
        if (original.getKind() == MessageLog.Kind.DELAY) {
            return List.of(TriggerService.patientName(patient), triggerService.clinicName(),
                    storedParam(original.getParamsSummary(), 2));
        }
        return TriggerService.visitParams(patient, visit, triggerService.clinicName());
    }

    /** Segment idx of a stored «a | b | c» params summary ("" when absent). */
    private static String storedParam(String summary, int idx) {
        if (summary == null || summary.isBlank()) {
            return "";
        }
        String[] parts = summary.split(" \\| ");
        return idx < parts.length ? parts[idx] : "";
    }
}
