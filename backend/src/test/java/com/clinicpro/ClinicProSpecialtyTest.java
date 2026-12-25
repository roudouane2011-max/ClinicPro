package com.clinicpro;

import com.clinicpro.domain.ModuleLicence;
import com.clinicpro.repo.AccessLogRepository;
import com.clinicpro.repo.ModuleLicenceRepository;
import com.clinicpro.repo.SheetFieldRepository;
import com.clinicpro.repo.SpecialtySheetRepository;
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
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 4, Item S1 — specialty sheets framework: sheet DEFINITIONS plus the
 * doctor's field editor. The four builtin starter templates (PAEDS / GYN /
 * CARDIO / EYE) are seeded by DataSeeder as editable starting points;
 * management is DOCTOR-only behind the SPECIALTIES licence gate, field keys
 * are immutable, builtin sheets can be deactivated but never deleted, and
 * deleting a definition never touches filled data (there is none yet —
 * filling is Item S2). Isolated test DB.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:sqlite:${java.io.tmpdir}/clinicpro-specialty-test.db",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "clinicpro.data-dir=${java.io.tmpdir}/clinicpro-specialty-test-data"
})
class ClinicProSpecialtyTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ModuleLicenceRepository licenceRepository;

    @Autowired
    SpecialtySheetRepository sheetRepository;

    @Autowired
    SheetFieldRepository fieldRepository;

    @Autowired
    AccessLogRepository accessLogRepository;

    private final ObjectMapper mapper = new ObjectMapper();

    private static String doctorToken;
    private static String receptionToken;
    private static String assistantToken;
    private static long customSheetId;
    private static long customSheet2Id;
    private static long glucoseFieldId;
    private static long sheet2FieldA;
    private static long sheet2FieldB;
    private static long sheet2FieldC;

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

    private JsonNode listSheets() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/specialties/sheets")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        return json(result);
    }

    private JsonNode sheetByCode(JsonNode sheets, String code) {
        for (JsonNode sheet : sheets) {
            if (code.equals(sheet.get("code").asText())) {
                return sheet;
            }
        }
        return null;
    }

    private List<String> fieldKeys(JsonNode sheet) {
        List<String> keys = new ArrayList<>();
        sheet.get("fields").forEach(f -> keys.add(f.get("key").asText()));
        return keys;
    }

    private JsonNode fieldByKey(JsonNode sheet, String key) {
        for (JsonNode field : sheet.get("fields")) {
            if (key.equals(field.get("key").asText())) {
                return field;
            }
        }
        return null;
    }

    @Test
    @Order(1)
    void setupUsers() throws Exception {
        mockMvc.perform(post("/api/setup/first-doctor")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dr.spec\",\"password\":\"DoctorPass1\",\"fullName\":\"Dr Spec\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
        doctorToken = login("dr.spec", "DoctorPass1");
        createUser("rec.spec", "ReceptionPass1", "RECEPTION");
        createUser("ast.spec", "AssistantPass1", "ASSISTANT");
        receptionToken = login("rec.spec", "ReceptionPass1");
        assistantToken = login("ast.spec", "AssistantPass1");
        assertFalse(licenceRepository.findByModuleCode(ModuleLicence.ModuleCode.SPECIALTIES)
                .orElseThrow().isEnabled());
    }

    @Test
    @Order(2)
    void moduleOffBlocksEverything() throws Exception {
        // Even the doctor is refused while the licence flag is off — and the
        // module gate runs BEFORE the role gate (reception sees the same).
        mockMvc.perform(get("/api/specialties/sheets")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
        mockMvc.perform(get("/api/specialties/sheets")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
        mockMvc.perform(post("/api/specialties/sheets")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nameAr\":\"x\",\"nameFr\":\"x\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
        mockMvc.perform(post("/api/specialties/sheets/1/fields")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"key\":\"a\",\"labelAr\":\"a\",\"labelFr\":\"a\",\"type\":\"TEXT\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
    }

    @Test
    @Order(3)
    void managementIsDoctorOnly() throws Exception {
        setSpecialtiesEnabled(true);
        // Reads included: sheet management belongs to the doctor alone.
        mockMvc.perform(get("/api/specialties/sheets")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("DOCTOR_ONLY"));
        mockMvc.perform(get("/api/specialties/sheets")
                        .header("Authorization", "Bearer " + assistantToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("DOCTOR_ONLY"));
        mockMvc.perform(post("/api/specialties/sheets")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nameAr\":\"x\",\"nameFr\":\"x\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("DOCTOR_ONLY"));
        mockMvc.perform(delete("/api/specialties/fields/1")
                        .header("Authorization", "Bearer " + assistantToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("DOCTOR_ONLY"));
        mockMvc.perform(get("/api/specialties/sheets"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Order(4)
    void startersSeededExactly() throws Exception {
        JsonNode sheets = listSheets();
        assertEquals(4, sheets.size());
        assertEquals(4, sheetRepository.count());
        assertEquals(22, fieldRepository.count());

        JsonNode paeds = sheetByCode(sheets, "PAEDS");
        JsonNode gyn = sheetByCode(sheets, "GYN");
        JsonNode cardio = sheetByCode(sheets, "CARDIO");
        JsonNode eye = sheetByCode(sheets, "EYE");
        assertNotNull(paeds); assertNotNull(gyn); assertNotNull(cardio); assertNotNull(eye);
        for (JsonNode sheet : sheets) {
            assertTrue(sheet.get("builtin").asBoolean(), "starter must be builtin");
            assertTrue(sheet.get("active").asBoolean(), "starter must ship active");
        }
        assertEquals("أطفال", paeds.get("nameAr").asText());
        assertEquals("Pédiatrie", paeds.get("nameFr").asText());
        assertEquals("نساء وتوليد", gyn.get("nameAr").asText());
        assertEquals("Gynécologie-obstétrique", gyn.get("nameFr").asText());
        assertEquals(6, paeds.get("fieldCount").asInt());
        assertEquals(6, gyn.get("fieldCount").asInt());
        assertEquals(5, cardio.get("fieldCount").asInt());
        assertEquals(5, eye.get("fieldCount").asInt());

        // PAEDS: keys in the shipped order, types and units exact.
        assertEquals(List.of("weight", "height", "temperature", "head_circumference",
                "vaccination", "development"), fieldKeys(paeds));
        JsonNode weight = fieldByKey(paeds, "weight");
        assertEquals("NUMBER", weight.get("type").asText());
        assertEquals("kg", weight.get("unit").asText());
        assertEquals("الوزن", weight.get("labelAr").asText());
        assertEquals("Poids", weight.get("labelFr").asText());
        assertEquals("°C", fieldByKey(paeds, "temperature").get("unit").asText());
        assertEquals("TEXTAREA", fieldByKey(paeds, "vaccination").get("type").asText());
        assertTrue(fieldByKey(paeds, "weight").get("options").isNull());

        // GYN: blood group is a SELECT with the 8 groups, in order.
        assertEquals(List.of("lmp", "gestational_age", "gravida", "para",
                "blood_pressure", "blood_group"), fieldKeys(gyn));
        assertEquals("DATE", fieldByKey(gyn, "lmp").get("type").asText());
        assertEquals("sem", fieldByKey(gyn, "gestational_age").get("unit").asText());
        JsonNode bloodGroup = fieldByKey(gyn, "blood_group");
        assertEquals("SELECT", bloodGroup.get("type").asText());
        assertEquals(8, bloodGroup.get("options").size());
        List<String> groups = new ArrayList<>();
        bloodGroup.get("options").forEach(o -> groups.add(o.get("value").asText()));
        assertEquals(List.of("A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-"), groups);

        // CARDIO: ECG options carry bilingual labels; pulse unit is bpm.
        assertEquals(List.of("blood_pressure", "pulse", "ecg", "risk_factors", "chest_pain"),
                fieldKeys(cardio));
        assertEquals("bpm", fieldByKey(cardio, "pulse").get("unit").asText());
        JsonNode ecg = fieldByKey(cardio, "ecg");
        List<String> ecgValues = new ArrayList<>();
        ecg.get("options").forEach(o -> ecgValues.add(o.get("value").asText()));
        assertEquals(List.of("normal", "abnormal", "not_done"), ecgValues);
        assertEquals("طبيعي", ecg.get("options").get(0).get("ar").asText());
        assertEquals("Normal", ecg.get("options").get(0).get("fr").asText());
        assertEquals("لم يُجرَ", ecg.get("options").get(2).get("ar").asText());

        // EYE: intraocular pressure in mmHg.
        assertEquals(List.of("visual_acuity_r", "visual_acuity_l", "iop",
                "glasses_rx", "fundus"), fieldKeys(eye));
        assertEquals("mmHg", fieldByKey(eye, "iop").get("unit").asText());
    }

    @Test
    @Order(5)
    void customSheetAndFieldsHappyPath() throws Exception {
        MvcResult created = mockMvc.perform(post("/api/specialties/sheets")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nameAr\":\"متابعة السكري\",\"nameFr\":\"Suivi du diabète\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode sheet = json(created);
        customSheetId = sheet.get("id").asLong();
        assertEquals("CUSTOM-" + customSheetId, sheet.get("code").asText());
        assertFalse(sheet.get("builtin").asBoolean());
        assertTrue(sheet.get("active").asBoolean());
        assertEquals(0, sheet.get("fieldCount").asInt());
        assertEquals("متابعة السكري", sheet.get("nameAr").asText());

        MvcResult f1 = mockMvc.perform(post("/api/specialties/sheets/" + customSheetId + "/fields")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"key\":\"fasting_glucose\",\"labelAr\":\"سكر صائم\","
                                + "\"labelFr\":\"Glycémie à jeun\",\"type\":\"NUMBER\","
                                + "\"unit\":\"g/L\",\"required\":true}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode glucose = json(f1);
        glucoseFieldId = glucose.get("id").asLong();
        assertEquals("fasting_glucose", glucose.get("key").asText());
        assertEquals("g/L", glucose.get("unit").asText());
        assertTrue(glucose.get("required").asBoolean());
        assertTrue(glucose.get("options").isNull());

        MvcResult f2 = mockMvc.perform(post("/api/specialties/sheets/" + customSheetId + "/fields")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"key\":\"control_level\",\"labelAr\":\"مستوى التحكم\","
                                + "\"labelFr\":\"Niveau de contrôle\",\"type\":\"SELECT\",\"options\":["
                                + "{\"value\":\"good\",\"ar\":\"جيد\",\"fr\":\"Bon\"},"
                                + "{\"value\":\"medium\",\"ar\":\"متوسط\",\"fr\":\"Moyen\"},"
                                + "{\"value\":\"poor\",\"ar\":\"ضعيف\",\"fr\":\"Mauvais\"}]}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode control = json(f2);
        assertEquals(3, control.get("options").size());
        assertEquals("متوسط", control.get("options").get(1).get("ar").asText());

        JsonNode sheets = listSheets();
        JsonNode custom = sheetByCode(sheets, "CUSTOM-" + customSheetId);
        assertNotNull(custom);
        assertEquals(2, custom.get("fieldCount").asInt());
        assertEquals(List.of("fasting_glucose", "control_level"), fieldKeys(custom));
    }

    @Test
    @Order(6)
    void fieldValidationErrors() throws Exception {
        String base = "/api/specialties/sheets/" + customSheetId + "/fields";
        // Duplicate key within the same sheet.
        mockMvc.perform(post(base)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"key\":\"fasting_glucose\",\"labelAr\":\"x\",\"labelFr\":\"x\",\"type\":\"TEXT\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("DUPLICATE_FIELD_KEY"));
        // Invalid keys: capitals/spaces, leading digit, empty-ish.
        mockMvc.perform(post(base)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"key\":\"Bad Key\",\"labelAr\":\"x\",\"labelFr\":\"x\",\"type\":\"TEXT\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_FIELD_KEY"));
        mockMvc.perform(post(base)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"key\":\"1abc\",\"labelAr\":\"x\",\"labelFr\":\"x\",\"type\":\"TEXT\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_FIELD_KEY"));
        // SELECT needs at least one option.
        mockMvc.perform(post(base)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"key\":\"no_opts\",\"labelAr\":\"x\",\"labelFr\":\"x\",\"type\":\"SELECT\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("OPTIONS_REQUIRED"));
        mockMvc.perform(post(base)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"key\":\"empty_opts\",\"labelAr\":\"x\",\"labelFr\":\"x\",\"type\":\"SELECT\",\"options\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("OPTIONS_REQUIRED"));
        // Duplicate option values are refused.
        mockMvc.perform(post(base)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"key\":\"dup_opts\",\"labelAr\":\"x\",\"labelFr\":\"x\",\"type\":\"SELECT\",\"options\":["
                                + "{\"value\":\"a\",\"ar\":\"a\",\"fr\":\"a\"},{\"value\":\"a\",\"ar\":\"b\",\"fr\":\"b\"}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_OPTION"));
        // Unknown type.
        mockMvc.perform(post(base)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"key\":\"widget\",\"labelAr\":\"x\",\"labelFr\":\"x\",\"type\":\"WIDGET\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_FIELD_TYPE"));
        // Unknown sheet.
        mockMvc.perform(post("/api/specialties/sheets/999999/fields")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"key\":\"a\",\"labelAr\":\"x\",\"labelFr\":\"x\",\"type\":\"TEXT\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("SHEET_NOT_FOUND"));
        // None of the refused fields was stored.
        assertEquals(2, fieldRepository.countBySheetId(customSheetId));
    }

    @Test
    @Order(7)
    void builtinProtectionAndFieldEditKeepsKey() throws Exception {
        JsonNode gyn = sheetByCode(listSheets(), "GYN");
        long gynId = gyn.get("id").asLong();
        // A builtin sheet cannot be deleted…
        mockMvc.perform(delete("/api/specialties/sheets/" + gynId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BUILTIN_SHEET"));
        // …but it can be deactivated and reactivated.
        mockMvc.perform(put("/api/specialties/sheets/" + gynId)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nameAr\":\"نساء وتوليد\",\"nameFr\":\"Gynécologie-obstétrique\",\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mockMvc.perform(put("/api/specialties/sheets/" + gynId)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nameAr\":\"نساء وتوليد\",\"nameFr\":\"Gynécologie-obstétrique\",\"active\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));

        // Field edit: labels / unit / required move, the key does not.
        JsonNode paeds = sheetByCode(listSheets(), "PAEDS");
        long weightId = fieldByKey(paeds, "weight").get("id").asLong();
        mockMvc.perform(put("/api/specialties/fields/" + weightId)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"key\":\"weight\",\"labelAr\":\"الوزن\",\"labelFr\":\"Poids (kg)\","
                                + "\"type\":\"NUMBER\",\"unit\":\"kg\",\"required\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.key").value("weight"))
                .andExpect(jsonPath("$.labelFr").value("Poids (kg)"))
                .andExpect(jsonPath("$.required").value(true));
        mockMvc.perform(put("/api/specialties/fields/" + weightId)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"key\":\"body_weight\",\"labelAr\":\"الوزن\",\"labelFr\":\"Poids\","
                                + "\"type\":\"NUMBER\",\"unit\":\"kg\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("FIELD_KEY_IMMUTABLE"));
        JsonNode paedsAfter = sheetByCode(listSheets(), "PAEDS");
        assertNotNull(fieldByKey(paedsAfter, "weight"));
        assertNull(fieldByKey(paedsAfter, "body_weight"));
        // Restore the starter label for later readers of this suite.
        mockMvc.perform(put("/api/specialties/fields/" + weightId)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"key\":\"weight\",\"labelAr\":\"الوزن\",\"labelFr\":\"Poids\","
                                + "\"type\":\"NUMBER\",\"unit\":\"kg\",\"required\":false}"))
                .andExpect(status().isOk());
    }

    @Test
    @Order(8)
    void reorderPersistsAndCustomDeleteCascades() throws Exception {
        MvcResult created = mockMvc.perform(post("/api/specialties/sheets")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nameAr\":\"ورقة ترتيب\",\"nameFr\":\"Feuille ordre\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        customSheet2Id = json(created).get("id").asLong();
        sheet2FieldA = addField(customSheet2Id, "a_key");
        sheet2FieldB = addField(customSheet2Id, "b_key");
        sheet2FieldC = addField(customSheet2Id, "c_key");

        // Reverse-ish reorder: c, a, b — and the GET reflects it.
        mockMvc.perform(post("/api/specialties/sheets/" + customSheet2Id + "/fields/reorder")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fieldIds\":[" + sheet2FieldC + "," + sheet2FieldA + "," + sheet2FieldB + "]}"))
                .andExpect(status().isOk());
        JsonNode sheet2 = sheetByCode(listSheets(), "CUSTOM-" + customSheet2Id);
        assertEquals(List.of("c_key", "a_key", "b_key"), fieldKeys(sheet2));

        // A partial / foreign id list is refused.
        mockMvc.perform(post("/api/specialties/sheets/" + customSheet2Id + "/fields/reorder")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fieldIds\":[" + sheet2FieldA + "," + sheet2FieldB + "]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_REORDER"));
        mockMvc.perform(post("/api/specialties/sheets/" + customSheet2Id + "/fields/reorder")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fieldIds\":[" + sheet2FieldA + "," + sheet2FieldB + "," + glucoseFieldId + "]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_REORDER"));

        // Deleting the FIRST custom sheet takes its fields with it.
        mockMvc.perform(delete("/api/specialties/sheets/" + customSheetId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(true));
        assertEquals(0, fieldRepository.countBySheetId(customSheetId));
        assertNull(sheetByCode(listSheets(), "CUSTOM-" + customSheetId));
        mockMvc.perform(delete("/api/specialties/fields/" + glucoseFieldId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("FIELD_NOT_FOUND"));
    }

    private long addField(long sheetId, String key) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/specialties/sheets/" + sheetId + "/fields")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"key\":\"" + key + "\",\"labelAr\":\"" + key + "\","
                                + "\"labelFr\":\"" + key + "\",\"type\":\"TEXT\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return json(result).get("id").asLong();
    }

    @Test
    @Order(9)
    void auditTrailAndModuleToggleRoundTrip() throws Exception {
        // One explicit field delete so FIELD_DELETE is on the trail.
        mockMvc.perform(delete("/api/specialties/fields/" + sheet2FieldB)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk());
        assertTrue(accessLogRepository.countByActionAndSuccess("SHEET_CREATE", true) >= 2);
        assertTrue(accessLogRepository.countByActionAndSuccess("SHEET_UPDATE", true) >= 2);
        assertTrue(accessLogRepository.countByActionAndSuccess("SHEET_DELETE", true) >= 1);
        assertTrue(accessLogRepository.countByActionAndSuccess("FIELD_CREATE", true) >= 5);
        assertTrue(accessLogRepository.countByActionAndSuccess("FIELD_UPDATE", true) >= 2);
        assertTrue(accessLogRepository.countByActionAndSuccess("FIELD_DELETE", true) >= 1);

        // Disabling the module closes the gate again; the definitions survive.
        setSpecialtiesEnabled(false);
        mockMvc.perform(get("/api/specialties/sheets")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
        setSpecialtiesEnabled(true);
        JsonNode sheets = listSheets();
        assertNotNull(sheetByCode(sheets, "CUSTOM-" + customSheet2Id));
        assertEquals(5, sheets.size());
    }
}
