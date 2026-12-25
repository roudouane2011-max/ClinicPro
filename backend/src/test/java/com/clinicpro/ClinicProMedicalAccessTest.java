package com.clinicpro;

import com.clinicpro.domain.AccessLog;
import com.clinicpro.domain.ModuleLicence;
import com.clinicpro.repo.AccessLogRepository;
import com.clinicpro.repo.MedicalAccessGrantRepository;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Post-plan item «الإذن الصريح» — the spec Core-6 exception to consultation
 * secrecy, modelled: a DOCTOR may grant a named staff user an explicit,
 * recorded, revocable permission to READ medical content (general sheet,
 * filled specialty sheets behind their module licence, attachment
 * downloads). Writes stay doctor-only, and the patient's secretNotes are
 * NEVER served to granted staff — they are absent from their payloads
 * exactly as for everyone else. Isolated test DB.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:sqlite:${java.io.tmpdir}/clinicpro-medaccess-test.db",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "clinicpro.data-dir=${java.io.tmpdir}/clinicpro-medaccess-test-data"
})
class ClinicProMedicalAccessTest {

    private static final String DIAGNOSIS = "DIAG-GRANT-4815";
    private static final String SECRET = "SECRET-GRANT-NEVER-9137";
    private static final byte[] PNG_BYTES = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4, 5};

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ModuleLicenceRepository licenceRepository;

    @Autowired
    AccessLogRepository accessLogRepository;

    @Autowired
    MedicalAccessGrantRepository grantRepository;

    private final ObjectMapper mapper = new ObjectMapper();

    private static String doctorToken;
    private static String receptionToken;
    private static String assistantToken;
    private static long doctorId;
    private static long receptionId;
    private static long assistantId;
    private static long patientId;
    private static long visitId;
    private static long consultationId;
    private static long attachmentId;
    private static long gynEntryId;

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

    private long createUser(String username, String password, String role) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/admin/users")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password
                                + "\",\"fullName\":\"" + username + "\",\"role\":\"" + role
                                + "\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return json(result).get("id").asLong();
    }

    private JsonNode json(MvcResult result) throws Exception {
        return mapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private String raw(MvcResult result) throws Exception {
        return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private MvcResult grant(long userId, int expected) throws Exception {
        return mockMvc.perform(post("/api/admin/medical-access/" + userId + "/grant")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().is(expected))
                .andReturn();
    }

    private MvcResult revoke(long userId, int expected) throws Exception {
        return mockMvc.perform(post("/api/admin/medical-access/" + userId + "/revoke")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().is(expected))
                .andReturn();
    }

    private long countLog(String action, Long userId, String targetPart) {
        return accessLogRepository.findAll().stream()
                .filter(a -> a.getAction().equals(action))
                .filter(a -> userId == null || userId.equals(a.getUserId()))
                .filter(a -> targetPart == null
                        || (a.getTarget() != null && a.getTarget().contains(targetPart)))
                .count();
    }

    /* ---------- tests ---------- */

    @Test
    @Order(1)
    void setupFixture() throws Exception {
        mockMvc.perform(post("/api/setup/first-doctor")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dr.grant\",\"password\":\"DoctorPass1\",\"fullName\":\"Dr Grant\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
        doctorToken = login("dr.grant", "DoctorPass1");
        MvcResult me = mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk()).andReturn();
        doctorId = json(me).get("id").asLong();
        receptionId = createUser("rec.grant", "ReceptionPass1", "RECEPTION");
        assistantId = createUser("ast.grant", "AssistantPass1", "ASSISTANT");
        receptionToken = login("rec.grant", "ReceptionPass1");
        assistantToken = login("ast.grant", "AssistantPass1");

        // Patient created BY THE DOCTOR so the secret note is really stored.
        MvcResult patient = mockMvc.perform(post("/api/patients")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lastName\":\"GrantPatient\",\"firstName\":\"Test\",\"sex\":\"F\","
                                + "\"phone\":\"0600000021\",\"coverage\":\"NONE\","
                                + "\"secretNotes\":\"" + SECRET + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        patientId = json(patient).get("id").asLong();
        assertEquals(SECRET, json(patient).get("secretNotes").asText(),
                "fixture sanity: the doctor's own payload carries the secret note");

        MvcResult walkIn = mockMvc.perform(post("/api/visits/walk-in")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":" + patientId + ",\"reason\":\"Suivi\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        visitId = json(walkIn).get("id").asLong();
        mockMvc.perform(post("/api/visits/" + visitId + "/status")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_CONSULT\"}"))
                .andExpect(status().isOk());
        MvcResult created = mockMvc.perform(post("/api/visits/" + visitId + "/consultation")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"complaint\":\"Controle\",\"diagnosis\":\"" + DIAGNOSIS + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        consultationId = json(created).get("id").asLong();

        // Attachment uploaded by reception (intake is open to all roles).
        MockMultipartFile file = new MockMultipartFile("file", "lab.png", "image/png", PNG_BYTES);
        MvcResult up = mockMvc.perform(multipart("/api/patients/" + patientId + "/attachments")
                        .file(file)
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isCreated())
                .andReturn();
        attachmentId = json(up).get("id").asLong();

        // A filled GYN sheet on the consultation (doctor, module on).
        setSpecialtiesEnabled(true);
        MvcResult sheets = mockMvc.perform(get("/api/specialties/sheets")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk()).andReturn();
        long gynId = -1;
        for (JsonNode sheet : json(sheets)) {
            if ("GYN".equals(sheet.get("code").asText())) {
                gynId = sheet.get("id").asLong();
            }
        }
        assertTrue(gynId > 0, "GYN starter must exist");
        MvcResult filled = mockMvc.perform(post("/api/consultations/" + consultationId + "/sheets")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sheetId\":" + gynId + ",\"values\":{\"lmp\":\"2026-09-01\","
                                + "\"gestational_age\":24,\"blood_group\":\"O+\"}}"))
                .andExpect(status().isCreated())
                .andReturn();
        gynEntryId = json(filled).get("id").asLong();
        assertTrue(grantRepository.findAll().isEmpty(), "no grants exist yet");
    }

    @Test
    @Order(2)
    void withoutGrantStaffAreRefusedEverywhere() throws Exception {
        for (String token : new String[]{receptionToken, assistantToken}) {
            mockMvc.perform(get("/api/visits/" + visitId + "/consultation")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error").value("DOCTOR_ONLY"));
            mockMvc.perform(get("/api/consultations/" + consultationId + "/sheets")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error").value("DOCTOR_ONLY"));
            mockMvc.perform(get("/api/attachments/" + attachmentId + "/download")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }
        // History: desk metadata yes, diagnosis NO (the key does not exist).
        MvcResult history = mockMvc.perform(get("/api/patients/" + patientId + "/visits")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andReturn();
        assertFalse(raw(history).contains(DIAGNOSIS), "no diagnosis for ungranted reception");
        assertFalse(json(history).get(0).has("diagnosis"), "diagnosis key absent, not nulled");
        // Own grant state endpoint: not granted.
        mockMvc.perform(get("/api/medical-access/me")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.granted").value(false));
    }

    @Test
    @Order(3)
    void grantLifecycleErrorsAndHappyPath() throws Exception {
        // Granting a doctor is refused: access is by role, not by grant.
        mockMvc.perform(post("/api/admin/medical-access/" + doctorId + "/grant")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("GRANT_NOT_NEEDED"));
        // Unknown user.
        mockMvc.perform(post("/api/admin/medical-access/999999/grant")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("USER_NOT_FOUND"));
        // Revoking without an active grant.
        mockMvc.perform(post("/api/admin/medical-access/" + receptionId + "/revoke")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("NO_ACTIVE_GRANT"));
        // Granting a deactivated user is refused.
        long spareId = createUser("spare.grant", "SparePass1", "ASSISTANT");
        mockMvc.perform(patch("/api/admin/users/" + spareId)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/admin/medical-access/" + spareId + "/grant")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("USER_INACTIVE"));
        // Staff cannot manage grants (doctor-only admin area).
        mockMvc.perform(get("/api/admin/medical-access")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/medical-access/" + assistantId + "/grant")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden());

        // Happy path: grant reception.
        MvcResult granted = grant(receptionId, 201);
        assertTrue(json(granted).get("granted").asBoolean());
        assertEquals("Dr Grant", json(granted).get("grantedByName").asText());
        assertFalse(json(granted).get("grantedAt").isNull());
        // Double grant is refused, not silently idempotent.
        mockMvc.perform(post("/api/admin/medical-access/" + receptionId + "/grant")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("ALREADY_GRANTED"));
        // The admin list reflects the states (staff only, doctors not listed).
        MvcResult list = mockMvc.perform(get("/api/admin/medical-access")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        boolean sawReception = false;
        boolean sawAssistant = false;
        for (JsonNode row : json(list)) {
            assertNotEquals(doctorId, row.get("userId").asLong(), "doctors are not listed");
            if (row.get("userId").asLong() == receptionId) {
                sawReception = true;
                assertTrue(row.get("granted").asBoolean());
            }
            if (row.get("userId").asLong() == assistantId) {
                sawAssistant = true;
                assertFalse(row.get("granted").asBoolean());
            }
        }
        assertTrue(sawReception && sawAssistant);
    }

    @Test
    @Order(4)
    void grantedReceptionReads() throws Exception {
        MvcResult sheet = mockMvc.perform(get("/api/visits/" + visitId + "/consultation")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(DIAGNOSIS, json(sheet).get("diagnosis").asText());

        MvcResult history = mockMvc.perform(get("/api/patients/" + patientId + "/visits")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(raw(history).contains(DIAGNOSIS), "granted history carries the diagnosis");

        MvcResult entries = mockMvc.perform(get("/api/consultations/" + consultationId + "/sheets")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(1, json(entries).size());
        assertEquals("GYN", json(entries).get(0).get("sheetCode").asText());

        MvcResult download = mockMvc.perform(get("/api/attachments/" + attachmentId + "/download")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andReturn();
        assertArrayEquals(PNG_BYTES, download.getResponse().getContentAsByteArray());

        mockMvc.perform(get("/api/medical-access/me")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.granted").value(true))
                .andExpect(jsonPath("$.grantedByName").value("Dr Grant"));
    }

    @Test
    @Order(5)
    void grantedWritesStillRefused() throws Exception {
        mockMvc.perform(put("/api/visits/" + visitId + "/consultation")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"complaint\":\"X\",\"diagnosis\":\"Y\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/consultations/" + consultationId + "/sheets")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sheetId\":1,\"values\":{}}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/consultations/" + consultationId + "/sheets/" + gynEntryId)
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"values\":{}}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/consultations/" + consultationId + "/sheets/" + gynEntryId)
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/attachments/" + attachmentId)
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/consultations/" + consultationId + "/prescriptions")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"freeText\":\"Doliprane\",\"dosage\":\"1g\"}]}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @Order(6)
    void moduleOffBeatsGrant() throws Exception {
        setSpecialtiesEnabled(false);
        mockMvc.perform(get("/api/consultations/" + consultationId + "/sheets")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
        setSpecialtiesEnabled(true);
        mockMvc.perform(get("/api/consultations/" + consultationId + "/sheets")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk());
    }

    @Test
    @Order(7)
    void assistantGrantWorksToo() throws Exception {
        grant(assistantId, 201);
        mockMvc.perform(get("/api/visits/" + visitId + "/consultation")
                        .header("Authorization", "Bearer " + assistantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diagnosis").value(DIAGNOSIS));
        mockMvc.perform(get("/api/consultations/" + consultationId + "/sheets")
                        .header("Authorization", "Bearer " + assistantToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/attachments/" + attachmentId + "/download")
                        .header("Authorization", "Bearer " + assistantToken))
                .andExpect(status().isOk());
    }

    @Test
    @Order(8)
    void grantedReadsAndGrantActionsAreLogged() throws Exception {
        // One more history read so the granted-history logging is exercised here.
        mockMvc.perform(get("/api/patients/" + patientId + "/visits")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk());
        assertTrue(countLog("CONSULTATION_VIEW", receptionId, "grant:") >= 2,
                "consultation GET + history diagnosis reads are logged with the grant id");
        assertTrue(countLog("SHEET_VIEW", receptionId, "grant:") >= 1,
                "granted sheet reads are logged");
        assertTrue(countLog("ATTACHMENT_DOWNLOAD", receptionId, "grant:") >= 1,
                "granted downloads are logged");
        assertTrue(countLog("MEDICAL_ACCESS_GRANT", doctorId, "user:" + receptionId) >= 1);
        assertTrue(countLog("MEDICAL_ACCESS_GRANT", doctorId, "user:" + assistantId) >= 1);
        // The doctor's own consultation views carry NO grant marker (unchanged behaviour).
        mockMvc.perform(get("/api/visits/" + visitId + "/consultation")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk());
        assertEquals(0, countLog("CONSULTATION_VIEW", doctorId, "grant:"),
                "doctor views are logged exactly as before, without a grant reference");
    }

    @Test
    @Order(9)
    void revokeIsImmediateAndRegrantWorks() throws Exception {
        MvcResult revoked = revoke(receptionId, 200);
        assertFalse(json(revoked).get("granted").asBoolean());
        assertEquals(1, json(revoked).get("revokeCount").asLong());
        assertFalse(json(revoked).get("lastRevokedAt").isNull());
        // Same token, very next requests: everything closes again.
        mockMvc.perform(get("/api/visits/" + visitId + "/consultation")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/consultations/" + consultationId + "/sheets")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/attachments/" + attachmentId + "/download")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden());
        assertTrue(countLog("MEDICAL_ACCESS_REVOKE", doctorId, "user:" + receptionId) >= 1);
        // Re-grant after revoke works and opens reads again.
        grant(receptionId, 201);
        mockMvc.perform(get("/api/visits/" + visitId + "/consultation")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk());
        assertEquals(2, grantRepository.findAll().stream()
                        .filter(g -> g.getUser().getId() == receptionId).count(),
                "the revoked row is kept and the re-grant is a second row");
        assertEquals(1, grantRepository.findAll().stream()
                        .filter(g -> g.getUser().getId() == receptionId && g.isActive()).count(),
                "exactly one active grant per user");
    }

    @Test
    @Order(10)
    void secretNotesNeverServedToGrantedStaff() throws Exception {
        // Reception currently holds an active grant (Order 9 re-grant).
        MvcResult patient = mockMvc.perform(get("/api/patients/" + patientId)
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andReturn();
        assertFalse(raw(patient).contains(SECRET));
        assertFalse(raw(patient).contains("secretNotes"), "the key itself must not exist");
        MvcResult list = mockMvc.perform(get("/api/patients")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andReturn();
        assertFalse(raw(list).contains(SECRET));
        MvcResult sheet = mockMvc.perform(get("/api/visits/" + visitId + "/consultation")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andReturn();
        assertFalse(raw(sheet).contains(SECRET));
        MvcResult history = mockMvc.perform(get("/api/patients/" + patientId + "/visits")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andReturn();
        assertFalse(raw(history).contains(SECRET));
        MvcResult entries = mockMvc.perform(get("/api/consultations/" + consultationId + "/sheets")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andReturn();
        assertFalse(raw(entries).contains(SECRET));
        // Sanity: the doctor still sees the note (the assertions above are not vacuous).
        MvcResult doctorView = mockMvc.perform(get("/api/patients/" + patientId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(raw(doctorView).contains(SECRET));
    }
}
