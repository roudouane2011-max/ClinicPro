package com.clinicpro.specialty;

import com.clinicpro.api.Dtos;
import com.clinicpro.domain.SheetField;
import com.clinicpro.domain.SpecialtySheet;
import com.clinicpro.repo.SheetFieldRepository;
import com.clinicpro.repo.SpecialtySheetRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Specialty sheet DEFINITION rules (Phase 4, Item S1, spec §2
 * «وحدة التخصصات»). Definitions only — no patient data lives here.
 *
 * Settled design choices (declared):
 *  - SELECT options are stored as a JSON array of {"value","ar","fr"}
 *    objects in the field's options column; requests and responses carry
 *    them as typed SheetOption records. Options exist only on SELECT
 *    fields (any other type stores null).
 *  - A custom sheet's code is CUSTOM-<id>: the row is inserted under a
 *    throwaway unique code, then renamed once its id exists.
 *  - A field's key is IMMUTABLE: an update carrying a different key is
 *    refused (400 FIELD_KEY_IMMUTABLE) rather than silently ignored.
 *  - Reordering is a dedicated endpoint taking the sheet's COMPLETE
 *    field-id list in the new order (anything else → 400 INVALID_REORDER);
 *    sorts are rewritten as 10, 20, 30…
 *  - Deleting a field or a custom sheet deletes the DEFINITION only.
 *    Item S2 snapshots labels into filled values, so history cannot break.
 */
@Service
public class SpecialtyService {

    private static final Pattern KEY_FORMAT = Pattern.compile("^[a-z][a-z0-9_]{0,63}$");
    private static final TypeReference<List<Dtos.SheetOption>> OPTIONS_TYPE = new TypeReference<>() {
    };

    private final SpecialtySheetRepository sheetRepository;
    private final SheetFieldRepository fieldRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public SpecialtyService(SpecialtySheetRepository sheetRepository,
                            SheetFieldRepository fieldRepository) {
        this.sheetRepository = sheetRepository;
        this.fieldRepository = fieldRepository;
    }

    /* ---------- lookups ---------- */

    public List<SpecialtySheet> allSheets() {
        return sheetRepository.findAllWithFields();
    }

    public SpecialtySheet sheetOrThrow(Long sheetId) {
        return sheetRepository.findByIdWithFields(sheetId)
                .orElseThrow(() -> new SpecialtyException(404, "SHEET_NOT_FOUND"));
    }

    public SheetField fieldOrThrow(Long fieldId) {
        return fieldRepository.findByIdFull(fieldId)
                .orElseThrow(() -> new SpecialtyException(404, "FIELD_NOT_FOUND"));
    }

    /* ---------- sheets ---------- */

    public SpecialtySheet createSheet(String nameAr, String nameFr) {
        SpecialtySheet sheet = new SpecialtySheet();
        // Two-step code assignment: insert under a throwaway unique code,
        // then rename to CUSTOM-<id> once the id exists.
        sheet.setCode("CUSTOM-NEW-" + UUID.randomUUID());
        sheet.setNameAr(nameAr.trim());
        sheet.setNameFr(nameFr.trim());
        sheet.setActive(true);
        sheet.setBuiltin(false);
        sheet.setSort(nextSheetSort());
        sheet = sheetRepository.save(sheet);
        sheet.setCode("CUSTOM-" + sheet.getId());
        sheetRepository.save(sheet);
        return sheetOrThrow(sheet.getId());
    }

    public SpecialtySheet updateSheet(SpecialtySheet sheet, String nameAr, String nameFr, Boolean active) {
        sheet.setNameAr(nameAr.trim());
        sheet.setNameFr(nameFr.trim());
        if (active != null) {
            sheet.setActive(active);
        }
        sheetRepository.save(sheet);
        return sheetOrThrow(sheet.getId());
    }

    public void deleteSheet(SpecialtySheet sheet) {
        if (sheet.isBuiltin()) {
            throw new SpecialtyException(400, "BUILTIN_SHEET")
                    .with("sheetId", sheet.getId()).with("code", sheet.getCode());
        }
        // Definition-only delete: the sheet's fields go with it (filled
        // values, when S2 lands, snapshot labels and never point back here).
        // The sheet row itself is re-loaded plainly so the delete never
        // merges the stale, just-emptied fields collection.
        for (SheetField field : fieldRepository.findBySheetIdOrderBySortAscIdAsc(sheet.getId())) {
            fieldRepository.delete(field);
        }
        sheetRepository.findById(sheet.getId()).ifPresent(sheetRepository::delete);
    }

    private int nextSheetSort() {
        return sheetRepository.findAll().stream().mapToInt(SpecialtySheet::getSort).max().orElse(0) + 10;
    }

    /* ---------- fields ---------- */

    public SheetField createField(SpecialtySheet sheet, String key, String labelAr, String labelFr,
                                  String type, List<Dtos.SheetOption> options, String unit,
                                  Boolean required) {
        String cleanKey = key != null ? key.trim() : null;
        if (cleanKey == null || !KEY_FORMAT.matcher(cleanKey).matches()) {
            throw new SpecialtyException(400, "INVALID_FIELD_KEY").with("key", key);
        }
        if (fieldRepository.existsBySheetIdAndFieldKey(sheet.getId(), cleanKey)) {
            throw new SpecialtyException(400, "DUPLICATE_FIELD_KEY")
                    .with("sheetId", sheet.getId()).with("key", cleanKey);
        }
        SheetField.FieldType fieldType = parseType(type);
        SheetField field = new SheetField();
        field.setSheet(sheet);
        field.setFieldKey(cleanKey);
        field.setLabelAr(labelAr.trim());
        field.setLabelFr(labelFr.trim());
        field.setFieldType(fieldType);
        field.setOptions(encodeOptions(fieldType, options, null));
        field.setUnit(cleanUnit(unit));
        field.setRequired(required != null && required);
        field.setSort(nextFieldSort(sheet.getId()));
        fieldRepository.save(field);
        return fieldOrThrow(field.getId());
    }

