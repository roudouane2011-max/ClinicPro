package com.clinicpro.api;

import com.clinicpro.audit.AuditService;
import com.clinicpro.cash.CashException;
import com.clinicpro.cash.CashRegisterService;
import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.CashClosing;
import com.clinicpro.repo.CashClosingRepository;
import com.clinicpro.repo.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

/**
 * Daily cash closing (Item 6, architecture §2 `cash_closings`).
 *
 * Closing the day is an end-of-day FINANCIAL CONTROL, so it is DOCTOR-only
 * (the desk takes money; the doctor counts it and locks the day) — enforced
 * here in the core, reception gets 403. The closing itself is created by
 * CashRegisterService ONLY when the counted cash equals the day's receipts
 * total exactly; a mismatch is rejected with the difference in the error
 * body and nothing is stored. Both outcomes are audited (CASH_CLOSE,
 * success true/false).
 */
@RestController
@RequestMapping("/api/cash")
public class CashController {

    private final CashClosingRepository closingRepository;
    private final UserRepository userRepository;
    private final CashRegisterService cashService;
    private final AuditService auditService;

    public CashController(CashClosingRepository closingRepository,
                          UserRepository userRepository,
                          CashRegisterService cashService,
                          AuditService auditService) {
        this.closingRepository = closingRepository;
        this.userRepository = userRepository;
        this.cashService = cashService;
        this.auditService = auditService;
    }

    private boolean isDoctor(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_DOCTOR".equals(a.getAuthority()));
    }

    private AppUser actor(Authentication authentication) {
        return userRepository.findByUsername(authentication.getName()).orElse(null);
    }

    private void audit(Authentication authentication, HttpServletRequest request,
                       String target, boolean success) {
        AppUser actor = actor(authentication);
        auditService.log(actor != null ? actor.getId() : null, authentication.getName(),
                "CASH_CLOSE", target, request, success);
    }

    private Dtos.CashClosingDto toDto(CashClosing closing) {
        String name = closing.getClosedBy() != null
                ? userRepository.findById(closing.getClosedBy()).map(AppUser::getFullName).orElse(null)
                : null;
        return Dtos.CashClosingDto.from(closing, name);
    }

    /* ---------- Live day summary ---------- */

    @GetMapping("/day")
    public ResponseEntity<?> day(@RequestParam(required = false) LocalDate date) {
        LocalDate day = date != null ? date : LocalDate.now();
        long[] totals = cashService.dayTotals(day);
        CashClosing closing = closingRepository.findByClosingDate(day).orElse(null);
        return ResponseEntity.ok(new Dtos.CashDayDto(day, totals[0], totals[1], totals[2],
                closing != null, closing != null ? toDto(closing) : null));
    }

    /* ---------- Close the day (doctor only, exact match or rejection) ---------- */

    @PostMapping("/close")
    public ResponseEntity<?> close(@Valid @RequestBody Dtos.CloseDayRequest request,
                                   Authentication authentication, HttpServletRequest httpRequest) {
        if (!isDoctor(authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "DOCTOR_ONLY"));
        }
        String target = "cash:" + request.date();
        try {
            CashClosing closing = cashService.closeDay(actor(authentication),
                    request.date(), request.countedPaid());
            audit(authentication, httpRequest, target, true);
            return ResponseEntity.status(HttpStatus.CREATED).body(toDto(closing));
        } catch (CashException e) {
            // Rejected closings are audited too (success=false): the attempt is
            // part of the financial trail.
            audit(authentication, httpRequest, target, false);
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }
}
