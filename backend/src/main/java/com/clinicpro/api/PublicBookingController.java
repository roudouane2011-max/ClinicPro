package com.clinicpro.api;

import com.clinicpro.booking.BookingException;
import com.clinicpro.booking.BookingRateLimiter;
import com.clinicpro.booking.PublicBookingService;
import com.clinicpro.comms.TriggerService;
import com.clinicpro.domain.ClinicSetting;
import com.clinicpro.domain.ModuleLicence;
import com.clinicpro.domain.Visit;
import com.clinicpro.module.ModuleGuard;
import com.clinicpro.repo.ClinicSettingRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The PUBLIC face of the Booking & Comms module (Phase 3, Item C1): the
 * booking page and its API, reachable WITHOUT authentication through the
 * clinic's own link slug (see BookingLinkController). These are the only
 * routes SecurityConfig opens to the world, and they are paranoid by
 * design:
 *
 *  - The slug is the capability: module off, slug empty or slug unknown
 *    all answer the SAME generic 404 — the page never even confirms the
 *    clinic exists.
 *  - The info endpoint exposes only the clinic's own display identity
 *    (name / doctor / specialty / address / phone / hours / logo) and the
 *    bookable window. There is NO lookup of any kind: nothing about any
 *    patient is ever returned, to anyone.
 *  - Booking creation is validated in PublicBookingService; this layer
 *    adds the per-IP rate limit (429) and the honeypot (a filled trap
 *    field gets a fake 201 and stores NOTHING).
 */
@RestController
public class PublicBookingController {

    private static final MediaType HTML_UTF8 = new MediaType("text", "html", StandardCharsets.UTF_8);
    private static final String NOT_FOUND_PAGE = """
            <!DOCTYPE html>
            <html lang="ar" dir="rtl"><head><meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <title>404</title></head>
            <body style="font-family:sans-serif;background:#F6F8FC;color:#0F172A;text-align:center;padding:64px 16px">
            <h1>404</h1><p>الصفحة غير موجودة — Page introuvable</p></body></html>
            """;

    private final ModuleGuard moduleGuard;
    private final ClinicSettingRepository settingRepository;
    private final PublicBookingService bookingService;
    private final BookingRateLimiter rateLimiter;
    private final TriggerService triggerService;
    private final Path dataDir;
    private final String pageTemplate;

    public PublicBookingController(ModuleGuard moduleGuard,
                                   ClinicSettingRepository settingRepository,
                                   PublicBookingService bookingService,
                                   BookingRateLimiter rateLimiter,
                                   TriggerService triggerService,
                                   @Value("${clinicpro.data-dir:./data}") String dataDir) {
        this.moduleGuard = moduleGuard;
        this.settingRepository = settingRepository;
        this.bookingService = bookingService;
        this.rateLimiter = rateLimiter;
        this.triggerService = triggerService;
        this.dataDir = Path.of(dataDir);
        try {
            this.pageTemplate = new ClassPathResource("templates/book.html")
                    .getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("templates/book.html missing from the classpath", e);
        }
    }

    /* ---------- the slug gate ---------- */

    /** The one check behind every public route: module on + exact slug match. */
    private boolean slugValid(String slug) {
        if (slug == null || slug.isBlank()
                || !moduleGuard.isEnabled(ModuleLicence.ModuleCode.BOOKING_COMMS)) {
            return false;
        }
        String stored = settingValue("booking_slug");
        return !stored.isBlank() && stored.equals(slug);
    }

    private String settingValue(String key) {
        return settingRepository.findById(key).map(ClinicSetting::getValue).orElse("");
    }

    private static ResponseEntity<?> apiNotFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "NOT_FOUND"));
    }

    /* ---------- the page ---------- */

    @GetMapping("/book/{slug}")
    public ResponseEntity<String> page(@PathVariable String slug) {
        if (!slugValid(slug)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .contentType(HTML_UTF8).body(NOT_FOUND_PAGE);
        }
        return ResponseEntity.ok().contentType(HTML_UTF8).body(pageTemplate);
    }

    /* ---------- the API ---------- */

    @GetMapping("/api/public/{slug}/info")
    public ResponseEntity<?> info(@PathVariable String slug) {
        if (!slugValid(slug)) {
            return apiNotFound();
        }
        List<Dtos.PublicDayDto> days = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (int i = 0; i <= PublicBookingService.WINDOW_DAYS; i++) {
            // No slot grid exists in the product: every day of the window is
            // bookable, the patient picks a free time inside clinic hours.
            days.add(new Dtos.PublicDayDto(today.plusDays(i).toString(), true));
        }
        boolean hasLogo = !settingValue("clinic_logo").isBlank()
                && Files.isRegularFile(dataDir.resolve(settingValue("clinic_logo")));
        return ResponseEntity.ok(new Dtos.PublicClinicInfoDto(
                settingValue("clinic_name"), settingValue("doctor_name"), settingValue("specialty"),
                settingValue("address"), settingValue("phone"), settingValue("clinic_hours"),
                hasLogo, days));
    }

    /** The clinic's uploaded logo for the public page (same stored file as /api/branding/logo). */
    @GetMapping("/api/public/{slug}/logo")
    public ResponseEntity<byte[]> logo(@PathVariable String slug) {
        if (!slugValid(slug)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        String stored = settingValue("clinic_logo");
        if (stored.isBlank()) {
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
        MediaType mediaType = "image/png".equals(settingValue("clinic_logo_type"))
                ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok().contentType(mediaType).body(bytes);
    }

    @PostMapping("/api/public/{slug}/book")
    public ResponseEntity<?> book(@PathVariable String slug,
                                  @RequestBody Dtos.PublicBookingRequest request,
                                  HttpServletRequest httpRequest) {
        if (!slugValid(slug)) {
            return apiNotFound();
        }
        if (!rateLimiter.tryAcquire(clientIp(httpRequest))) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(Map.of("error", "RATE_LIMITED"));
        }
        // Honeypot: a human never sees (or fills) the `website` field. A bot
        // that fills it gets a perfectly normal-looking 201 — and no visit,
        // no patient, nothing stored.
        if (request.website() != null && !request.website().isBlank()) {
            String fakeRef = "CP-" + ThreadLocalRandom.current().nextInt(1000, 100000);
            return ResponseEntity.status(HttpStatus.CREATED).body(new Dtos.PublicBookingResponse(
                    fakeRef,
                    request.date() != null ? request.date() : "",
                    request.time() != null ? request.time() : ""));
        }
        try {
            Visit visit = bookingService.book(request.fullName(), request.phone(),
                    request.birthDate(), request.date(), request.time(), request.reason());
            // Item C3: the automatic booking confirmation. Fired strictly
            // AFTER the booking committed, through the fallback chain, and
            // failure-isolated inside TriggerService — a messaging failure
            // (or no configured channel) can never fail this booking; its
            // only trace is the message_log row.
            triggerService.onPublicBooking(visit);
            return ResponseEntity.status(HttpStatus.CREATED).body(new Dtos.PublicBookingResponse(
                    "CP-" + visit.getId(),
                    visit.getVisitDate().toString(),
                    visit.getAppointmentTime() != null
                            ? visit.getAppointmentTime().toString() : ""));
        } catch (BookingException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }

    /** First X-Forwarded-For entry when present (the AuditService rule), else the socket peer. */
    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
