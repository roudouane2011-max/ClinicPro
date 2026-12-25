package com.clinicpro;

import com.clinicpro.repo.AccessLogRepository;
import com.clinicpro.repo.ConsultationRepository;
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
import java.security.MessageDigest;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Item 4 — general consultation sheet + attachments + patient visit history.
 * Isolated test DB + isolated attachment data dir, so Items 1–3 suites are
 * untouched. The secrecy split is the heart of the suite: the consultation
 * sheet and attachment CONTENT are doctor-only (403 for reception/assistant),
 * while visit-history metadata is shared and only the doctor's rows carry a
 * diagnosis.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:sqlite:${java.io.tmpdir}/clinicpro-consult-test.db",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "clinicpro.data-dir=${java.io.tmpdir}/clinicpro-consult-test-data"
})
class ClinicProConsultationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ConsultationRepository consultationRepository;

    @Autowired
    AccessLogRepository accessLogRepository;

    private final ObjectMapper mapper = new ObjectMapper();

    private static String doctorToken;
    private static String receptionToken;
    private static String assistantToken;
    private static long patientId;
    private static long patient2Id;
    private static long visitId;       // patient 1: WAITING -> IN_CONSULT -> sheet written
    private static long noShowVisitId; // patient 2: WAITING -> NO_SHOW (sheet must be refused)
    private static long attachmentId;
    private static byte[] pdfBytes;
    private static String pdfSha256;

    private static final String DIAGNOSIS = "Grippe saisonniere";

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
                                + "\",\"fullName\":\"" + username + "\",\"role\":\"" + role + "\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
    }

    private long createPatient(String token, String lastName, String phone) throws Exception {
        String body = "{\"lastName\":\"" + lastName + "\",\"firstName\":\"Test\",\"sex\":\"F\","
                + "\"phone\":\"" + phone + "\",\"coverage\":\"CNAS\",\"allergies\":\"Penicilline\"}";
        MvcResult result = mockMvc.perform(post("/api/patients")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private long walkIn(String token, long patientId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/visits/walk-in")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":" + patientId + ",\"reason\":\"Fievre\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private void setStatus(String token, long visitId, String status, int expected) throws Exception {
        var req = post("/api/visits/" + visitId + "/status")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"" + status + "\"}");
        mockMvc.perform(req).andExpect(status().is(expected));
    }

    private String sheetJson(String diagnosis) {
        return "{\"complaint\":\"Fievre et toux\",\"examination\":\"Gorge rouge\","
                + "\"diagnosis\":\"" + diagnosis + "\",\"plan\":\"Repos et paracetamol\","
                + "\"temperature\":\"38.5\",\"bloodPressure\":\"12/8\",\"pulse\":\"88\","
                + "\"weight\":\"64\",\"height\":\"168\"}";
    }

    @Test
    @Order(1)
    void setupUsersPatientsAndVisits() throws Exception {
        mockMvc.perform(post("/api/setup/first-doctor")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dr.cons\",\"password\":\"DoctorPass1\",\"fullName\":\"Dr Consult\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
        doctorToken = login("dr.cons", "DoctorPass1");
        createUser("rec.cons", "ReceptionPass1", "RECEPTION");
        createUser("ast.cons", "AssistantPass1", "ASSISTANT");
        receptionToken = login("rec.cons", "ReceptionPass1");
        assistantToken = login("ast.cons", "AssistantPass1");

        patientId = createPatient(receptionToken, "ConsultPatient", "0600000001");
        patient2Id = createPatient(receptionToken, "NoShowPatient", "0600000002");
        visitId = walkIn(receptionToken, patientId);
        noShowVisitId = walkIn(receptionToken, patient2Id);
        // Doctor opens the consultation for patient 1
        setStatus(doctorToken, visitId, "IN_CONSULT", 200);
        // Patient 2 never shows up
        setStatus(receptionToken, noShowVisitId, "NO_SHOW", 200);
    }

    @Test
    @Order(2)
    void unauthenticatedConsultationAndAttachmentRequestsGet401() throws Exception {
        mockMvc.perform(get("/api/visits/" + visitId + "/consultation"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/visits/" + visitId + "/consultation")
                        .contentType(MediaType.APPLICATION_JSON).content(sheetJson(DIAGNOSIS)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/patients/" + patientId + "/visits"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/patients/" + patientId + "/attachments"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/attachments/1/download"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Order(3)
    void doctorCreatesSheetAndGetReturnsIt() throws Exception {
        // No sheet yet -> 404
        mockMvc.perform(get("/api/visits/" + visitId + "/consultation")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isNotFound());
        // Create -> 201 with every field
        mockMvc.perform(post("/api/visits/" + visitId + "/consultation")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sheetJson(DIAGNOSIS)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.complaint").value("Fievre et toux"))
                .andExpect(jsonPath("$.examination").value("Gorge rouge"))
                .andExpect(jsonPath("$.diagnosis").value(DIAGNOSIS))
                .andExpect(jsonPath("$.plan").value("Repos et paracetamol"))
                .andExpect(jsonPath("$.temperature").value("38.5"))
                .andExpect(jsonPath("$.bloodPressure").value("12/8"))
                .andExpect(jsonPath("$.pulse").value("88"))
                .andExpect(jsonPath("$.weight").value("64"))
                .andExpect(jsonPath("$.height").value("168"))
                .andExpect(jsonPath("$.visitId").value((int) visitId))
                .andExpect(jsonPath("$.patientId").value((int) patientId));
        // GET returns the same sheet
        mockMvc.perform(get("/api/visits/" + visitId + "/consultation")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diagnosis").value(DIAGNOSIS));
        assertEquals(1, consultationRepository.countByVisitId(visitId));
    }

    @Test
    @Order(4)
    void secondSaveUpdatesSameRowAndPostConflicts() throws Exception {
        // POST again on the same visit -> 409 (one sheet per visit)
        mockMvc.perform(post("/api/visits/" + visitId + "/consultation")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sheetJson("Autre")))
                .andExpect(status().isConflict());
        // PUT updates the SAME row (diagnosis refined, count stays 1)
        mockMvc.perform(put("/api/visits/" + visitId + "/consultation")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sheetJson(DIAGNOSIS + " confirmee")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diagnosis").value(DIAGNOSIS + " confirmee"));
        assertEquals(1, consultationRepository.countByVisitId(visitId));
        // Audit: both successful saves + the views left CONSULTATION_* rows
        assertTrue(accessLogRepository.countByActionAndSuccess("CONSULTATION_SAVE", true) >= 2);
        assertTrue(accessLogRepository.countByActionAndSuccess("CONSULTATION_VIEW", true) >= 1);
    }

    @Test
    @Order(5)
    void receptionAndAssistantGet403OnSheet() throws Exception {
        for (String token : new String[]{receptionToken, assistantToken}) {
            mockMvc.perform(get("/api/visits/" + visitId + "/consultation")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post("/api/visits/" + visitId + "/consultation")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(sheetJson("Interdit")))
                    .andExpect(status().isForbidden());
            mockMvc.perform(put("/api/visits/" + visitId + "/consultation")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(sheetJson("Interdit")))
                    .andExpect(status().isForbidden());
        }
        // The stored sheet is untouched by the forbidden attempts
        mockMvc.perform(get("/api/visits/" + visitId + "/consultation")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diagnosis").value(DIAGNOSIS + " confirmee"));
    }

    @Test
    @Order(6)
    void sheetOnNoShowVisitGets400() throws Exception {
        mockMvc.perform(post("/api/visits/" + noShowVisitId + "/consultation")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sheetJson("Jamais")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/visits/" + noShowVisitId + "/consultation")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sheetJson("Jamais")))
                .andExpect(status().isBadRequest());
        assertEquals(0, consultationRepository.countByVisitId(noShowVisitId));
        // Unknown visit -> 404
        mockMvc.perform(post("/api/visits/999999/consultation")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sheetJson("Jamais")))
                .andExpect(status().isNotFound());
    }

    @Test
    @Order(7)
    void attachmentUploadRulesAndDownloadSplit() throws Exception {
        pdfBytes = "%PDF-1.4\n1 0 obj\n<<>>\nendobj\n%%EOF\n".getBytes(StandardCharsets.UTF_8);
        pdfSha256 = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(pdfBytes));

        // Reception uploads a small PDF (desk intake) -> 201 metadata
        MockMultipartFile pdf = new MockMultipartFile("file", "analyse.pdf", "application/pdf", pdfBytes);
        MvcResult up = mockMvc.perform(multipart("/api/patients/" + patientId + "/attachments")
                        .file(pdf).header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fileName").value("analyse.pdf"))
                .andExpect(jsonPath("$.mime").value("application/pdf"))
                .andExpect(jsonPath("$.sizeBytes").value(pdfBytes.length))
                .andExpect(jsonPath("$.patientId").value((int) patientId))
                .andReturn();
        attachmentId = mapper.readTree(up.getResponse().getContentAsString()).get("id").asLong();

        // .exe is refused -> 400
        MockMultipartFile exe = new MockMultipartFile("file", "evil.exe",
                "application/octet-stream", "MZ".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/patients/" + patientId + "/attachments")
                        .file(exe).header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isBadRequest());

        // >10 MB PDF is refused by the app's own rule -> 400
        byte[] big = new byte[10 * 1024 * 1024 + 1];
        System.arraycopy("%PDF-1.4".getBytes(StandardCharsets.UTF_8), 0, big, 0, 8);
        MockMultipartFile bigPdf = new MockMultipartFile("file", "big.pdf", "application/pdf", big);
        mockMvc.perform(multipart("/api/patients/" + patientId + "/attachments")
                        .file(bigPdf).header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isBadRequest());

        // Metadata list is open to reception and carries NO content
        MvcResult list = mockMvc.perform(get("/api/patients/" + patientId + "/attachments")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].fileName").value("analyse.pdf"))
                .andReturn();
        String listRaw = list.getResponse().getContentAsString();
        assertFalse(listRaw.contains("storedPath"), "metadata must not expose the stored path");
        assertFalse(listRaw.contains("%PDF"), "metadata must not carry file content");

        // Content download: reception and assistant -> 403
        mockMvc.perform(get("/api/attachments/" + attachmentId + "/download")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/attachments/" + attachmentId + "/download")
                        .header("Authorization", "Bearer " + assistantToken))
                .andExpect(status().isForbidden());

        // Doctor downloads -> 200, byte-identical (hash compared)
        MvcResult dl = mockMvc.perform(get("/api/attachments/" + attachmentId + "/download")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        byte[] got = dl.getResponse().getContentAsByteArray();
        assertEquals(pdfBytes.length, got.length);
        assertEquals(pdfSha256, HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(got)));

        // Delete is doctor-only too
        mockMvc.perform(delete("/api/attachments/" + attachmentId)
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden());

        assertTrue(accessLogRepository.countByActionAndSuccess("ATTACHMENT_UPLOAD", true) >= 1);
        assertTrue(accessLogRepository.countByActionAndSuccess("ATTACHMENT_DOWNLOAD", true) >= 1);
    }

    @Test
    @Order(8)
    void historySplitDoctorSeesDiagnosisReceptionDoesNot() throws Exception {
        // Reception: metadata + hasConsultation, NO diagnosis key, NO diagnosis text
        MvcResult rec = mockMvc.perform(get("/api/patients/" + patientId + "/visits")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andReturn();
        String recRaw = rec.getResponse().getContentAsString();
        JsonNode recRows = mapper.readTree(recRaw);
        assertEquals(1, recRows.size());
        assertEquals((int) visitId, recRows.get(0).get("visitId").asInt());
        assertEquals("IN_CONSULT", recRows.get(0).get("status").asText());
        assertTrue(recRows.get(0).get("hasConsultation").asBoolean());
        assertFalse(recRaw.contains("diagnosis"), "non-doctor history must not contain a diagnosis key");
        assertFalse(recRaw.contains("Grippe"), "non-doctor history must not leak the diagnosis text");

        // Doctor: same row PLUS the diagnosis line
        MvcResult doc = mockMvc.perform(get("/api/patients/" + patientId + "/visits")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].hasConsultation").value(true))
                .andExpect(jsonPath("$[0].diagnosis").value(DIAGNOSIS + " confirmee"))
                .andReturn();
        assertEquals(1, mapper.readTree(doc.getResponse().getContentAsString()).size());

        // Patient 2 (NO_SHOW, no sheet): hasConsultation=false for both roles
        mockMvc.perform(get("/api/patients/" + patient2Id + "/visits")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].hasConsultation").value(false))
                .andExpect(jsonPath("$[0].status").value("NO_SHOW"));
        // Unknown patient -> 404
        mockMvc.perform(get("/api/patients/999999/visits")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isNotFound());
    }
}
