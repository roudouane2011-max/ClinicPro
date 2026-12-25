package com.clinicpro.api;

import com.clinicpro.audit.AuditService;
import com.clinicpro.cash.CashException;
import com.clinicpro.cash.CashRegisterService;
import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.ClinicSetting;
import com.clinicpro.domain.Patient;
import com.clinicpro.domain.Payment;
import com.clinicpro.repo.ClinicSettingRepository;
import com.clinicpro.repo.PatientRepository;
import com.clinicpro.repo.PaymentRepository;
import com.clinicpro.repo.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Cash receipts (Item 6, spec §2 Core-5, architecture §2 `payments`).
 *
 * Who may take money: RECEPTION (the desk runs the till) and DOCTOR.
 * ASSISTANT gets 403 — enforced HERE in the core. Reading lists/balances is
 * open to any authenticated role (amounts are desk data, not medical
 * content). A payment row is immutable once issued: there is no PUT/DELETE.
 *
 * All business rules (free-contrôle due, overpayment cap, closed-day lock,
 * per-year receipt numbering) live in CashRegisterService; this controller
 * stays non-transactional like Items 1–5 (REQUIRES_NEW audit + SQLite).
 */
@RestController
@RequestMapping("/api")
public class PaymentController {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private final PaymentRepository paymentRepository;
    private final PatientRepository patientRepository;
    private final ClinicSettingRepository settingRepository;
    private final UserRepository userRepository;
    private final CashRegisterService cashService;
    private final AuditService auditService;

    public PaymentController(PaymentRepository paymentRepository,
                             PatientRepository patientRepository,
                             ClinicSettingRepository settingRepository,
                             UserRepository userRepository,
                             CashRegisterService cashService,
                             AuditService auditService) {
        this.paymentRepository = paymentRepository;
        this.patientRepository = patientRepository;
        this.settingRepository = settingRepository;
        this.userRepository = userRepository;
        this.cashService = cashService;
        this.auditService = auditService;
    }

    private boolean mayTakeMoney(Authentication authentication) {
        return authentication.getAuthorities().stream().anyMatch(a ->
                "ROLE_RECEPTION".equals(a.getAuthority()) || "ROLE_DOCTOR".equals(a.getAuthority()));
    }

    private AppUser actor(Authentication authentication) {
        return userRepository.findByUsername(authentication.getName()).orElse(null);
    }

    private void audit(Authentication authentication, HttpServletRequest request,
                       String action, String target) {
        AppUser actor = actor(authentication);
        auditService.log(actor != null ? actor.getId() : null, authentication.getName(),
                action, target, request, true);
    }

    private Map<Long, String> userNames(List<Payment> payments) {
        Map<Long, String> names = new HashMap<>();
        List<Long> ids = payments.stream().map(Payment::getReceivedBy)
                .filter(java.util.Objects::nonNull).distinct().toList();
        if (!ids.isEmpty()) {
            for (AppUser u : userRepository.findAllById(ids)) {
                names.put(u.getId(), u.getFullName());
            }
        }
        return names;
    }

    private Dtos.PaymentDto toDto(Payment p, Map<Long, String> names) {
        return Dtos.PaymentDto.from(p, names.get(p.getReceivedBy()),
                cashService.balanceAfter(p));
    }

    /* ---------- Issue a receipt ---------- */

