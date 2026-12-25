package com.clinicpro.seed;

import com.clinicpro.domain.SheetField;
import com.clinicpro.domain.SpecialtySheet;
import com.clinicpro.repo.SheetFieldRepository;
import com.clinicpro.repo.SpecialtySheetRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * The four shipped specialty-sheet templates (Phase 4, Item S1): small,
 * standard, generic starting points — the doctor edits them in the sheet
 * editor; they are NOT clinical doctrine.
 *
 * Seeding is ONE transaction for the whole starter set: if the process
 * dies mid-seed (power cut, killed first boot), the transaction rolls
 * back and the next boot seeds everything cleanly — a half-seeded sheet
 * can never persist. Sheets are seeded per code and never touched again
 * afterwards, so a doctor's edits / deactivations / field deletions are
 * never overwritten or resurrected on restart.
 */
@Component
public class StarterSheets {

    private final SpecialtySheetRepository sheetRepository;
    private final SheetFieldRepository sheetFieldRepository;

    public StarterSheets(SpecialtySheetRepository sheetRepository,
                         SheetFieldRepository sheetFieldRepository) {
        this.sheetRepository = sheetRepository;
        this.sheetFieldRepository = sheetFieldRepository;
    }

    @Transactional
    public void seedAll() {
        seedSheet("PAEDS", "أطفال", "Pédiatrie", 10,
                starterField("weight", "الوزن", "Poids", SheetField.FieldType.NUMBER, "kg", null),
                starterField("height", "الطول", "Taille", SheetField.FieldType.NUMBER, "cm", null),
                starterField("temperature", "الحرارة", "Température", SheetField.FieldType.NUMBER, "°C", null),
                starterField("head_circumference", "محيط الرأس", "Périmètre crânien", SheetField.FieldType.NUMBER, "cm", null),
                starterField("vaccination", "التطعيمات", "Vaccinations", SheetField.FieldType.TEXTAREA, null, null),
                starterField("development", "ملاحظات النمو والتطور", "Développement", SheetField.FieldType.TEXTAREA, null, null));

        seedSheet("GYN", "نساء وتوليد", "Gynécologie-obstétrique", 20,
                starterField("lmp", "تاريخ آخر دورة", "Date des dernières règles", SheetField.FieldType.DATE, null, null),
                starterField("gestational_age", "عمر الحمل", "Âge gestationnel", SheetField.FieldType.NUMBER, "sem", null),
                starterField("gravida", "عدد مرات الحمل", "Gestité", SheetField.FieldType.NUMBER, null, null),
                starterField("para", "عدد الولادات", "Parité", SheetField.FieldType.NUMBER, null, null),
                starterField("blood_pressure", "ضغط الدم", "Tension artérielle", SheetField.FieldType.TEXT, null, null),
                starterField("blood_group", "فصيلة الدم", "Groupe sanguin", SheetField.FieldType.SELECT, null,
                        "[{\"value\":\"A+\",\"ar\":\"A+\",\"fr\":\"A+\"},"
                        + "{\"value\":\"A-\",\"ar\":\"A-\",\"fr\":\"A-\"},"
                        + "{\"value\":\"B+\",\"ar\":\"B+\",\"fr\":\"B+\"},"
                        + "{\"value\":\"B-\",\"ar\":\"B-\",\"fr\":\"B-\"},"
                        + "{\"value\":\"AB+\",\"ar\":\"AB+\",\"fr\":\"AB+\"},"
                        + "{\"value\":\"AB-\",\"ar\":\"AB-\",\"fr\":\"AB-\"},"
                        + "{\"value\":\"O+\",\"ar\":\"O+\",\"fr\":\"O+\"},"
                        + "{\"value\":\"O-\",\"ar\":\"O-\",\"fr\":\"O-\"}]"));

        seedSheet("CARDIO", "قلب", "Cardiologie", 30,
                starterField("blood_pressure", "ضغط الدم", "Tension artérielle", SheetField.FieldType.TEXT, null, null),
                starterField("pulse", "النبض", "Pouls", SheetField.FieldType.NUMBER, "bpm", null),
                starterField("ecg", "تخطيط القلب ECG", "ECG", SheetField.FieldType.SELECT, null,
                        "[{\"value\":\"normal\",\"ar\":\"طبيعي\",\"fr\":\"Normal\"},"
                        + "{\"value\":\"abnormal\",\"ar\":\"غير طبيعي\",\"fr\":\"Anormal\"},"
                        + "{\"value\":\"not_done\",\"ar\":\"لم يُجرَ\",\"fr\":\"Non réalisé\"}]"),
                starterField("risk_factors", "عوامل الخطر", "Facteurs de risque", SheetField.FieldType.TEXTAREA, null, null),
                starterField("chest_pain", "ألم الصدر", "Douleur thoracique", SheetField.FieldType.SELECT, null,
                        "[{\"value\":\"none\",\"ar\":\"لا يوجد\",\"fr\":\"Aucune\"},"
                        + "{\"value\":\"atypical\",\"ar\":\"غير نموذجي\",\"fr\":\"Atypique\"},"
                        + "{\"value\":\"typical\",\"ar\":\"نموذجي\",\"fr\":\"Typique\"}]"));

        seedSheet("EYE", "عيون", "Ophtalmologie", 40,
                starterField("visual_acuity_r", "حدة البصر — العين اليمنى", "Acuité visuelle — œil droit", SheetField.FieldType.TEXT, null, null),
                starterField("visual_acuity_l", "حدة البصر — العين اليسرى", "Acuité visuelle — œil gauche", SheetField.FieldType.TEXT, null, null),
                starterField("iop", "ضغط العين", "Pression intraoculaire", SheetField.FieldType.NUMBER, "mmHg", null),
                starterField("glasses_rx", "وصفة النظارات", "Ordonnance de lunettes", SheetField.FieldType.TEXTAREA, null, null),
                starterField("fundus", "قاع العين", "Fond d'œil", SheetField.FieldType.TEXTAREA, null, null));
    }

    private SheetField starterField(String key, String labelAr, String labelFr,
                                    SheetField.FieldType type, String unit, String optionsJson) {
        SheetField field = new SheetField();
        field.setFieldKey(key);
        field.setLabelAr(labelAr);
        field.setLabelFr(labelFr);
        field.setFieldType(type);
        field.setUnit(unit);
        field.setOptions(optionsJson);
        field.setRequired(false);
        return field;
    }

    private void seedSheet(String code, String nameAr, String nameFr, int sort, SheetField... fields) {
        if (sheetRepository.existsByCode(code)) {
            return;
        }
        SpecialtySheet sheet = new SpecialtySheet();
        sheet.setCode(code);
        sheet.setNameAr(nameAr);
        sheet.setNameFr(nameFr);
        sheet.setActive(true);
        sheet.setBuiltin(true);
        sheet.setSort(sort);
        sheet = sheetRepository.save(sheet);
        int fieldSort = 10;
        for (SheetField field : fields) {
            field.setSheet(sheet);
            field.setSort(fieldSort);
            fieldSort += 10;
            sheetFieldRepository.save(field);
        }
    }
}
