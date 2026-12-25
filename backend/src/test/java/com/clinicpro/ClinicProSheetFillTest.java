package com.clinicpro;

import com.clinicpro.domain.ModuleLicence;
import com.clinicpro.repo.AccessLogRepository;
import com.clinicpro.repo.ConsultationSheetRepository;
import com.clinicpro.repo.ConsultationSheetValueRepository;
import com.clinicpro.repo.ModuleLicenceRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 4, Item S2 — filling specialty sheets against a consultation and
 * reading them back (the patient-history data path). A filled sheet is
 * consultation content: DOCTOR-only behind the SPECIALTIES licence gate.
 *
 * The centrepiece is SNAPSHOT IMMUNITY: a fill copies the sheet's names
 * and every field's key/labels/type/unit/required/sort/options into the
 * entry, so renaming a label, relabelling an option, deleting a field or
 * adding a field in the S1 editor afterwards changes NOTHING in the
 * filled history — and edits of the entry validate against the snapshot,
 * never against the live definition. Isolated test DB.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:sqlite:${java.io.tmpdir}/clinicpro-sheetfill-test.db",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "clinicpro.data-dir=${java.io.tmpdir}/clinicpro-sheetfill-test-data"
})
class ClinicProSheetFillTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ModuleLicenceRepository licenceRepository;

    @Autowired
    ConsultationSheetRepository entryRepository;

    @Autowired
    ConsultationSheetValueRepository valueRepository;

    @Autowired
    AccessLogRepository accessLogRepository;

    private final ObjectMapper mapper = new ObjectMapper();

    private static String doctorToken;
    private static String receptionToken;
    private static String assistantToken;
    private static long consultationA;
    private static long consultationB;
    private static long gynEntryId;
    private static long paedsEntryId;
    private static long cardioEntryId;

    /* ---------- helpers ---------- */

    private void setSpecialtiesEnabled(boolean enabled) {
        ModuleLicence licence = licenceRepository
                .findByModuleCode(ModuleLicence.ModuleCode.SPECIALTIES).orElseThrow();
        licence.setEnabled(enabled);
        licenceRepository.save(licence);
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private void createUser(String username, String password, String role) throws Exception {
        mockMvc.perform(post("/api/admin/users")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password
                                + "\",\"fullName\":\"" + username + "\",\"role\":\"" + role
                                + "\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
    }

    private JsonNode json(MvcResult result) throws Exception {
        return mapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private long createPatient(String lastName, String phone) throws Exception {
        String body = "{\"lastName\":\"" + lastName + "\",\"firstName\":\"Test\",\"sex\":\"F\","
                + "\"phone\":\"" + phone + "\",\"coverage\":\"CNAS\"}";
        MvcResult result = mockMvc.perform(post("/api/patients")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return json(result).get("id").asLong();
    }

    private long createConsultation(long patientId) throws Exception {
        MvcResult walkIn = mockMvc.perform(post("/api/visits/walk-in")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":" + patientId + ",\"reason\":\"Suivi\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long visitId = json(walkIn).get("id").asLong();
        mockMvc.perform(post("/api/visits/" + visitId + "/status")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_CONSULT\"}"))
                .andExpect(status().isOk());
        MvcResult created = mockMvc.perform(post("/api/visits/" + visitId + "/consultation")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"complaint\":\"Suivi de grossesse\",\"diagnosis\":\"Grossesse normale\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return json(created).get("id").asLong();
    }

    private JsonNode sheetByCode(String code) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/specialties/sheets")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        for (JsonNode sheet : json(result)) {
            if (code.equals(sheet.get("code").asText())) {
                return sheet;
            }
        }
        return null;
    }

    private long sheetId(String code) throws Exception {
        JsonNode sheet = sheetByCode(code);
        assertNotNull(sheet, "sheet not found: " + code);
        return sheet.get("id").asLong();
    }

    private JsonNode fieldByKey(JsonNode sheet, String key) {
        for (JsonNode field : sheet.get("fields")) {
            if (key.equals(field.get("key").asText())) {
                return field;
            }
        }
        return null;
    }

    private MvcResult fill(long consultationId, long sheetId, String valuesJson, int expected) throws Exception {
        return mockMvc.perform(post("/api/consultations/" + consultationId + "/sheets")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sheetId\":" + sheetId + ",\"values\":" + valuesJson + "}"))
                .andExpect(status().is(expected))
                .andReturn();
    }

    private JsonNode entries(long consultationId) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/consultations/" + consultationId + "/sheets")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        return json(result);
    }

    private JsonNode entryByCode(JsonNode entries, String code) {
        for (JsonNode entry : entries) {
            if (code.equals(entry.get("sheetCode").asText())) {
                return entry;
            }
        }
        return null;
    }

    private JsonNode entryById(JsonNode entries, long id) {
        for (JsonNode entry : entries) {
            if (entry.get("id").asLong() == id) {
                return entry;
            }
        }
        return null;
    }

    private JsonNode valueByKey(JsonNode entry, String key) {
        for (JsonNode value : entry.get("values")) {
            if (key.equals(value.get("key").asText())) {
                return value;
            }
        }
        return null;
    }

    /* ---------- tests ---------- */

    @Test
    @Order(1)
    void setupUsersPatientsAndConsultations() throws Exception {
        mockMvc.perform(post("/api/setup/first-doctor")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dr.fill\",\"password\":\"DoctorPass1\",\"fullName\":\"Dr Fill\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
        doctorToken = login("dr.fill", "DoctorPass1");
        createUser("rec.fill", "ReceptionPass1", "RECEPTION");
        createUser("ast.fill", "AssistantPass1", "ASSISTANT");
        receptionToken = login("rec.fill", "ReceptionPass1");
        assistantToken = login("ast.fill", "AssistantPass1");
        assertFalse(licenceRepository.findByModuleCode(ModuleLicence.ModuleCode.SPECIALTIES)
                .orElseThrow().isEnabled(), "SPECIALTIES must ship disabled");

        long patientA = createPatient("FillPatientA", "0600000011");
        long patientB = createPatient("FillPatientB", "0600000012");
        consultationA = createConsultation(patientA);
        consultationB = createConsultation(patientB);
        assertTrue(consultationA > 0 && consultationB > 0 && consultationA != consultationB);
    }

    @Test
    @Order(2)
    void moduleOffBlocksAllVerbs() throws Exception {
        String base = "/api/consultations/" + consultationA + "/sheets";
        mockMvc.perform(get(base).header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
        mockMvc.perform(post(base)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sheetId\":1,\"values\":{}}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
        mockMvc.perform(put(base + "/1")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"values\":{}}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
        mockMvc.perform(delete(base + "/1").header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
    }

    @Test
    @Order(3)
    void filledSheetsAreDoctorOnly() throws Exception {
        setSpecialtiesEnabled(true);
        String base = "/api/consultations/" + consultationA + "/sheets";
        mockMvc.perform(get(base).header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("DOCTOR_ONLY"));
        mockMvc.perform(get(base).header("Authorization", "Bearer " + assistantToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("DOCTOR_ONLY"));
        mockMvc.perform(post(base)
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sheetId\":1,\"values\":{}}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("DOCTOR_ONLY"));
        mockMvc.perform(get(base)).andExpect(status().isUnauthorized());
        // The doctor reads an empty list before any fill.
        assertEquals(0, entries(consultationA).size());
    }

    @Test
    @Order(4)
    void fillGynHappyPath() throws Exception {
        long gynId = sheetId("GYN");
        MvcResult created = fill(consultationA, gynId,
                "{\"lmp\":\"2026-09-01\",\"gestational_age\":24,\"gravida\":2,\"para\":\"1\","
                        + "\"blood_pressure\":\"12/8\",\"blood_group\":\"O+\"}", 201);
        JsonNode entry = json(created);
        gynEntryId = entry.get("id").asLong();
        assertEquals(consultationA, entry.get("consultationId").asLong());
        assertEquals(gynId, entry.get("sheetId").asLong());
        assertEquals("GYN", entry.get("sheetCode").asText());
        assertEquals("نساء وتوليد", entry.get("sheetNameAr").asText());
        assertEquals("Gynécologie-obstétrique", entry.get("sheetNameFr").asText());
        assertEquals(6, entry.get("values").size());
        // Numbers sent as JSON numbers are stored as their plain text form.
        assertEquals("24", valueByKey(entry, "gestational_age").get("value").asText());
        assertEquals("sem", valueByKey(entry, "gestational_age").get("unit").asText());
        assertEquals("2", valueByKey(entry, "gravida").get("value").asText());
        assertEquals("2026-09-01", valueByKey(entry, "lmp").get("value").asText());
        assertEquals("DATE", valueByKey(entry, "lmp").get("type").asText());
        // SELECT: the raw value AND the option-label snapshots are stored.
        JsonNode bloodGroup = valueByKey(entry, "blood_group");
        assertEquals("O+", bloodGroup.get("value").asText());
        assertEquals("O+", bloodGroup.get("valueLabelAr").asText());
        assertEquals("O+", bloodGroup.get("valueLabelFr").asText());
        assertEquals(8, bloodGroup.get("options").size());
        // GET returns the same entry.
        JsonNode list = entries(consultationA);
        assertEquals(1, list.size());
        assertEquals(gynEntryId, list.get(0).get("id").asLong());
        // Rows really landed in the snapshot tables.
        assertEquals(1, entryRepository.countByConsultationId(consultationA));
        assertEquals(6, valueRepository.countByEntryId(gynEntryId));
    }

    @Test
    @Order(5)
    void fillPaedsPartialStoresAllFields() throws Exception {
        long paedsId = sheetId("PAEDS");
        MvcResult created = fill(consultationA, paedsId, "{\"weight\":12.5}", 201);
        JsonNode entry = json(created);
        paedsEntryId = entry.get("id").asLong();
        // Store-all-fields: a row exists for EVERY field; blanks are null.
        assertEquals(6, entry.get("values").size());
        assertEquals("12.5", valueByKey(entry, "weight").get("value").asText());
        assertTrue(valueByKey(entry, "height").get("value").isNull());
        assertTrue(valueByKey(entry, "vaccination").get("value").isNull());
        assertEquals(6, valueRepository.countByEntryId(paedsEntryId));
        // Two different sheets coexist on the same consultation.
        JsonNode list = entries(consultationA);
        assertEquals(2, list.size());
        assertNotNull(entryByCode(list, "GYN"));
        assertNotNull(entryByCode(list, "PAEDS"));
    }

    @Test
    @Order(6)
    void fillValidationErrors() throws Exception {
        long gynId = sheetId("GYN");
        // Unknown consultation (fill + read).
        fill(999999L, gynId, "{}", 404);
        mockMvc.perform(get("/api/consultations/999999/sheets")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("CONSULTATION_NOT_FOUND"));
        // Unknown sheet.
        mockMvc.perform(post("/api/consultations/" + consultationB + "/sheets")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sheetId\":999999,\"values\":{}}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("SHEET_NOT_FOUND"));
        // Unknown field key.
        MvcResult unknown = fill(consultationB, gynId, "{\"nope\":\"x\"}", 400);
        assertEquals("UNKNOWN_FIELD", json(unknown).get("error").asText());
        assertEquals("nope", json(unknown).get("key").asText());
        // Invalid number.
        MvcResult badNumber = fill(consultationB, gynId, "{\"gestational_age\":\"abc\"}", 400);
        assertEquals("INVALID_NUMBER", json(badNumber).get("error").asText());
        assertEquals("gestational_age", json(badNumber).get("key").asText());
        // Invalid dates: impossible day + non-ISO format.
        MvcResult badDate = fill(consultationB, gynId, "{\"lmp\":\"2026-02-30\"}", 400);
        assertEquals("INVALID_DATE", json(badDate).get("error").asText());
        MvcResult badDate2 = fill(consultationB, gynId, "{\"lmp\":\"01/09/2026\"}", 400);
        assertEquals("INVALID_DATE", json(badDate2).get("error").asText());
        // Invalid SELECT option.
        MvcResult badOption = fill(consultationB, gynId, "{\"blood_group\":\"X+\"}", 400);
        assertEquals("INVALID_OPTION", json(badOption).get("error").asText());
        assertEquals("blood_group", json(badOption).get("key").asText());
        // Same sheet twice on one consultation.
        MvcResult duplicate = fill(consultationA, gynId, "{}", 400);
        assertEquals("SHEET_ALREADY_ATTACHED", json(duplicate).get("error").asText());
        // Inactive sheet cannot be filled.
        JsonNode eye = sheetByCode("EYE");
        long eyeId = eye.get("id").asLong();
        mockMvc.perform(put("/api/specialties/sheets/" + eyeId)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nameAr\":\"" + eye.get("nameAr").asText() + "\",\"nameFr\":\""
                                + eye.get("nameFr").asText() + "\",\"active\":false}"))
                .andExpect(status().isOk());
        MvcResult inactive = fill(consultationB, eyeId, "{}", 400);
        assertEquals("SHEET_INACTIVE", json(inactive).get("error").asText());
        mockMvc.perform(put("/api/specialties/sheets/" + eyeId)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nameAr\":\"" + eye.get("nameAr").asText() + "\",\"nameFr\":\""
                                + eye.get("nameFr").asText() + "\",\"active\":true}"))
                .andExpect(status().isOk());
        // None of the refused fills wrote anything on consultation B.
        assertEquals(0, entries(consultationB).size());
        assertEquals(0, entryRepository.countByConsultationId(consultationB));
    }

    @Test
    @Order(7)
    void requiredAndCheckboxOnCustomSheet() throws Exception {
        MvcResult sheetCreated = mockMvc.perform(post("/api/specialties/sheets")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nameAr\":\"متابعة السكري\",\"nameFr\":\"Suivi du diabète\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long customId = json(sheetCreated).get("id").asLong();
        mockMvc.perform(post("/api/specialties/sheets/" + customId + "/fields")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"key\":\"hba1c\",\"labelAr\":\"الهيموغلوبين السكري\",\"labelFr\":\"HbA1c\","
                                + "\"type\":\"NUMBER\",\"unit\":\"%\",\"required\":true}"))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/specialties/sheets/" + customId + "/fields")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"key\":\"diet_followed\",\"labelAr\":\"يلتزم بالحمية\",\"labelFr\":\"Régime suivi\","
                                + "\"type\":\"CHECKBOX\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/specialties/sheets/" + customId + "/fields")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"key\":\"notes\",\"labelAr\":\"ملاحظات\",\"labelFr\":\"Notes\",\"type\":\"TEXT\"}"))
                .andExpect(status().isCreated());

        // Missing required → 400; blank required → 400.
        MvcResult missing = fill(consultationB, customId, "{\"diet_followed\":true}", 400);
        assertEquals("REQUIRED_FIELD", json(missing).get("error").asText());
        assertEquals("hba1c", json(missing).get("key").asText());
        MvcResult blank = fill(consultationB, customId, "{\"hba1c\":\"  \"}", 400);
        assertEquals("REQUIRED_FIELD", json(blank).get("error").asText());

        // Happy path: boolean checkbox stored as "true".
        MvcResult created = fill(consultationB, customId,
                "{\"hba1c\":7.2,\"diet_followed\":true}", 201);
        JsonNode entry = json(created);
        long entryId = entry.get("id").asLong();
        assertEquals("7.2", valueByKey(entry, "hba1c").get("value").asText());
        assertEquals("true", valueByKey(entry, "diet_followed").get("value").asText());
        assertTrue(valueByKey(entry, "notes").get("value").isNull());
        assertTrue(valueByKey(entry, "hba1c").get("required").asBoolean());

        String base = "/api/consultations/" + consultationB + "/sheets/" + entryId;
        // PUT: the string form "false" is accepted for a checkbox.
        MvcResult updated = mockMvc.perform(put(base)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"values\":{\"hba1c\":6.9,\"diet_followed\":\"false\",\"notes\":\"RAS\"}}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode updatedEntry = json(updated);
        assertEquals("6.9", valueByKey(updatedEntry, "hba1c").get("value").asText());
        assertEquals("false", valueByKey(updatedEntry, "diet_followed").get("value").asText());
        assertEquals("RAS", valueByKey(updatedEntry, "notes").get("value").asText());
        // PUT: a non-boolean checkbox word is refused.
        MvcResult badCheck = mockMvc.perform(put(base)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"values\":{\"hba1c\":6.9,\"diet_followed\":\"yes\"}}"))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertEquals("INVALID_CHECKBOX", json(badCheck).get("error").asText());
        // PUT full replace: omitting the required field clears it → refused.
        MvcResult cleared = mockMvc.perform(put(base)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"values\":{\"diet_followed\":true}}"))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertEquals("REQUIRED_FIELD", json(cleared).get("error").asText());
        // The refused PUTs changed nothing.
        JsonNode after = entryById(entries(consultationB), entryId);
        assertEquals("6.9", valueByKey(after, "hba1c").get("value").asText());
        assertEquals("false", valueByKey(after, "diet_followed").get("value").asText());
    }

    @Test
    @Order(8)
    void snapshotImmunity() throws Exception {
        long cardioId = sheetId("CARDIO");
        MvcResult created = fill(consultationB, cardioId,
                "{\"blood_pressure\":\"13/9\",\"pulse\":72,\"ecg\":\"normal\","
                        + "\"risk_factors\":\"Tabac\",\"chest_pain\":\"none\"}", 201);
        cardioEntryId = json(created).get("id").asLong();

        // Mutate the DEFINITION every way the S1 editor allows:
        JsonNode cardio = sheetByCode("CARDIO");
        long pulseFieldId = fieldByKey(cardio, "pulse").get("id").asLong();
        long ecgFieldId = fieldByKey(cardio, "ecg").get("id").asLong();
        long chestPainFieldId = fieldByKey(cardio, "chest_pain").get("id").asLong();
        // 1) rename a field's labels
        mockMvc.perform(put("/api/specialties/fields/" + pulseFieldId)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"key\":\"pulse\",\"labelAr\":\"النبض المعدّل\",\"labelFr\":\"Pouls modifié\","
                                + "\"type\":\"NUMBER\",\"unit\":\"bpm\"}"))
                .andExpect(status().isOk());
        // 2) relabel a SELECT option
        mockMvc.perform(put("/api/specialties/fields/" + ecgFieldId)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"key\":\"ecg\",\"labelAr\":\"تخطيط القلب ECG\",\"labelFr\":\"ECG\",\"type\":\"SELECT\","
                                + "\"options\":[{\"value\":\"normal\",\"ar\":\"عادي\",\"fr\":\"Ordinaire\"},"
                                + "{\"value\":\"abnormal\",\"ar\":\"غير طبيعي\",\"fr\":\"Anormal\"},"
                                + "{\"value\":\"not_done\",\"ar\":\"لم يُجرَ\",\"fr\":\"Non réalisé\"}]}"))
                .andExpect(status().isOk());
        // 3) delete a field from the definition
        mockMvc.perform(delete("/api/specialties/fields/" + chestPainFieldId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk());
        // 4) add a brand-new field to the definition
        mockMvc.perform(post("/api/specialties/sheets/" + cardioId + "/fields")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"key\":\"troponin\",\"labelAr\":\"تروبونين\",\"labelFr\":\"Troponine\",\"type\":\"NUMBER\"}"))
                .andExpect(status().isCreated());

        // The filled entry is UNTOUCHED: 5 values, original labels everywhere.
        JsonNode entry = entryById(entries(consultationB), cardioEntryId);
        assertNotNull(entry);
        assertEquals(5, entry.get("values").size());
        assertEquals("النبض", valueByKey(entry, "pulse").get("labelAr").asText());
        assertEquals("Pouls", valueByKey(entry, "pulse").get("labelFr").asText());
        assertEquals("72", valueByKey(entry, "pulse").get("value").asText());
        JsonNode ecg = valueByKey(entry, "ecg");
        assertEquals("normal", ecg.get("value").asText());
        assertEquals("طبيعي", ecg.get("valueLabelAr").asText());
        assertEquals("Normal", ecg.get("valueLabelFr").asText());
        JsonNode chestPain = valueByKey(entry, "chest_pain");
        assertNotNull(chestPain, "the deleted definition field must survive in the snapshot");
        assertEquals("none", chestPain.get("value").asText());
        assertEquals("لا يوجد", chestPain.get("valueLabelAr").asText());
        assertNull(valueByKey(entry, "troponin"), "fields added later must not appear in old entries");

        // Edits validate against the SNAPSHOT: the deleted field still edits,
        // with its snapshot option list; the added field is unknown here.
        String base = "/api/consultations/" + consultationB + "/sheets/" + cardioEntryId;
        MvcResult updated = mockMvc.perform(put(base)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"values\":{\"blood_pressure\":\"13/9\",\"pulse\":80,\"ecg\":\"abnormal\","
                                + "\"risk_factors\":\"Tabac\",\"chest_pain\":\"typical\"}}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode updatedEntry = json(updated);
        assertEquals("80", valueByKey(updatedEntry, "pulse").get("value").asText());
        assertEquals("typical", valueByKey(updatedEntry, "chest_pain").get("value").asText());
        assertEquals("نموذجي", valueByKey(updatedEntry, "chest_pain").get("valueLabelAr").asText());
        assertEquals("abnormal", valueByKey(updatedEntry, "ecg").get("value").asText());
        MvcResult addedKey = mockMvc.perform(put(base)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"values\":{\"troponin\":\"0.1\"}}"))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertEquals("UNKNOWN_FIELD", json(addedKey).get("error").asText());
        assertEquals("troponin", json(addedKey).get("key").asText());
    }

    @Test
    @Order(9)
    void deleteEntryCascades() throws Exception {
        // An entry addressed under the WRONG consultation is a 404.
        mockMvc.perform(delete("/api/consultations/" + consultationB + "/sheets/" + gynEntryId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("SHEET_ENTRY_NOT_FOUND"));
        mockMvc.perform(delete("/api/consultations/" + consultationA + "/sheets/" + paedsEntryId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(true));
        assertEquals(0, valueRepository.countByEntryId(paedsEntryId));
        JsonNode list = entries(consultationA);
        assertEquals(1, list.size());
        assertNotNull(entryByCode(list, "GYN"));
        // Deleting it again is a 404, and the freed sheet can be filled anew.
        mockMvc.perform(delete("/api/consultations/" + consultationA + "/sheets/" + paedsEntryId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isNotFound());
        fill(consultationA, sheetId("PAEDS"), "{\"weight\":13}", 201);
        assertEquals(2, entries(consultationA).size());
    }

    @Test
    @Order(10)
    void auditTrailAndModuleToggleRoundTrip() throws Exception {
        assertTrue(accessLogRepository.countByActionAndSuccess("SHEET_FILL", true) >= 5,
                "fills: GYN, PAEDS x2, custom, CARDIO");
        assertTrue(accessLogRepository.countByActionAndSuccess("SHEET_FILL_UPDATE", true) >= 2);
        assertTrue(accessLogRepository.countByActionAndSuccess("SHEET_FILL_DELETE", true) >= 1);

        // Module off: filled data is not served; module back on: intact.
        setSpecialtiesEnabled(false);
        mockMvc.perform(get("/api/consultations/" + consultationA + "/sheets")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
        setSpecialtiesEnabled(true);
        JsonNode list = entries(consultationA);
        assertEquals(2, list.size());
        JsonNode gyn = entryByCode(list, "GYN");
        assertEquals("O+", valueByKey(gyn, "blood_group").get("value").asText());
    }
}
