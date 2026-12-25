package com.clinicpro;

import com.clinicpro.domain.Patient;
import com.clinicpro.repo.AccessLogRepository;
import com.clinicpro.repo.PatientRepository;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Item 2 — patient file + medical secrecy.
 * Isolated test DB (separate file + create-drop) so Item 1's ordered suite is untouched.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:sqlite:${java.io.tmpdir}/clinicpro-patient-test.db",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class ClinicProPatientTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    PatientRepository patientRepository;

    @Autowired
    AccessLogRepository accessLogRepository;

    private final ObjectMapper mapper = new ObjectMapper();

    private static String doctorToken;
    private static String receptionToken;
    private static long patientAId;   // created by reception (with a secretNotes attempt that must be dropped)
    private static long patientBId;   // created by doctor with a real secret note

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private static String patientJson(String lastName, String firstName, String phone, String secretNotes) {
        return "{"
                + "\"lastName\":\"" + lastName + "\","
                + "\"firstName\":\"" + firstName + "\","
                + "\"birthDate\":\"1990-05-17\","
                + "\"sex\":\"F\","
                + "\"phone\":\"" + phone + "\","
                + "\"phone2\":null,"
                + "\"wilaya\":\"Alger\","
                + "\"commune\":\"Bab Ezzouar\","
                + "\"address\":\"Cite 12\","
                + "\"coverage\":\"CNAS\","
                + "\"coverageNo\":\"123456789\","
                + "\"bloodGroup\":\"O+\","
                + "\"allergies\":\"Penicillin\","
                + "\"chronicNotes\":\"Asthma\","
                + "\"secretNotes\":" + (secretNotes == null ? "null" : "\"" + secretNotes + "\"")
                + "}";
    }

    @Test
    @Order(1)
    void setupDoctorAndReception() throws Exception {
        mockMvc.perform(post("/api/setup/first-doctor")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dr.pat\",\"password\":\"DoctorPass1\",\"fullName\":\"Dr Patient\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
        doctorToken = login("dr.pat", "DoctorPass1");
        mockMvc.perform(post("/api/admin/users")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"rec.pat\",\"password\":\"ReceptionPass1\",\"fullName\":\"Reception Patient\",\"role\":\"RECEPTION\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
        receptionToken = login("rec.pat", "ReceptionPass1");
    }

    @Test
    @Order(2)
    void unauthenticatedPatientRequestsGet401() throws Exception {
        mockMvc.perform(get("/api/patients")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/patients/1")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/patients")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(patientJson("X", "Y", "0500000000", null)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/patients/1")).andExpect(status().isUnauthorized());
    }

    @Test
    @Order(3)
    void receptionCreatesPatientWithSequentialFileNo() throws Exception {
        // Reception registers the patient (spec flow). The secretNotes in her payload
        // must be dropped by the core: she can never write the doctor's secret notes.
        MvcResult a = mockMvc.perform(post("/api/patients")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(patientJson("Benali", "Amina", "0505050505", "rec-secret-attempt")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fileNo").value(1))
                .andExpect(jsonPath("$.secretNotes").doesNotExist())
                .andReturn();
        patientAId = mapper.readTree(a.getResponse().getContentAsString()).get("id").asLong();

        MvcResult b = mockMvc.perform(post("/api/patients")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(patientJson("Cherif", "Yacine", "0606060606", "doctor-secret-note")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fileNo").value(2))
                .andExpect(jsonPath("$.secretNotes").value("doctor-secret-note"))
                .andReturn();
        patientBId = mapper.readTree(b.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    @Order(4)
    void searchFindsPatientByNamePhoneAndFileNo() throws Exception {
        mockMvc.perform(get("/api/patients").param("q", "benali")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].lastName").value("Benali"));
        mockMvc.perform(get("/api/patients").param("q", "0606060606")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].firstName").value("Yacine"));
        // q=1 matches ONLY file_no 1: neither test phone contains the digit 1.
        mockMvc.perform(get("/api/patients").param("q", "1")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].fileNo").value(1));
        // Full list carries no secretNotes key for reception either
        MvcResult list = mockMvc.perform(get("/api/patients")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andReturn();
        assertFalse(list.getResponse().getContentAsString().contains("secretNotes"),
                "reception list response must not contain the secretNotes key at all");
    }

    @Test
    @Order(5)
    void receptionDetailHasNoSecretNotesKey() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/patients/" + patientBId)
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.secretNotes").doesNotExist())
                .andReturn();
        String body = result.getResponse().getContentAsString();
        assertFalse(body.contains("secretNotes"), "secretNotes key must be absent for reception");
        assertFalse(body.contains("doctor-secret-note"), "secret content must never leak to reception");
    }

    @Test
    @Order(6)
    void doctorDetailHasSecretNotes() throws Exception {
        mockMvc.perform(get("/api/patients/" + patientBId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.secretNotes").value("doctor-secret-note"));
        // The note reception tried to write at creation was dropped: doctor sees null.
        MvcResult a = mockMvc.perform(get("/api/patients/" + patientAId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode node = mapper.readTree(a.getResponse().getContentAsString());
        assertTrue(node.get("secretNotes") == null || node.get("secretNotes").isNull(),
                "reception's secretNotes attempt must have been dropped at creation");
    }

    @Test
    @Order(7)
    void receptionCannotOverwriteSecretNotes() throws Exception {
        String hack = patientJson("Cherif", "Yacine", "0770999888", "HACKED-NOTE");
        mockMvc.perform(put("/api/patients/" + patientBId)
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(hack))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.secretNotes").doesNotExist())
                .andExpect(jsonPath("$.phone").value("0770999888")); // public fields DO update
        // Doctor's note is intact
        mockMvc.perform(get("/api/patients/" + patientBId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.secretNotes").value("doctor-secret-note"))
                .andExpect(jsonPath("$.phone").value("0770999888"));
        Patient stored = patientRepository.findById(patientBId).orElseThrow();
        assertEquals("doctor-secret-note", stored.getSecretNotes());
    }

    @Test
    @Order(8)
    void patientViewIsAudited() throws Exception {
        long before = accessLogRepository.countByActionAndSuccess("PATIENT_VIEW", true);
        mockMvc.perform(get("/api/patients/" + patientAId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk());
        long after = accessLogRepository.countByActionAndSuccess("PATIENT_VIEW", true);
        assertEquals(before + 1, after, "opening a patient file must write a PATIENT_VIEW audit row");
    }

    @Test
    @Order(9)
    void receptionDeleteIsForbidden() throws Exception {
        mockMvc.perform(delete("/api/patients/" + patientBId)
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden());
        // Still there
        mockMvc.perform(get("/api/patients/" + patientBId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk());
    }

    @Test
    @Order(10)
    void doctorSoftDeleteKeepsRowButHidesPatient() throws Exception {
        mockMvc.perform(delete("/api/patients/" + patientBId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/patients/" + patientBId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isNotFound());
        // Row still exists physically, with deleted_at set (soft delete)
        Patient stored = patientRepository.findById(patientBId).orElseThrow();
        assertNotNull(stored.getDeletedAt(), "soft delete must set deleted_at, never remove the row");
        // And it no longer shows in search/list
        mockMvc.perform(get("/api/patients").param("q", "Cherif")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
