package com.clinicpro.api;

import com.clinicpro.audit.AuditService;
import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.ClinicSetting;
import com.clinicpro.domain.Consultation;
import com.clinicpro.domain.DrugCatalog;
import com.clinicpro.domain.Patient;
import com.clinicpro.domain.Prescription;
import com.clinicpro.domain.PrescriptionItem;
import com.clinicpro.repo.ClinicSettingRepository;
import com.clinicpro.repo.ConsultationRepository;
import com.clinicpro.repo.DrugCatalogRepository;
import com.clinicpro.repo.PatientRepository;
import com.clinicpro.repo.PrescriptionItemRepository;
import com.clinicpro.repo.PrescriptionRepository;
import com.clinicpro.repo.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Prescriptions (Item 5, spec §2 Core-4, architecture §2 `prescriptions` +
 * `prescription_items`).
 *
 * A prescription is medical content, exactly like the consultation sheet:
 * create / read / print are DOCTOR-only, enforced HERE in the core (403 for
 * reception and assistant on every verb).
 *
 * Item identity is SNAPSHOTTED at creation (dci / brand / form copied from
 * the catalog, or the free text exactly as typed): later catalog edits or
 * deactivations never change a written prescription. «Re-prescribe»
 * duplicates a previous prescription onto another consultation OF THE SAME
 * PATIENT, copying the snapshots as-is.
 *
 * The printed sheet is the CLINIC's own document (header from
 * clinic_settings) — no official state form, numbering or format is claimed
 * anywhere on it. Every print GET increments printed_count and is audited
 * (PRESCRIPTION_PRINT), so reprints are counted.
 *
 * No @Transactional on this controller — audit writes are REQUIRES_NEW and
 * SQLite would lock (Items 1–4 lesson).
 */
@RestController
@RequestMapping("/api")
public class PrescriptionController {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final PrescriptionRepository prescriptionRepository;
    private final PrescriptionItemRepository itemRepository;
    private final ConsultationRepository consultationRepository;
    private final PatientRepository patientRepository;
    private final DrugCatalogRepository drugRepository;
    private final ClinicSettingRepository settingRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final Path dataDir;

    public PrescriptionController(PrescriptionRepository prescriptionRepository,
                                  PrescriptionItemRepository itemRepository,
                                  ConsultationRepository consultationRepository,
                                  PatientRepository patientRepository,
                                  DrugCatalogRepository drugRepository,
                                  ClinicSettingRepository settingRepository,
                                  UserRepository userRepository,
                                  AuditService auditService,
                                  @Value("${clinicpro.data-dir:./data}") String dataDir) {
        this.prescriptionRepository = prescriptionRepository;
        this.itemRepository = itemRepository;
        this.consultationRepository = consultationRepository;
        this.patientRepository = patientRepository;
        this.drugRepository = drugRepository;
        this.settingRepository = settingRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.dataDir = Path.of(dataDir);
    }