    @PostMapping("/payments")
    public ResponseEntity<?> create(@Valid @RequestBody Dtos.PaymentRequest request,
                                    Authentication authentication, HttpServletRequest httpRequest) {
        if (!mayTakeMoney(authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "CASHIER_ONLY"));
        }
        try {
            Payment payment = cashService.createPayment(actor(authentication),
                    request.patientId(), request.visitId(), request.treatmentStageId(),
                    request.amountDue(), request.amountPaid(),
                    Boolean.TRUE.equals(request.freeControle()));
            // Re-read with the patient/visit graph for the DTO.
            Payment full = paymentRepository.findByIdFull(payment.getId()).orElse(payment);
            audit(authentication, httpRequest, "PAYMENT_CREATE",
                    "payment:" + full.getId() + " receipt:" + full.getReceiptNo());
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(toDto(full, userNames(List.of(full))));
        } catch (CashException e) {
            return ResponseEntity.status(e.getStatus()).body(e.body());
        }
    }

    /* ---------- Reads ---------- */

    @GetMapping("/payments")
    public ResponseEntity<?> dayList(@RequestParam(required = false) LocalDate date) {
        LocalDate day = date != null ? date : LocalDate.now();
        List<Payment> list = paymentRepository.findByDayFull(
                day.atStartOfDay(), day.plusDays(1).atStartOfDay());
        Map<Long, String> names = userNames(list);
        return ResponseEntity.ok(list.stream().map(p -> toDto(p, names)).toList());
    }

    @GetMapping("/patients/{patientId}/payments")
    public ResponseEntity<?> patientPayments(@PathVariable Long patientId) {
        if (patientRepository.findByIdAndDeletedAtIsNull(patientId).isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "PATIENT_NOT_FOUND"));
        }
        List<Payment> list = paymentRepository.findByPatientIdFull(patientId);
        Map<Long, String> names = userNames(list);
        return ResponseEntity.ok(list.stream().map(p -> toDto(p, names)).toList());
    }

    @GetMapping("/patients/{patientId}/balance")
    public ResponseEntity<?> patientBalance(@PathVariable Long patientId) {
        if (patientRepository.findByIdAndDeletedAtIsNull(patientId).isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "PATIENT_NOT_FOUND"));
        }
        long[] balance = cashService.balanceOf(patientId);
        return ResponseEntity.ok(
                new Dtos.PatientBalanceDto(patientId, balance[0], balance[1], balance[2]));
    }

    /**
     * The settings default fee, readable by any authenticated role (the
     * settings themselves are doctor-only under /api/admin, but the desk
     * needs the default to prefill the payment form). Null when unset.
     */
    @GetMapping("/payments/default-fee")
    public ResponseEntity<?> defaultFee() {
        ClinicSetting setting = settingRepository.findById("default_fee_dzd").orElse(null);
        Integer fee = null;
        if (setting != null && setting.getValue() != null && !setting.getValue().isBlank()) {
            try {
                fee = Integer.parseInt(setting.getValue().trim());
            } catch (NumberFormatException ignored) {
                fee = null;
            }
        }
        Map<String, Object> body = new HashMap<>();
        body.put("defaultFeeDzd", fee);
        return ResponseEntity.ok(body);
    }

    /* ---------- Receipt print (bilingual, the clinic's own document) ---------- */

    @GetMapping(value = "/payments/{id}/receipt", produces = MediaType.TEXT_HTML_VALUE + ";charset=UTF-8")
    public ResponseEntity<String> receipt(@PathVariable Long id,
                                          Authentication authentication, HttpServletRequest httpRequest) {
        Payment payment = paymentRepository.findByIdFull(id).orElse(null);
        if (payment == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("{\"error\":\"PAYMENT_NOT_FOUND\"}");
        }
        audit(authentication, httpRequest, "RECEIPT_PRINT", "payment:" + id);
        String receivedByName = payment.getReceivedBy() != null
                ? userRepository.findById(payment.getReceivedBy()).map(AppUser::getFullName).orElse(null)
                : null;
        String html = renderReceiptHtml(payment, receivedByName, httpRequest);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/html;charset=UTF-8"))
                .body(html);
    }

    private String renderReceiptHtml(Payment payment, String receivedByName,
                                     HttpServletRequest request) {
        Map<String, String> s = settings();
        Patient patient = payment.getPatient();
        long balanceAfter = cashService.balanceAfter(payment);
        String base = request.getScheme() + "://" + request.getServerName() + ":" + request.getServerPort();

        StringBuilder h = new StringBuilder();
        h.append("<!DOCTYPE html>\n<html lang=\"ar\" dir=\"rtl\">\n<head>\n<meta charset=\"UTF-8\">\n");
        h.append("<title>وصل دفع — Reçu de paiement</title>\n<style>\n");
        h.append("@font-face { font-family: 'Almarai'; src: url('").append(base)
                .append("/fonts/Almarai-Regular.ttf') format('truetype'); font-weight: 400; }\n");
        h.append("@font-face { font-family: 'Almarai'; src: url('").append(base)
                .append("/fonts/Almarai-Bold.ttf') format('truetype'); font-weight: 700; }\n");
        h.append("@page { size: A5 portrait; margin: 10mm; }\n");
        h.append("* { box-sizing: border-box; margin: 0; padding: 0; }\n");
        h.append("body { font-family: 'Almarai', sans-serif; color: #0F172A; font-size: 12.5px; line-height: 1.6; }\n");
        h.append(".ltr { direction: ltr; unicode-bidi: isolate; }\n");
        h.append("header { text-align: center; border-bottom: 2px solid #1D4ED8; padding-bottom: 8px; margin-bottom: 10px; }\n");
        h.append(".clinic-name { font-size: 1.55em; font-weight: 700; color: #1D4ED8; }\n");
        h.append(".doctor-name { font-size: 1.12em; font-weight: 700; }\n");
        h.append(".specialty { color: #B45309; font-weight: 700; font-size: .95em; }\n");
        h.append(".contact { color: #64748B; font-size: .9em; }\n");
        h.append("h1.title { text-align: center; font-size: 1.3em; font-weight: 700; margin: 8px 0 10px; }\n");
        h.append(".box { border: 1px solid #E2E8F0; border-radius: 10px; padding: 10px 14px; margin-bottom: 12px; }\n");
        h.append(".row { display: flex; justify-content: space-between; gap: 16px; padding: 3px 0; }\n");
        h.append(".row .lbl { color: #64748B; }\n");
        h.append(".row .val { font-weight: 700; }\n");
        h.append(".row.reste { border-top: 1px dashed #E2E8F0; margin-top: 6px; padding-top: 8px; font-size: 1.1em; }\n");
        h.append(".free { text-align: center; color: #B45309; font-weight: 700; margin-bottom: 10px; }\n");
        h.append(".sign { text-align: left; margin-top: 26px; }\n");
        h.append(".sign .lbl { color: #334155; }\n");
        h.append(".toolbar { text-align: center; margin-bottom: 14px; }\n");
        h.append(".toolbar button { font-family: inherit; font-size: 14px; font-weight: 700; background: #1D4ED8; color: #fff; border: none; border-radius: 10px; padding: 10px 22px; cursor: pointer; }\n");
        h.append("@media print { .toolbar { display: none; } }\n");
        h.append("</style>\n</head>\n<body>\n");

        h.append("<div class=\"toolbar\"><button type=\"button\" onclick=\"window.print()\">طباعة — Imprimer</button></div>\n");

        h.append("<header>\n");
        if (!s.get("clinic_name").isEmpty()) {
            h.append("<div class=\"clinic-name\">").append(esc(s.get("clinic_name"))).append("</div>\n");
        }
        if (!s.get("doctor_name").isEmpty()) {
            h.append("<div class=\"doctor-name\">").append(esc(s.get("doctor_name"))).append("</div>\n");
        }
        if (!s.get("specialty").isEmpty()) {
            h.append("<div class=\"specialty\">").append(esc(s.get("specialty"))).append("</div>\n");
        }
        List<String> contact = new ArrayList<>();
        if (!s.get("phone").isEmpty()) contact.add(s.get("phone"));
        if (!s.get("address").isEmpty()) contact.add(s.get("address"));
        if (!contact.isEmpty()) {
            h.append("<div class=\"contact\">").append(esc(String.join(" · ", contact))).append("</div>\n");
        }
        h.append("</header>\n");

        h.append("<h1 class=\"title\">وصل دفع — <span class=\"ltr\">Reçu de paiement</span></h1>\n");

        if (payment.isFreeControle()) {
            h.append("<div class=\"free\">متابعة مجانية — Contrôle gratuit</div>\n");
        }

        h.append("<div class=\"box\">\n");
        row(h, "رقم الوصل", "N° de reçu", String.valueOf(payment.getReceiptNo()));
        row(h, "التاريخ", "Date",
                payment.getCreatedAt().format(DATE_FMT) + " · " + payment.getCreatedAt().format(TIME_FMT));
        row(h, "المريض", "Patient", patient.getLastName() + " " + patient.getFirstName());
        row(h, "رقم الملف", "N° dossier", String.valueOf(patient.getFileNo()));
        if (payment.getVisit() != null) {
            row(h, "تاريخ الزيارة", "Date de visite",
                    payment.getVisit().getVisitDate().format(DATE_FMT));
        }
        h.append("</div>\n");

        h.append("<div class=\"box\">\n");
        row(h, "المبلغ المستحق", "Montant dû", payment.getAmountDue() + " دج — DA");
        row(h, "المبلغ المقبوض", "Montant reçu", payment.getAmountPaid() + " دج — DA");
        h.append("<div class=\"row reste\"><span class=\"lbl\">الرصيد المتبقي — <span class=\"ltr\">Reste à payer</span> :</span> ")
                .append("<span class=\"val\">").append(balanceAfter).append(" دج — DA</span></div>\n");
        h.append("</div>\n");

        if (receivedByName != null && !receivedByName.isBlank()) {
            h.append("<div class=\"box\">\n");
            row(h, "استلمها", "Reçu par", receivedByName);
            h.append("</div>\n");
        }

        h.append("<div class=\"sign\"><span class=\"lbl\">إمضاء المستلم — <span class=\"ltr\">Signature</span></span></div>\n");
        h.append("</body>\n</html>");
        return h.toString();
    }

    private void row(StringBuilder h, String arLabel, String frLabel, String value) {
        h.append("<div class=\"row\"><span class=\"lbl\">").append(arLabel).append(" — ")
                .append(frLabel).append(" :</span> <span class=\"val\">")
                .append(esc(value)).append("</span></div>\n");
    }

    private Map<String, String> settings() {
        Map<String, String> map = new HashMap<>();
        for (ClinicSetting setting : settingRepository.findAll()) {
            map.put(setting.getKey(), setting.getValue() != null ? setting.getValue() : "");
        }
        for (String key : List.of("clinic_name", "doctor_name", "specialty", "phone", "address",
                "default_fee_dzd", "prescription_header", "prescription_footer")) {
            map.putIfAbsent(key, "");
        }
        return map;
    }

    private String esc(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
