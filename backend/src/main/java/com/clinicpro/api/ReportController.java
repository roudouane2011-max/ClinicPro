package com.clinicpro.api;

import com.clinicpro.report.ReportService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.Map;

/**
 * Basic reports (Item 7, spec §2 Core-7). The figures mix activity counts
 * with FINANCIAL aggregates (income, outstanding balances), so reading them
 * is restricted to DOCTOR + RECEPTION — the two roles that run the desk and
 * the till. ASSISTANT gets 403, enforced HERE in the core (hiding the nav
 * entry in the UI is only cosmetic). Unauthenticated callers get 401 from
 * the security chain, like every /api endpoint.
 *
 * Modes: ?date=YYYY-MM-DD for one day (default: today), ?month=YYYY-MM for
 * a whole month (same fields plus the per-day breakdown). When both are
 * given, month wins.
 */
@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    private boolean isDoctorOrReception(Authentication authentication) {
        return authentication.getAuthorities().stream().anyMatch(a ->
                "ROLE_DOCTOR".equals(a.getAuthority()) || "ROLE_RECEPTION".equals(a.getAuthority()));
    }

    @GetMapping("/summary")
    public ResponseEntity<?> summary(@RequestParam(required = false) LocalDate date,
                                     @RequestParam(required = false) String month,
                                     Authentication authentication) {
        if (!isDoctorOrReception(authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "REPORTS_DOCTOR_OR_RECEPTION"));
        }
        if (month != null && !month.isBlank()) {
            try {
                return ResponseEntity.ok(reportService.month(YearMonth.parse(month.trim())));
            } catch (DateTimeParseException e) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(Map.of("error", "BAD_MONTH", "month", month));
            }
        }
        return ResponseEntity.ok(reportService.day(date != null ? date : LocalDate.now()));
    }
}