    public SheetField updateField(SheetField field, String key, String labelAr, String labelFr,
                                  String type, List<Dtos.SheetOption> options, String unit,
                                  Boolean required, Integer sort) {
        if (key != null && !key.trim().equals(field.getFieldKey())) {
            // The key is the stable identifier S2 stores values under.
            throw new SpecialtyException(400, "FIELD_KEY_IMMUTABLE")
                    .with("fieldId", field.getId()).with("key", field.getFieldKey());
        }
        SheetField.FieldType fieldType = parseType(type);
        field.setLabelAr(labelAr.trim());
        field.setLabelFr(labelFr.trim());
        field.setFieldType(fieldType);
        field.setOptions(encodeOptions(fieldType, options, field.getOptions()));
        field.setUnit(cleanUnit(unit));
        if (required != null) {
            field.setRequired(required);
        }
        if (sort != null) {
            field.setSort(sort);
        }
        fieldRepository.save(field);
        return fieldOrThrow(field.getId());
    }

    public void deleteField(SheetField field) {
        fieldRepository.delete(field);
    }

    public SpecialtySheet reorderFields(SpecialtySheet sheet, List<Long> fieldIds) {
        List<SheetField> current = fieldRepository.findBySheetIdOrderBySortAscIdAsc(sheet.getId());
        Set<Long> currentIds = new HashSet<>();
        current.forEach(f -> currentIds.add(f.getId()));
        if (fieldIds == null || fieldIds.size() != current.size()
                || !currentIds.equals(new HashSet<>(fieldIds))) {
            throw new SpecialtyException(400, "INVALID_REORDER").with("sheetId", sheet.getId());
        }
        for (int i = 0; i < fieldIds.size(); i++) {
            SheetField field = fieldOrThrow(fieldIds.get(i));
            field.setSort((i + 1) * 10);
            fieldRepository.save(field);
        }
        return sheetOrThrow(sheet.getId());
    }

    private int nextFieldSort(Long sheetId) {
        return fieldRepository.findBySheetIdOrderBySortAscIdAsc(sheetId).stream()
                .mapToInt(SheetField::getSort).max().orElse(0) + 10;
    }

    private SheetField.FieldType parseType(String type) {
        if (type != null) {
            try {
                return SheetField.FieldType.valueOf(type.trim().toUpperCase());
            } catch (IllegalArgumentException ignored) {
                // fall through to the uniform error below
            }
        }
        throw new SpecialtyException(400, "INVALID_FIELD_TYPE").with("type", type);
    }

    private String cleanUnit(String unit) {
        return unit == null || unit.isBlank() ? null : unit.trim();
    }

    /**
     * Options live only on SELECT fields. A SELECT create/update must carry
     * at least one option with a non-blank, unique value — except that an
     * update which omits options keeps the ones already stored.
     */
    private String encodeOptions(SheetField.FieldType type, List<Dtos.SheetOption> options,
                                 String storedJson) {
        if (type != SheetField.FieldType.SELECT) {
            return null;
        }
        List<Dtos.SheetOption> effective = options;
        if (effective == null && storedJson != null) {
            return storedJson;
        }
        if (effective == null || effective.isEmpty()) {
            throw new SpecialtyException(400, "OPTIONS_REQUIRED");
        }
        Set<String> values = new HashSet<>();
        List<Dtos.SheetOption> clean = new ArrayList<>();
        for (Dtos.SheetOption option : effective) {
            if (option == null || option.value() == null || option.value().isBlank()) {
                throw new SpecialtyException(400, "INVALID_OPTION");
            }
            String value = option.value().trim();
            if (!values.add(value)) {
                throw new SpecialtyException(400, "INVALID_OPTION").with("value", value);
            }
            clean.add(new Dtos.SheetOption(value,
                    option.ar() != null ? option.ar().trim() : value,
                    option.fr() != null ? option.fr().trim() : value));
        }
        try {
            return objectMapper.writeValueAsString(clean);
        } catch (JsonProcessingException e) {
            throw new SpecialtyException(400, "INVALID_OPTION");
        }
    }

    /* ---------- DTO assembly ---------- */

    public List<Dtos.SheetOption> parseOptions(SheetField field) {
        if (field.getOptions() == null || field.getOptions().isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(field.getOptions(), OPTIONS_TYPE);
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }

    public Dtos.SheetFieldDto fieldDto(SheetField field) {
        return new Dtos.SheetFieldDto(field.getId(), field.getSheet().getId(), field.getFieldKey(),
                field.getLabelAr(), field.getLabelFr(), field.getFieldType().name(),
                parseOptions(field), field.getUnit(), field.isRequired(), field.getSort());
    }

    public Dtos.SpecialtySheetDto sheetDto(SpecialtySheet sheet) {
        List<SheetField> fields = new ArrayList<>(sheet.getFields());
        fields.sort((a, b) -> a.getSort() != b.getSort()
                ? Integer.compare(a.getSort(), b.getSort()) : Long.compare(a.getId(), b.getId()));
        List<Dtos.SheetFieldDto> fieldDtos = fields.stream().map(this::fieldDto).toList();
        return new Dtos.SpecialtySheetDto(sheet.getId(), sheet.getCode(), sheet.getNameAr(),
                sheet.getNameFr(), sheet.isActive(), sheet.isBuiltin(), sheet.getSort(),
                fieldDtos.size(), fieldDtos);
    }
}