    private boolean isDoctor(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_DOCTOR".equals(a.getAuthority()));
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

    private static ResponseEntity<?> doctorOnly() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "DOCTOR_ONLY"));
    }

    private Dtos.PrescriptionDto toDto(Prescription p, List<PrescriptionItem> items) {
        return new Dtos.PrescriptionDto(p.getId(), p.getConsultation().getId(),
                p.getPatient().getId(), p.getDoctorId(), p.getPrintedCount(), p.getCreatedAt(),
                items.stream().map(Dtos.PrescriptionItemDto::from).toList());
    }

    private Dtos.PrescriptionDto toDto(Prescription p) {
        return toDto(p, itemRepository.findByPrescriptionIdOrderByIdAsc(p.getId()));
    }

    /* ---------- Create ---------- */

    @PostMapping("/consultations/{consultationId}/prescriptions")
    public ResponseEntity<?> create(@PathVariable Long consultationId,
                                    @Valid @RequestBody Dtos.CreatePrescriptionRequest request,
                                    Authentication authentication, HttpServletRequest httpRequest) {
        if (!isDoctor(authentication)) {
            return doctorOnly();
        }
        Consultation consultation = consultationRepository.findById(consultationId).orElse(null);
        if (consultation == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "CONSULTATION_NOT_FOUND"));
        }
        // Resolve + validate every line BEFORE writing anything.
        List<PrescriptionItem> lines = new ArrayList<>();
        for (Dtos.PrescriptionItemRequest line : request.items()) {
            boolean hasDrug = line.drugId() != null;
            boolean hasFree = line.freeText() != null && !line.freeText().isBlank();
            if (hasDrug == hasFree) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(Map.of("error", "INVALID_ITEM"));
            }
            PrescriptionItem item = new PrescriptionItem();
            if (hasDrug) {
                DrugCatalog drug = drugRepository.findById(line.drugId()).orElse(null);
                if (drug == null) {
                    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                            .body(Map.of("error", "DRUG_NOT_FOUND", "drugId", line.drugId()));
                }
                // SNAPSHOT: the catalog identity is copied now and never re-read.
                item.setDrugId(drug.getId());
                item.setFreeText(false);
                item.setDciSnapshot(drug.getDci());
                item.setBrandSnapshot(drug.getBrandName());
                item.setFormSnapshot(drug.getForm());
            } else {
                item.setDrugId(null);
                item.setFreeText(true);
                item.setDciSnapshot(line.freeText().trim());
                item.setBrandSnapshot(null);
                item.setFormSnapshot(null);
            }
            item.setDosage(blankToNull(line.dosage()));
            item.setFrequency(blankToNull(line.frequency()));
            item.setDuration(blankToNull(line.duration()));
            item.setQuantity(blankToNull(line.quantity()));
            item.setInstructions(blankToNull(line.instructions()));
            lines.add(item);
        }
        Prescription prescription = new Prescription();
        prescription.setConsultation(consultation);
        prescription.setPatient(consultation.getPatient());
        AppUser actor = actor(authentication);
        prescription.setDoctorId(actor != null ? actor.getId() : null);
        prescriptionRepository.save(prescription);
        for (PrescriptionItem item : lines) {
            item.setPrescription(prescription);
            itemRepository.save(item);
        }
        audit(authentication, httpRequest, "PRESCRIPTION_CREATE", "prescription:" + prescription.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(prescription, lines));
    }

    /* ---------- Reads ---------- */

    @GetMapping("/consultations/{consultationId}/prescriptions")
    public ResponseEntity<?> listForConsultation(@PathVariable Long consultationId,
                                                 Authentication authentication) {
        if (!isDoctor(authentication)) {
            return doctorOnly();
        }
        if (!consultationRepository.existsById(consultationId)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "CONSULTATION_NOT_FOUND"));
        }
        List<Prescription> list = prescriptionRepository.findByConsultationIdFull(consultationId);
        return ResponseEntity.ok(list.stream().map(this::toDto).toList());
    }

    @GetMapping("/patients/{patientId}/prescriptions")
    public ResponseEntity<?> history(@PathVariable Long patientId, Authentication authentication) {
        if (!isDoctor(authentication)) {
            return doctorOnly();
        }
        if (patientRepository.findByIdAndDeletedAtIsNull(patientId).isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "PATIENT_NOT_FOUND"));
        }
        List<Prescription> list = prescriptionRepository.findByPatientIdFull(patientId);
        List<Long> ids = list.stream().map(Prescription::getId).toList();
        Map<Long, List<PrescriptionItem>> itemsByRx = new HashMap<>();
        if (!ids.isEmpty()) {
            for (PrescriptionItem item : itemRepository.findByPrescriptionIdInOrderByIdAsc(ids)) {
                itemsByRx.computeIfAbsent(item.getPrescription().getId(), k -> new ArrayList<>()).add(item);
            }
        }
        List<Dtos.PrescriptionHistoryDto> rows = list.stream().map(p -> {
            List<PrescriptionItem> items = itemsByRx.getOrDefault(p.getId(), List.of());
            return new Dtos.PrescriptionHistoryDto(p.getId(), p.getConsultation().getId(),
                    p.getConsultation().getVisit().getId(),
                    p.getConsultation().getVisit().getVisitDate(),
                    p.getPatient().getId(), p.getDoctorId(), p.getPrintedCount(), p.getCreatedAt(),
                    items.size(), items.stream().map(Dtos.PrescriptionItemDto::from).toList());
        }).toList();
        return ResponseEntity.ok(rows);
    }

    /* ---------- Re-prescribe (duplicate onto another consultation) ---------- */

    @PostMapping("/prescriptions/{sourceId}/duplicate")
    public ResponseEntity<?> duplicate(@PathVariable Long sourceId,
                                       @Valid @RequestBody Dtos.DuplicatePrescriptionRequest request,
                                       Authentication authentication, HttpServletRequest httpRequest) {
        if (!isDoctor(authentication)) {
            return doctorOnly();
        }
        Prescription source = prescriptionRepository.findByIdFull(sourceId).orElse(null);
        if (source == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "PRESCRIPTION_NOT_FOUND"));
        }
        Consultation target = consultationRepository.findById(request.consultationId()).orElse(null);
        if (target == null || !target.getPatient().getId().equals(source.getPatient().getId())) {
            // The target must exist AND belong to the same patient (400 otherwise).
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", "INVALID_TARGET_CONSULTATION"));
        }
        Prescription copy = new Prescription();
        copy.setConsultation(target);
        copy.setPatient(source.getPatient());
        AppUser actor = actor(authentication);
        copy.setDoctorId(actor != null ? actor.getId() : null);
        prescriptionRepository.save(copy);
        List<PrescriptionItem> lines = new ArrayList<>();
        for (PrescriptionItem src : itemRepository.findByPrescriptionIdOrderByIdAsc(source.getId())) {
            PrescriptionItem item = new PrescriptionItem();
            item.setPrescription(copy);
            item.setDrugId(src.getDrugId());
            item.setFreeText(src.isFreeText());
            item.setDciSnapshot(src.getDciSnapshot());
            item.setBrandSnapshot(src.getBrandSnapshot());
            item.setFormSnapshot(src.getFormSnapshot());
            item.setDosage(src.getDosage());
            item.setFrequency(src.getFrequency());
            item.setDuration(src.getDuration());
            item.setQuantity(src.getQuantity());
            item.setInstructions(src.getInstructions());
            itemRepository.save(item);
            lines.add(item);
        }
        audit(authentication, httpRequest, "PRESCRIPTION_DUPLICATE",
                "prescription:" + copy.getId() + " from:" + source.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(copy, lines));
    }

    /* ---------- Print (bilingual A5 / A4) ---------- */

    @GetMapping(value = "/prescriptions/{id}/print", produces = MediaType.TEXT_HTML_VALUE + ";charset=UTF-8")
    public ResponseEntity<String> print(@PathVariable Long id,
                                        @RequestParam(defaultValue = "A5") String size,
                                        @RequestParam(required = false) String tpl,
                                        Authentication authentication, HttpServletRequest httpRequest) {
        if (!isDoctor(authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("{\"error\":\"DOCTOR_ONLY\"}");
        }
        Prescription prescription = prescriptionRepository.findByIdFull(id).orElse(null);
        if (prescription == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("{\"error\":\"PRESCRIPTION_NOT_FOUND\"}");
        }
        List<PrescriptionItem> items = itemRepository.findByPrescriptionIdOrderByIdAsc(id);
        // Every print counts (architecture: reprints are counted) and is audited.
        prescription.setPrintedCount(prescription.getPrintedCount() + 1);
        prescriptionRepository.save(prescription);
        audit(authentication, httpRequest, "PRESCRIPTION_PRINT", "prescription:" + id);
        // Item 5b: the clinic's chosen template (clinic_settings) decides the
        // rendering; ?tpl=CLASSIC|LUXE overrides it for this single print only.
        String html = isLuxeTemplate(tpl)
                ? renderLuxeHtml(prescription, items, size, httpRequest)
                : renderPrintHtml(prescription, items, size, httpRequest);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/html;charset=UTF-8"))
                .body(html);
    }

    /** The effective template: explicit ?tpl= wins, else the clinic setting. */
    private boolean isLuxeTemplate(String tpl) {
        if (tpl != null && !tpl.isBlank()) {
            if ("LUXE".equalsIgnoreCase(tpl.trim())) return true;
            if ("CLASSIC".equalsIgnoreCase(tpl.trim())) return false;
        }
        return "LUXE".equalsIgnoreCase(settings().getOrDefault("prescription_template", ""));
    }

    private String renderPrintHtml(Prescription prescription, List<PrescriptionItem> items,
                                   String size, HttpServletRequest request) {
        boolean a4 = "A4".equalsIgnoreCase(size != null ? size.trim() : "");
        Map<String, String> s = settings();
        Patient patient = prescription.getPatient();
        LocalDate visitDate = prescription.getConsultation().getVisit().getVisitDate();
        String base = request.getScheme() + "://" + request.getServerName() + ":" + request.getServerPort();

        StringBuilder h = new StringBuilder();
        h.append("<!DOCTYPE html>\n<html lang=\"ar\" dir=\"rtl\">\n<head>\n<meta charset=\"UTF-8\">\n");
        h.append("<title>وصفة طبية — Ordonnance</title>\n<style>\n");
        h.append("@font-face { font-family: 'Almarai'; src: url('").append(base)
                .append("/fonts/Almarai-Regular.ttf') format('truetype'); font-weight: 400; }\n");
        h.append("@font-face { font-family: 'Almarai'; src: url('").append(base)
                .append("/fonts/Almarai-Bold.ttf') format('truetype'); font-weight: 700; }\n");
        h.append("@page { size: ").append(a4 ? "A4" : "A5").append(" portrait; margin: ")
                .append(a4 ? "14mm" : "10mm").append("; }\n");
        h.append("* { box-sizing: border-box; margin: 0; padding: 0; }\n");
        h.append("body { font-family: 'Almarai', sans-serif; color: #0F172A; font-size: ")
                .append(a4 ? "14px" : "12.5px").append("; line-height: 1.6; }\n");
        h.append(".ltr { direction: ltr; unicode-bidi: isolate; }\n");
        h.append("header { text-align: center; border-bottom: 2px solid #1D4ED8; padding-bottom: 8px; margin-bottom: 10px; }\n");
        h.append(".rx-header-line { font-size: .92em; color: #334155; white-space: pre-wrap; }\n");
        h.append(".clinic-name { font-size: 1.55em; font-weight: 700; color: #1D4ED8; }\n");
        h.append(".doctor-name { font-size: 1.12em; font-weight: 700; }\n");
        h.append(".specialty { color: #B45309; font-weight: 700; font-size: .95em; }\n");
        h.append(".contact { color: #64748B; font-size: .9em; }\n");
        h.append("h1.title { text-align: center; font-size: 1.3em; font-weight: 700; margin: 8px 0 10px; }\n");
        h.append(".patient-box { border: 1px solid #E2E8F0; border-radius: 10px; padding: 8px 12px; margin-bottom: 12px; display: flex; flex-wrap: wrap; gap: 4px 22px; }\n");
        h.append(".patient-box .lbl { color: #64748B; font-size: .88em; }\n");
        h.append(".patient-box .val { font-weight: 700; }\n");
        h.append("ol.items { list-style: none; }\n");
        h.append("li.item { border-bottom: 1px dashed #E2E8F0; padding: 7px 2px; }\n");
        h.append("li.item:last-child { border-bottom: none; }\n");
        h.append(".drug-line { font-size: 1.08em; }\n");
        h.append(".drug-line .no { font-weight: 700; color: #1D4ED8; }\n");
        h.append(".drug-line .dci { font-weight: 700; }\n");
        h.append(".free-mark { color: #B45309; font-size: .8em; font-weight: 700; }\n");
        h.append(".poso { color: #334155; font-size: .95em; }\n");
        h.append(".poso .lbl { color: #64748B; }\n");
        h.append(".instr { color: #334155; font-size: .95em; }\n");
        h.append("footer { margin-top: 18px; }\n");
        h.append(".rx-footer-line { text-align: center; color: #64748B; font-size: .88em; white-space: pre-wrap; margin-bottom: 10px; }\n");
        h.append(".sign { text-align: left; margin-top: 26px; }\n");
        h.append(".sign .lbl { color: #334155; }\n");
        h.append(".sign .name { font-weight: 700; margin-top: 30px; }\n");
        h.append(".toolbar { text-align: center; margin-bottom: 14px; }\n");
        h.append(".toolbar button { font-family: inherit; font-size: 14px; font-weight: 700; background: #1D4ED8; color: #fff; border: none; border-radius: 10px; padding: 10px 22px; cursor: pointer; }\n");
        h.append("@media print { .toolbar { display: none; } }\n");
        h.append("</style>\n</head>\n<body>\n");

        h.append("<div class=\"toolbar\"><button type=\"button\" onclick=\"window.print()\">طباعة — Imprimer</button></div>\n");

        // Clinic header — only the lines that are actually filled in.
        h.append("<header>\n");
        if (!s.get("prescription_header").isEmpty()) {
            h.append("<div class=\"rx-header-line\">").append(esc(s.get("prescription_header"))).append("</div>\n");
        }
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

        h.append("<h1 class=\"title\">وصفة طبية — <span class=\"ltr\">Ordonnance</span></h1>\n");

        // Patient block (bilingual labels, Latin runs stay LTR).
        h.append("<div class=\"patient-box\">\n");
        patientField(h, "المريض", "Patient", patient.getLastName() + " " + patient.getFirstName());
        if (patient.getBirthDate() != null && visitDate != null) {
            int age = Period.between(patient.getBirthDate(), visitDate).getYears();
            patientField(h, "العمر", "Âge", age + " سنة / ans");
        }
        patientField(h, "رقم الملف", "N° dossier", String.valueOf(patient.getFileNo()));
        if (visitDate != null) {
            patientField(h, "التاريخ", "Date", visitDate.format(DATE_FMT));
        }
        h.append("</div>\n");

        // Items — drug identity in Latin script (LTR), posology bilingual-labelled.
        h.append("<ol class=\"items\">\n");
        int n = 0;
        for (PrescriptionItem item : items) {
            n++;
            h.append("<li class=\"item\">\n");
            h.append("<div class=\"drug-line ltr\"><span class=\"no\">").append(n).append(".</span> ");
            if (item.isFreeText()) {
                h.append("<span class=\"dci\">").append(esc(item.getDciSnapshot())).append("</span> ");
                h.append("<span class=\"free-mark\">(نص حر — texte libre)</span>");
            } else {
                h.append("<span class=\"dci\">").append(esc(upper(item.getDciSnapshot()))).append("</span>");
                if (notBlank(item.getBrandSnapshot())) {
                    h.append(" (<span>").append(esc(item.getBrandSnapshot())).append("</span>)");
                }
                List<String> formDosage = new ArrayList<>();
                if (notBlank(item.getFormSnapshot())) formDosage.add(item.getFormSnapshot());
                if (notBlank(item.getDosage())) formDosage.add(item.getDosage());
                if (!formDosage.isEmpty()) {
                    h.append(" — ").append(esc(String.join(" · ", formDosage)));
                }
            }
            h.append("</div>\n");
            List<String> poso = new ArrayList<>();
            if (notBlank(item.getFrequency())) poso.add(label("الجرعة", "Posologie") + esc(item.getFrequency()));
            if (notBlank(item.getDuration())) poso.add(label("المدة", "Durée") + esc(item.getDuration()));
            if (notBlank(item.getQuantity())) poso.add(label("الكمية", "Quantité") + esc(item.getQuantity()));
            if (!poso.isEmpty()) {
                h.append("<div class=\"poso\">").append(String.join(" · ", poso)).append("</div>\n");
            }
            if (notBlank(item.getInstructions())) {
                h.append("<div class=\"instr\">").append(label("تعليمات", "Instructions"))
                        .append(esc(item.getInstructions())).append("</div>\n");
            }
            h.append("</li>\n");
        }
        h.append("</ol>\n");

        h.append("<footer>\n");
        if (!s.get("prescription_footer").isEmpty()) {
            h.append("<div class=\"rx-footer-line\">").append(esc(s.get("prescription_footer"))).append("</div>\n");
        }
        h.append("<div class=\"sign\"><span class=\"lbl\">إمضاء الطبيب — <span class=\"ltr\">Signature du médecin</span></span>");
        if (!s.get("doctor_name").isEmpty()) {
            h.append("<div class=\"name\">").append(esc(s.get("doctor_name"))).append("</div>");
        }
        h.append("</div>\n</footer>\n");

        h.append("</body>\n</html>");
        return h.toString();
    }

    private void patientField(StringBuilder h, String arLabel, String frLabel, String value) {
        h.append("<span><span class=\"lbl\">").append(arLabel).append(" — ")
                .append(frLabel).append(" :</span> <span class=\"val\">")
                .append(esc(value)).append("</span></span>\n");
    }

    private String label(String ar, String fr) {
        return "<span class=\"lbl\">" + ar + " — " + fr + " :</span> ";
    }

    private Map<String, String> settings() {
        Map<String, String> map = new HashMap<>();
        for (ClinicSetting setting : settingRepository.findAll()) {
            map.put(setting.getKey(), setting.getValue() != null ? setting.getValue() : "");
        }
        for (String key : List.of("clinic_name", "doctor_name", "specialty", "phone", "address",
                "default_fee_dzd", "prescription_header", "prescription_footer",
                "clinic_hours", "prescription_template", "clinic_logo", "clinic_logo_type")) {
            map.putIfAbsent(key, "");
        }
        return map;
    }

    /* ---------- Luxury print template (Item 5b) ----------
       The owner-approved «قالب فاخر» (approved 2026-11-21 with his binding
       corrections): double bronze frame, republic header lines (the fixed
       country header — NOT clinic data), the clinic's UPLOADED logo image,
       gold gradient rule, bilingual title, patient card, numbered items,
       a seal space whose text is built from the clinic's own settings, and
       a gold-bordered footer. EVERY clinic datum comes from clinic_settings
       — nothing about a specific clinic is written into the template, and
       the label he removed never appears anywhere in it.

       The logo is embedded as a data URI: this page reaches the browser as
       an authenticated blob (the app fetches it with the JWT header), so an
       <img> pointing at /api/branding/logo could not carry the token and
       would 401. The endpoint still serves the same bytes to authenticated
       callers (settings preview). When no logo is uploaded there is NO
       logo block at all — never a built-in graphic. */

    private String logoDataUri(Map<String, String> s) {
        String stored = s.getOrDefault("clinic_logo", "");
        if (stored == null || stored.isBlank()) {
            return null;
        }
        Path file = dataDir.resolve(stored);
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try {
            String type = s.getOrDefault("clinic_logo_type", "");
            if (type == null || type.isBlank()) {
                type = stored.toLowerCase(java.util.Locale.ROOT).endsWith(".png")
                        ? "image/png" : "image/jpeg";
            }
            return "data:" + type + ";base64,"
                    + Base64.getEncoder().encodeToString(Files.readAllBytes(file));
        } catch (IOException e) {
            return null;
        }
    }

    private String renderLuxeHtml(Prescription prescription, List<PrescriptionItem> items,
                                  String size, HttpServletRequest request) {
        boolean a4 = "A4".equalsIgnoreCase(size != null ? size.trim() : "");
        Map<String, String> s = settings();
        Patient patient = prescription.getPatient();
        LocalDate visitDate = prescription.getConsultation().getVisit().getVisitDate();
        String base = request.getScheme() + "://" + request.getServerName() + ":" + request.getServerPort();
        String logoUri = logoDataUri(s);

        StringBuilder h = new StringBuilder();
        h.append("<!DOCTYPE html>\n<html lang=\"ar\" dir=\"rtl\">\n<head>\n<meta charset=\"UTF-8\">\n");
        h.append("<title>وصفة طبية — Ordonnance</title>\n<style>\n");
        h.append("@font-face { font-family: 'Almarai'; src: url('").append(base)
                .append("/fonts/Almarai-Regular.ttf') format('truetype'); font-weight: 400; }\n");
        h.append("@font-face { font-family: 'Almarai'; src: url('").append(base)
                .append("/fonts/Almarai-Bold.ttf') format('truetype'); font-weight: 700; }\n");
        h.append("@font-face { font-family: 'Almarai'; src: url('").append(base)
                .append("/fonts/Almarai-ExtraBold.ttf') format('truetype'); font-weight: 800; }\n");
        h.append("* { margin:0; padding:0; box-sizing:border-box; }\n");
        h.append("@page { size: ").append(a4 ? "A4" : "A5").append(" portrait; margin: 0; }\n");
        h.append("body { font-family:'Almarai', sans-serif; background:#E8EDF5; display:flex; justify-content:center; padding:24px 0; }\n");
        h.append(".sheet { width: ").append(a4 ? "210mm" : "148mm").append("; min-height: ")
                .append(a4 ? "297mm" : "210mm")
                .append("; background:#FFFFFF; position:relative; overflow:hidden; padding: 7mm 8mm 8mm; color:#0F172A; }\n");
        h.append(".frame { position:absolute; inset:3.2mm; border:1.6px solid #B45309; border-radius:4mm; pointer-events:none; }\n");
        h.append(".frame::after { content:''; position:absolute; inset:1.4mm; border:0.6px solid rgba(180,83,9,.55); border-radius:3.2mm; }\n");
        h.append(".watermark { position:absolute; top:58%; left:50%; transform:translate(-50%,-50%); opacity:.045; pointer-events:none; }\n");
        h.append("header { position:relative; text-align:center; padding-bottom:4mm; }\n");
        h.append(".topline { display:flex; align-items:flex-start; justify-content:space-between; }\n");
        h.append(".badge-side { font-size:7.5pt; color:#64748B; text-align:left; direction:ltr; line-height:1.5; }\n");
        h.append(".badge-side.ar { text-align:right; direction:rtl; }\n");
        h.append(".logo { margin:1mm auto 1.5mm; text-align:center; }\n");
        h.append(".logo img { max-width:22mm; max-height:16mm; object-fit:contain; }\n");
        h.append(".clinic-ar { font-size:17pt; font-weight:800; color:#1D4ED8; line-height:1.25; }\n");
        h.append(".clinic-fr { font-size:10.5pt; font-weight:700; color:#0F172A; letter-spacing:.4px; direction:ltr; }\n");
        h.append(".specialty { font-size:9pt; color:#B45309; font-weight:700; margin-top:.6mm; }\n");
        h.append(".gold-rule { height:2.2px; background:linear-gradient(90deg,transparent,#B45309 18%,#D97706 50%,#B45309 82%,transparent); margin-top:3.5mm; border-radius:2px; }\n");
        h.append(".title { margin-top:3.5mm; font-size:12.5pt; font-weight:800; color:#0F172A; }\n");
        h.append(".title small { color:#1D4ED8; font-weight:700; }\n");
        h.append(".patient { position:relative; margin-top:3.5mm; background:#F6F8FC; border:1px solid #E2E8F0; border-radius:3mm; padding:2.8mm 4mm; display:flex; justify-content:space-between; align-items:center; font-size:9pt; }\n");
        h.append(".patient b { color:#1D4ED8; }\n");
        h.append(".patient .lbl { color:#64748B; font-size:7.8pt; }\n");
        h.append(".patient .cell { line-height:1.55; }\n");
        h.append(".items { position:relative; margin-top:4mm; }\n");
        h.append(".item { padding:2.6mm 1mm; border-bottom:1px dashed #CBD5E1; }\n");
        h.append(".item:last-child { border-bottom:none; }\n");
        h.append(".item-head { display:flex; align-items:flex-start; gap:2.5mm; }\n");
        h.append(".num { flex:0 0 auto; width:6mm; height:6mm; border-radius:50%; background:#1D4ED8; color:#fff; font-size:8.5pt; font-weight:800; display:flex; align-items:center; justify-content:center; }\n");
        h.append(".dci { font-size:11pt; font-weight:800; direction:ltr; unicode-bidi:embed; }\n");
        h.append(".brand { font-size:9.5pt; font-weight:700; color:#334155; direction:ltr; unicode-bidi:embed; }\n");
        h.append(".form { font-size:8.5pt; color:#B45309; font-weight:700; }\n");
        h.append(".poso { margin-top:1mm; margin-right:8.5mm; font-size:8.8pt; color:#334155; line-height:1.7; }\n");
        h.append(".poso .k { color:#64748B; }\n");
        h.append(".poso .nw { white-space:nowrap; }\n");
        h.append(".free { font-size:7.5pt; color:#B45309; font-weight:700; border:1px solid rgba(180,83,9,.5); border-radius:999px; padding:.2mm 2mm; white-space:nowrap; }\n");
        h.append("footer { position:absolute; bottom:9mm; right:8mm; left:8mm; }\n");
        h.append(".sign-row { display:flex; justify-content:space-between; align-items:flex-end; }\n");
        h.append(".sign { text-align:center; font-size:9pt; }\n");
        h.append(".sign .line { width:42mm; border-bottom:1px solid #94A3B8; height:11mm; margin-bottom:1.5mm; }\n");
        h.append(".seal { width:19mm; height:19mm; border:1.4px solid rgba(180,83,9,.75); border-radius:50%; display:flex; flex-direction:column; align-items:center; justify-content:center; text-align:center; color:#B45309; font-size:6.4pt; font-weight:700; line-height:1.5; transform:rotate(-8deg); padding:1mm; overflow:hidden; }\n");
        h.append(".foot-contacts { margin-top:3.5mm; padding-top:2.2mm; border-top:2.2px solid transparent; border-image:linear-gradient(90deg,transparent,#B45309,#D97706,#B45309,transparent) 1; display:flex; justify-content:space-between; gap:4mm; font-size:7.8pt; color:#64748B; }\n");
        h.append(".toolbar { text-align:center; margin-bottom:14px; }\n");
        h.append(".toolbar button { font-family:inherit; font-size:14px; font-weight:700; background:#1D4ED8; color:#fff; border:none; border-radius:10px; padding:10px 22px; cursor:pointer; }\n");
        h.append("@media print { body { background:#fff; padding:0; } .toolbar { display:none; } }\n");
        h.append("</style>\n</head>\n<body>\n");

        h.append("<div class=\"toolbar\"><button type=\"button\" onclick=\"window.print()\">طباعة — Imprimer</button></div>\n");
        h.append("<div class=\"sheet\">\n");
        h.append("<div class=\"frame\"></div>\n");
        h.append("<svg class=\"watermark\" width=\"300\" height=\"300\" viewBox=\"0 0 24 24\" fill=\"#1D4ED8\"><path d=\"M10 3h4v7h7v4h-7v7h-4v-7H3v-4h7z\"/></svg>\n");

        // Header: fixed republic lines, then ONLY the clinic's own settings data.
        h.append("<header>\n<div class=\"topline\">\n");
        h.append("<div class=\"badge-side ar\">الجمهورية الجزائرية الديمقراطية الشعبية<br>عيادة طبية خاصة</div>\n");
        h.append("<div class=\"badge-side\">République Algérienne Démocratique et Populaire<br>Cabinet Médical Privé</div>\n");
        h.append("</div>\n");
        if (logoUri != null) {
            h.append("<div class=\"logo\"><img src=\"").append(logoUri).append("\" alt=\"\"></div>\n");
        }
        if (!s.get("clinic_name").isEmpty()) {
            h.append("<div class=\"clinic-ar\">").append(esc(s.get("clinic_name"))).append("</div>\n");
        }
        if (!s.get("doctor_name").isEmpty()) {
            h.append("<div class=\"clinic-fr\">").append(esc(s.get("doctor_name"))).append("</div>\n");
        }
        if (!s.get("specialty").isEmpty()) {
            h.append("<div class=\"specialty\">").append(esc(s.get("specialty"))).append("</div>\n");
        }
        h.append("<div class=\"gold-rule\"></div>\n");
        h.append("<div class=\"title\">وصفة طبية <small>— Ordonnance</small></div>\n</header>\n");

        // Patient card.
        h.append("<div class=\"patient\">\n");
        luxePatientCell(h, "المريض — Patient :", patient.getLastName() + " " + patient.getFirstName());
        if (patient.getBirthDate() != null && visitDate != null) {
            int age = Period.between(patient.getBirthDate(), visitDate).getYears();
            luxePatientCell(h, "العمر — Âge :", age + " سنة / ans");
        }
        luxePatientCell(h, "رقم الملف — N° dossier :", String.valueOf(patient.getFileNo()));
        if (visitDate != null) {
            luxePatientCell(h, "التاريخ — Date :", visitDate.format(DATE_FMT));
        }
        h.append("</div>\n");

        // Items: numbered circles; each posology datum stays on one nowrap group.
        h.append("<div class=\"items\">\n");
        int n = 0;
        for (PrescriptionItem item : items) {
            n++;
            h.append("<div class=\"item\">\n<div class=\"item-head\">\n");
            h.append("<div class=\"num\">").append(n).append("</div>\n<div>");
            if (item.isFreeText()) {
                h.append("<span class=\"dci\">").append(esc(item.getDciSnapshot())).append("</span> ");
                h.append("<span class=\"free\">نص حر — texte libre</span>");
            } else {
                h.append("<span class=\"dci\">").append(esc(upper(item.getDciSnapshot()))).append("</span>");
                if (notBlank(item.getBrandSnapshot())) {
                    h.append(" <span class=\"brand\">(").append(esc(item.getBrandSnapshot())).append(")</span>");
                }
                List<String> formDosage = new ArrayList<>();
                if (notBlank(item.getFormSnapshot())) formDosage.add(item.getFormSnapshot());
                if (notBlank(item.getDosage())) formDosage.add(item.getDosage());
                if (!formDosage.isEmpty()) {
                    h.append(" <span class=\"form\">— ").append(esc(String.join(" · ", formDosage))).append("</span>");
                }
            }
            h.append("</div>\n</div>\n");
            List<String> poso = new ArrayList<>();
            if (notBlank(item.getFrequency())) poso.add(luxePoso("الجرعة — Posologie :", item.getFrequency()));
            if (notBlank(item.getDuration())) poso.add(luxePoso("المدة — Durée :", item.getDuration()));
            if (notBlank(item.getQuantity())) poso.add(luxePoso("الكمية — Quantité :", item.getQuantity()));
            if (!poso.isEmpty()) {
                h.append("<div class=\"poso\">").append(String.join(" &nbsp;·&nbsp; ", poso)).append("</div>\n");
            }
            if (notBlank(item.getInstructions())) {
                h.append("<div class=\"poso\">").append(luxePoso("تعليمات — Instructions :", item.getInstructions())).append("</div>\n");
            }
            h.append("</div>\n");
        }
        h.append("</div>\n");

        // Footer: seal text is BUILT from settings; contacts from settings only.
        h.append("<footer>\n<div class=\"sign-row\">\n");
        List<String> sealLines = new ArrayList<>();
        String sealName = !s.get("clinic_name").isEmpty() ? s.get("clinic_name") : s.get("doctor_name");
        if (!sealName.isEmpty()) sealLines.add(sealName);
        if (!s.get("specialty").isEmpty()) sealLines.add(s.get("specialty"));
        sealLines.add("ختم العيادة — Cachet");
        h.append("<div class=\"seal\">");
        for (int i = 0; i < sealLines.size(); i++) {
            if (i > 0) h.append("<br>");
            h.append(esc(sealLines.get(i)));
        }
        h.append("</div>\n");
        h.append("<div class=\"sign\"><div class=\"line\"></div>إمضاء الطبيب — Signature du médecin");
        if (!s.get("doctor_name").isEmpty()) {
            h.append("<br><b>").append(esc(s.get("doctor_name"))).append("</b>");
        }
        h.append("</div>\n</div>\n");
        List<String> contacts = new ArrayList<>();
        if (!s.get("address").isEmpty()) contacts.add("العنوان — Adresse : " + s.get("address"));
        if (!s.get("phone").isEmpty()) contacts.add("الهاتف — Tél : " + s.get("phone"));
        if (!s.get("clinic_hours").isEmpty()) contacts.add(s.get("clinic_hours"));
        if (!contacts.isEmpty()) {
            h.append("<div class=\"foot-contacts\">");
            for (String c : contacts) {
                h.append("<span>").append(esc(c)).append("</span>");
            }
            h.append("</div>\n");
        }
        h.append("</footer>\n</div>\n</body>\n</html>");
        return h.toString();
    }

    private void luxePatientCell(StringBuilder h, String label, String value) {
        h.append("<div class=\"cell\"><span class=\"lbl\">").append(label)
                .append("</span><br><b>").append(esc(value)).append("</b></div>\n");
    }

    private String luxePoso(String label, String value) {
        return "<span class=\"nw\"><span class=\"k\">" + label + "</span> " + esc(value) + "</span>";
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private String upper(String value) {
        return value == null ? "" : value.toUpperCase(java.util.Locale.ROOT);
    }

    private String esc(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
