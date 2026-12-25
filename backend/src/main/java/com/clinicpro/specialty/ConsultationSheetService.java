package com.clinicpro.specialty;

import com.clinicpro.api.Dtos;
import com.clinicpro.domain.Consultation;
import com.clinicpro.domain.ConsultationSheet;
import com.clinicpro.domain.ConsultationSheetValue;
import com.clinicpro.domain.SheetField;
import com.clinicpro.domain.SpecialtySheet;
import com.clinicpro.repo.ConsultationRepository;
import com.clinicpro.repo.ConsultationSheetRepository;
import com.clinicpro.repo.SpecialtySheetRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Filling specialty sheets against consultations (Phase 4, Item S2,
 * spec §2 «وحدة التخصصات», §5 secrecy: the filled sheet is consultation
 * content — doctor-only, enforced in the controller).
 *
 * Settled design choices (declared):
 *  - SNAPSHOT EVERYTHING at fill time: the entry copies the sheet's code
 *    and names; each value row copies its field's key, labels, type, unit,
 *    required flag, sort and (SELECT) option list. A value row is stored
 *    for EVERY field of the sheet — blank fields get a null value — so
 *    rendering never reads the definition.
 *  - PUT edits validate against the entry's OWN SNAPSHOT field set, never
 *    the live definition: a field deleted from the definition since
 *    filling can still be edited or cleared here; a field added later
 *    does not exist for old entries (UNKNOWN_FIELD).
 *  - Filling is allowed whenever the consultation exists — no visit-state
 *    restriction (the doctor may complete the record after the visit).
 *  - Values arrive as raw JSON (string / number / boolean). They are
 *    normalised to text: NUMBER as typed, DATE as ISO yyyy-MM-dd,
 *    CHECKBOX as "true"/"false", SELECT as the option VALUE (with the
 *    option's bilingual labels snapshotted alongside).
 *
 * Transactions live HERE (service level) — never on the controller, whose
 * audit writes run REQUIRES_NEW (Items 1–3 SQLite lesson).
 */
@Service
public class ConsultationSheetService {

    private static final TypeReference<List<Dtos.SheetOption>> OPTIONS_TYPE = new TypeReference<>() {
    };

    private final ConsultationRepository consultationRepository;
    private final SpecialtySheetRepository sheetRepository;
    private final ConsultationSheetRepository entryRepository;
    private final SpecialtyService specialtyService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ConsultationSheetService(ConsultationRepository consultationRepository,
                                    SpecialtySheetRepository sheetRepository,
                                    ConsultationSheetRepository entryRepository,
                                    SpecialtyService specialtyService) {
        this.consultationRepository = consultationRepository;
        this.sheetRepository = sheetRepository;
        this.entryRepository = entryRepository;
        this.specialtyService = specialtyService;
    }

    /* ---------- lookups ---------- */

    public Consultation consultationOrThrow(Long consultationId) {
        return consultationRepository.findById(consultationId)
                .orElseThrow(() -> new SpecialtyException(404, "CONSULTATION_NOT_FOUND")
                        .with("consultationId", consultationId));
    }

    public List<ConsultationSheet> entriesFor(Long consultationId) {
        consultationOrThrow(consultationId);
        return entryRepository.findByConsultationIdWithValues(consultationId);
    }

    /** The entry must belong to the consultation in the path — anything else is a 404. */
    public ConsultationSheet entryOrThrow(Long consultationId, Long entryId) {
        ConsultationSheet entry = entryRepository.findByIdWithValues(entryId)
                .filter(e -> e.getConsultation().getId().equals(consultationId))
                .orElseThrow(() -> new SpecialtyException(404, "SHEET_ENTRY_NOT_FOUND")
                        .with("consultationId", consultationId).with("entryId", entryId));
        return entry;
    }

    /* ---------- fill ---------- */

    @Transactional
    public ConsultationSheet fill(Long consultationId, Long sheetId, Map<String, Object> values) {
        Consultation consultation = consultationOrThrow(consultationId);
        SpecialtySheet sheet = sheetRepository.findByIdWithFields(sheetId)
                .orElseThrow(() -> new SpecialtyException(404, "SHEET_NOT_FOUND")
                        .with("sheetId", sheetId));
        if (!sheet.isActive()) {
            throw new SpecialtyException(400, "SHEET_INACTIVE")
                    .with("sheetId", sheetId).with("code", sheet.getCode());
        }
        if (entryRepository.existsByConsultationIdAndSheetId(consultationId, sheetId)) {
            throw new SpecialtyException(400, "SHEET_ALREADY_ATTACHED")
                    .with("consultationId", consultationId).with("sheetId", sheetId);
        }
        Map<String, Object> submitted = values != null ? values : Map.of();
        List<SheetField> fields = new ArrayList<>(sheet.getFields());
        fields.sort((a, b) -> a.getSort() != b.getSort()
                ? Integer.compare(a.getSort(), b.getSort()) : Long.compare(a.getId(), b.getId()));
        Map<String, SheetField> byKey = new HashMap<>();
        fields.forEach(f -> byKey.put(f.getFieldKey(), f));
        for (String key : submitted.keySet()) {
            if (!byKey.containsKey(key)) {
                throw new SpecialtyException(400, "UNKNOWN_FIELD")
                        .with("sheetId", sheetId).with("key", key);
            }
        }

        ConsultationSheet entry = new ConsultationSheet();
        entry.setConsultation(consultation);
        entry.setSheet(sheet);
        entry.setSheetCode(sheet.getCode());
        entry.setSheetNameAr(sheet.getNameAr());
        entry.setSheetNameFr(sheet.getNameFr());
        // One value row per field of the sheet (blank = null value), each a
        // full snapshot of the field definition at this moment.
        for (SheetField field : fields) {
            List<Dtos.SheetOption> options = specialtyService.parseOptions(field);
            Validated value = validate(field.getFieldKey(), field.getFieldType(), options,
                    field.isRequired(), submitted.get(field.getFieldKey()));
            ConsultationSheetValue row = new ConsultationSheetValue();
            row.setEntry(entry);
            row.setFieldKey(field.getFieldKey());
            row.setLabelAr(field.getLabelAr());
            row.setLabelFr(field.getLabelFr());
            row.setFieldType(field.getFieldType());
            row.setUnit(field.getUnit());
            row.setRequired(field.isRequired());
            row.setSort(field.getSort());
            row.setOptions(field.getFieldType() == SheetField.FieldType.SELECT
                    ? field.getOptions() : null);
            row.setValueText(value.text());
            row.setValueLabelAr(value.labelAr());
            row.setValueLabelFr(value.labelFr());
            entry.getValues().add(row);
        }
        entryRepository.save(entry);
        return entryOrThrow(consultationId, entry.getId());
    }

    /* ---------- edit (against the snapshot) ---------- */

    @Transactional
    public ConsultationSheet updateValues(ConsultationSheet entry, Map<String, Object> values) {
        Map<String, Object> submitted = values != null ? values : Map.of();
        Map<String, ConsultationSheetValue> byKey = new HashMap<>();
        entry.getValues().forEach(v -> byKey.put(v.getFieldKey(), v));
        for (String key : submitted.keySet()) {
            if (!byKey.containsKey(key)) {
                throw new SpecialtyException(400, "UNKNOWN_FIELD")
                        .with("entryId", entry.getId()).with("key", key);
            }
        }
        // Full replace: keys absent from the payload are cleared (a required
        // snapshot field may not be cleared — validate() refuses it).
        for (ConsultationSheetValue row : entry.getValues()) {
            List<Dtos.SheetOption> options = parseOptionsJson(row.getOptions());
            Validated value = validate(row.getFieldKey(), row.getFieldType(), options,
                    row.isRequired(), submitted.get(row.getFieldKey()));
            row.setValueText(value.text());
            row.setValueLabelAr(value.labelAr());
            row.setValueLabelFr(value.labelFr());
        }
        entry.setUpdatedAt(LocalDateTime.now());
        entryRepository.save(entry);
        return entryOrThrow(entry.getConsultation().getId(), entry.getId());
    }

    @Transactional
    public void deleteEntry(ConsultationSheet entry) {
        entryRepository.delete(entry);
    }

    /* ---------- validation ---------- */

    private record Validated(String text, String labelAr, String labelFr) {
    }

    /**
     * Normalises one raw JSON value to its stored text form, enforcing the
     * field type and the required flag. Blank (null / absent / empty string)
     * is a null value — refused only when the field is required.
     */
    private Validated validate(String key, SheetField.FieldType type,
                                 List<Dtos.SheetOption> options, boolean required, Object raw) {
        if (type == SheetField.FieldType.CHECKBOX) {
            Boolean bool = null;
            if (raw instanceof Boolean b) {
                bool = b;
            } else if (raw instanceof String s && !s.isBlank()) {
                String clean = s.trim().toLowerCase();
                if (clean.equals("true")) {
                    bool = Boolean.TRUE;
                } else if (clean.equals("false")) {
                    bool = Boolean.FALSE;
                } else {
                    throw new SpecialtyException(400, "INVALID_CHECKBOX").with("key", key);
                }
            } else if (raw != null && !(raw instanceof String)) {
                throw new SpecialtyException(400, "INVALID_CHECKBOX").with("key", key);
            }
            if (bool == null) {
                if (required) {
                    throw new SpecialtyException(400, "REQUIRED_FIELD").with("key", key);
                }
                return new Validated(null, null, null);
            }
            return new Validated(bool.toString(), null, null);
        }

        String text = null;
        if (raw instanceof String s) {
            text = s.trim();
        } else if (raw instanceof Number n) {
            text = new BigDecimal(n.toString()).toPlainString();
        } else if (raw != null) {
            throw new SpecialtyException(400, "INVALID_VALUE").with("key", key);
        }
        if (text == null || text.isEmpty()) {
            if (required) {
                throw new SpecialtyException(400, "REQUIRED_FIELD").with("key", key);
            }
            return new Validated(null, null, null);
        }
        switch (type) {
            case NUMBER -> {
                try {
                    new BigDecimal(text);
                } catch (NumberFormatException e) {
                    throw new SpecialtyException(400, "INVALID_NUMBER").with("key", key);
                }
                return new Validated(text, null, null);
            }
            case DATE -> {
                try {
                    LocalDate.parse(text);
                } catch (DateTimeParseException e) {
                    throw new SpecialtyException(400, "INVALID_DATE").with("key", key);
                }
                return new Validated(text, null, null);
            }
            case SELECT -> {
                if (options != null) {
                    for (Dtos.SheetOption option : options) {
                        if (option.value().equals(text)) {
                            return new Validated(text, option.ar(), option.fr());
                        }
                    }
                }
                throw new SpecialtyException(400, "INVALID_OPTION").with("key", key);
            }
            default -> {
                return new Validated(text, null, null);
            }
        }
    }

    private List<Dtos.SheetOption> parseOptionsJson(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, OPTIONS_TYPE);
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }

    /* ---------- DTO assembly (snapshots only — the definition is never read) ---------- */

    public Dtos.ConsultationSheetDto entryDto(ConsultationSheet entry) {
        List<ConsultationSheetValue> rows = new ArrayList<>(entry.getValues());
        rows.sort((a, b) -> a.getSort() != b.getSort()
                ? Integer.compare(a.getSort(), b.getSort()) : Long.compare(a.getId(), b.getId()));
        List<Dtos.ConsultationSheetValueDto> values = rows.stream().map(row ->
                new Dtos.ConsultationSheetValueDto(row.getFieldKey(), row.getLabelAr(), row.getLabelFr(),
                        row.getFieldType().name(), row.getUnit(), row.isRequired(), row.getSort(),
                        row.getValueText(), row.getValueLabelAr(), row.getValueLabelFr(),
                        row.getFieldType() == SheetField.FieldType.SELECT
                                ? parseOptionsJson(row.getOptions()) : null)).toList();
        return new Dtos.ConsultationSheetDto(entry.getId(), entry.getConsultation().getId(),
                entry.getSheet().getId(), entry.getSheetCode(), entry.getSheetNameAr(),
                entry.getSheetNameFr(), values, entry.getCreatedAt(), entry.getUpdatedAt());
    }
}
