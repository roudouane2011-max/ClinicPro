package com.clinicpro;

import com.clinicpro.domain.ModuleLicence;
import com.clinicpro.repo.AccessLogRepository;
import com.clinicpro.repo.LabWorkRepository;
import com.clinicpro.repo.ModuleLicenceRepository;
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

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 2, Item D3 — dental laboratory works: send/receive tracking with a
 * DERIVED status (SENT / RECEIVED / OVERDUE, never stored), the logistics
 * permission split (reads for all roles, desk writes for doctor+reception,
 * delete for the doctor), date coherence, and received works locked as
 * history. Isolated test DB.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:sqlite:${java.io.tmpdir}/clinicpro-dentallab-test.db",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "clinicpro.data-dir=${java.io.tmpdir}/clinicpro-dentallab-test-data"
})
class ClinicProDentalLabTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ModuleLicenceRepository licenceRepository;

    @Autowired
    LabWorkRepository labWorkRepository;

    @Autowired
    AccessLogRepository accessLogRepository;

    private final ObjectMapper mapper = new ObjectMapper();

    private static String doctorToken;
    private static String receptionToken;
    private static String assistantToken;
    private static long patientId;
    private static long patient2Id;
    private static long plan1Id;
    private static long stage1Id;
    private static long plan2Id;
    private static long stage2Id;
    private static long workSentId;
    private static long workOverdueId;
    private static long workStageOnlyId;
    private static long workDeleteId;

    private static final LocalDate TODAY = LocalDate.now();

    private void setDentalEnabled(boolean enabled) {
        ModuleLicence licence = licenceRepository
                .findByModuleCode(ModuleLicence.ModuleCode.DENTAL).orElseThrow();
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

    private long createPatient(String token, String lastName) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/patients")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lastName\":\"" + lastName + "\",\"firstName\":\"Test\",\"sex\":\"M\","
                                + "\"phone\":\"0655555555\",\"coverage\":\"CNAS\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private String workJson(long patient, String lab, String description) {
        return "{\"patientId\":" + patient + ",\"labName\":\"" + lab
                + "\",\"workDescription\":\"" + description + "\"}";
    }

    @Test
    @Order(1)
    void setupUsersAndPatients() throws Exception {
        mockMvc.perform(post("/api/setup/first-doctor")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dr.lab\",\"password\":\"DoctorPass1\",\"fullName\":\"Dr Lab\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
        doctorToken = login("dr.lab", "DoctorPass1");
        createUser("rec.lab", "ReceptionPass1", "RECEPTION");
        createUser("ast.lab", "AssistantPass1", "ASSISTANT");
        receptionToken = login("rec.lab", "ReceptionPass1");
        assistantToken = login("ast.lab", "AssistantPass1");
        patientId = createPatient(receptionToken, "LabPatient");
        patient2Id = createPatient(receptionToken, "OtherPatient");
        assertFalse(licenceRepository.findByModuleCode(ModuleLicence.ModuleCode.DENTAL)
                .orElseThrow().isEnabled());
    }

    @Test
    @Order(2)
    void moduleDisabledBlocksLabWorks() throws Exception {
        mockMvc.perform(post("/api/dental/lab-works")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(workJson(patientId, "Lab A", "Crown 26")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
        mockMvc.perform(get("/api/dental/lab-works")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
        mockMvc.perform(get("/api/dental/patients/" + patientId + "/lab-works")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
        assertEquals(0, labWorkRepository.count());
    }

    @Test
    @Order(3)
    void roleGatesReadsForAllWritesForDesk() throws Exception {
        setDentalEnabled(true);
        // Assistant: reads OK (empty), writes refused.
        mockMvc.perform(get("/api/dental/lab-works")
                        .header("Authorization", "Bearer " + assistantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/dental/patients/" + patientId + "/lab-works")
                        .header("Authorization", "Bearer " + assistantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(post("/api/dental/lab-works")
                        .header("Authorization", "Bearer " + assistantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(workJson(patientId, "Lab A", "Crown 26")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("DOCTOR_OR_RECEPTION_ONLY"));
        // Unknown patient list -> 404.
        mockMvc.perform(get("/api/dental/patients/999999/lab-works")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("PATIENT_NOT_FOUND"));
        assertEquals(0, labWorkRepository.count());
    }

    @Test
    @Order(4)
    void createValidation() throws Exception {
        // Plan + stage fixtures for both patients (doctor, D2 endpoints).
        MvcResult p1 = mockMvc.perform(post("/api/dental/patients/" + patientId + "/plans")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Plan One\"}"))
                .andExpect(status().isCreated()).andReturn();
        plan1Id = mapper.readTree(p1.getResponse().getContentAsString()).get("id").asLong();
        MvcResult s1 = mockMvc.perform(post("/api/dental/plans/" + plan1Id + "/stages")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Crown stage\",\"priceDzd\":12000}"))
                .andExpect(status().isCreated()).andReturn();
        stage1Id = mapper.readTree(s1.getResponse().getContentAsString()).get("id").asLong();
        MvcResult p2 = mockMvc.perform(post("/api/dental/patients/" + patient2Id + "/plans")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Plan Two\"}"))
                .andExpect(status().isCreated()).andReturn();
        plan2Id = mapper.readTree(p2.getResponse().getContentAsString()).get("id").asLong();
        MvcResult s2 = mockMvc.perform(post("/api/dental/plans/" + plan2Id + "/stages")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Bridge stage\",\"priceDzd\":30000}"))
                .andExpect(status().isCreated()).andReturn();
        stage2Id = mapper.readTree(s2.getResponse().getContentAsString()).get("id").asLong();

        // Unknown patient -> 404.
        mockMvc.perform(post("/api/dental/lab-works")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(workJson(999999, "Lab A", "Crown")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("PATIENT_NOT_FOUND"));
        // Invalid FDI tooth -> 400.
        mockMvc.perform(post("/api/dental/lab-works")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":" + patientId + ",\"labName\":\"Lab A\","
                                + "\"workDescription\":\"Crown\",\"toothFdi\":99}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_TOOTH"));
        // Expected before sent -> 400.
        mockMvc.perform(post("/api/dental/lab-works")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":" + patientId + ",\"labName\":\"Lab A\","
                                + "\"workDescription\":\"Crown\",\"sentDate\":\"" + TODAY + "\","
                                + "\"expectedDate\":\"" + TODAY.minusDays(1) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_DATES"));
        // Plan of patient 2 attached to patient 1 -> 400.
        mockMvc.perform(post("/api/dental/lab-works")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":" + patientId + ",\"labName\":\"Lab A\","
                                + "\"workDescription\":\"Crown\",\"planId\":" + plan2Id + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("PATIENT_MISMATCH"));
        // Stage of patient 2 attached to patient 1 -> 400.
        mockMvc.perform(post("/api/dental/lab-works")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":" + patientId + ",\"labName\":\"Lab A\","
                                + "\"workDescription\":\"Crown\",\"stageId\":" + stage2Id + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("PATIENT_MISMATCH"));
        // Stage that does not belong to the given plan -> 400.
        mockMvc.perform(post("/api/dental/lab-works")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":" + patientId + ",\"labName\":\"Lab A\","
                                + "\"workDescription\":\"Crown\",\"planId\":" + plan1Id
                                + ",\"stageId\":" + stage2Id + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("PATIENT_MISMATCH"));
        assertEquals(0, labWorkRepository.count());
    }

    @Test
    @Order(5)
    void createHappyPathDerivedSent() throws Exception {
        // Reception registers a send: explicit dates, full link, tooth.
        MvcResult created = mockMvc.perform(post("/api/dental/lab-works")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":" + patientId + ",\"labName\":\"Lab A\","
                                + "\"workDescription\":\"Zircon crown\",\"toothFdi\":26,"
                                + "\"planId\":" + plan1Id + ",\"stageId\":" + stage1Id + ","
                                + "\"sentDate\":\"" + TODAY + "\",\"expectedDate\":\"" + TODAY.plusDays(5) + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SENT"))
                .andExpect(jsonPath("$.overdue").value(false))
                .andExpect(jsonPath("$.receivedDate").value((Object) null))
                .andExpect(jsonPath("$.patientName").value("LabPatient Test"))
                .andExpect(jsonPath("$.planId").value((int) plan1Id))
                .andExpect(jsonPath("$.stageId").value((int) stage1Id))
                .andReturn();
        workSentId = mapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        // Stage-only link: the plan is derived from the stage.
        MvcResult stageOnly = mockMvc.perform(post("/api/dental/lab-works")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":" + patientId + ",\"labName\":\"Lab B\","
                                + "\"workDescription\":\"Impression\",\"stageId\":" + stage1Id + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.planId").value((int) plan1Id))
                .andExpect(jsonPath("$.stageId").value((int) stage1Id))
                .andExpect(jsonPath("$.sentDate").value(TODAY.toString()))
                .andReturn();
        workStageOnlyId = mapper.readTree(stageOnly.getResponse().getContentAsString()).get("id").asLong();

        // The patient's own list carries both, newest first.
        mockMvc.perform(get("/api/dental/patients/" + patientId + "/lab-works")
                        .header("Authorization", "Bearer " + assistantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        assertEquals(2, labWorkRepository.count());
    }

    @Test
    @Order(6)
    void overdueDerivationAndFilters() throws Exception {
        // Sent 10 days ago, expected 3 days ago, never received -> OVERDUE.
        MvcResult created = mockMvc.perform(post("/api/dental/lab-works")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":" + patientId + ",\"labName\":\"Lab A\","
                                + "\"workDescription\":\"Denture\",\"sentDate\":\"" + TODAY.minusDays(10)
                                + "\",\"expectedDate\":\"" + TODAY.minusDays(3) + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SENT"))
                .andExpect(jsonPath("$.overdue").value(true))
                .andReturn();
        workOverdueId = mapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        // OVERDUE filter returns exactly the overdue work.
        mockMvc.perform(get("/api/dental/lab-works?status=OVERDUE")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value((int) workOverdueId))
                .andExpect(jsonPath("$[0].overdue").value(true));
        // SENT filter returns all three (nothing received yet).
        mockMvc.perform(get("/api/dental/lab-works?status=SENT")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
        // RECEIVED filter is empty for now.
        mockMvc.perform(get("/api/dental/lab-works?status=RECEIVED")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        // Lab substring filter is case-insensitive: "lab a" matches the two Lab A works.
        mockMvc.perform(get("/api/dental/lab-works?lab=lab a")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        // Patient filter.
        mockMvc.perform(get("/api/dental/lab-works?patientId=" + patient2Id)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @Order(7)
    void receiveFlow() throws Exception {
        // Receive the first work with the default date (today).
        mockMvc.perform(post("/api/dental/lab-works/" + workSentId + "/receive")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RECEIVED"))
                .andExpect(jsonPath("$.receivedDate").value(TODAY.toString()))
                .andExpect(jsonPath("$.overdue").value(false));
        // Second receive conflicts.
        mockMvc.perform(post("/api/dental/lab-works/" + workSentId + "/receive")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("ALREADY_RECEIVED"));
        // Receiving before the sent date is refused (stage-only work was sent today).
        mockMvc.perform(post("/api/dental/lab-works/" + workStageOnlyId + "/receive")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"receivedDate\":\"" + TODAY.minusDays(1) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_DATES"));
        // RECEIVED filter now returns exactly the received work.
        mockMvc.perform(get("/api/dental/lab-works?status=RECEIVED")
                        .header("Authorization", "Bearer " + assistantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value((int) workSentId));
    }

    @Test
    @Order(8)
    void editLockAndDeleteRules() throws Exception {
        // Edit a still-SENT work (the overdue one): lab + expected date move.
        mockMvc.perform(put("/api/dental/lab-works/" + workOverdueId)
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"labName\":\"Lab A Plus\",\"workDescription\":\"Denture\","
                                + "\"sentDate\":\"" + TODAY.minusDays(10) + "\","
                                + "\"expectedDate\":\"" + TODAY.plusDays(2) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.labName").value("Lab A Plus"))
                .andExpect(jsonPath("$.overdue").value(false));
        // A received work is locked history: no edits, no delete.
        mockMvc.perform(put("/api/dental/lab-works/" + workSentId)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"labName\":\"Other\",\"workDescription\":\"Zircon crown\","
                                + "\"sentDate\":\"" + TODAY + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("LAB_LOCKED"));
        mockMvc.perform(delete("/api/dental/lab-works/" + workSentId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("LAB_LOCKED"));
        // Delete is doctor-only.
        MvcResult extra = mockMvc.perform(post("/api/dental/lab-works")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(workJson(patientId, "Lab C", "Temporary")))
                .andExpect(status().isCreated()).andReturn();
        workDeleteId = mapper.readTree(extra.getResponse().getContentAsString()).get("id").asLong();
        mockMvc.perform(delete("/api/dental/lab-works/" + workDeleteId)
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("DOCTOR_ONLY"));
        // Doctor deletes the still-SENT work; it disappears from the lists.
        mockMvc.perform(delete("/api/dental/lab-works/" + workDeleteId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(true));
        mockMvc.perform(get("/api/dental/patients/" + patientId + "/lab-works")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
        // Unknown work -> 404 on write paths.
        mockMvc.perform(post("/api/dental/lab-works/999999/receive")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("LAB_WORK_NOT_FOUND"));
    }

    @Test
    @Order(9)
    void auditTrailAndFinalState() throws Exception {
        assertTrue(accessLogRepository.countByActionAndSuccess("LAB_CREATE", true) >= 4);
        assertTrue(accessLogRepository.countByActionAndSuccess("LAB_UPDATE", true) >= 1);
        assertTrue(accessLogRepository.countByActionAndSuccess("LAB_RECEIVE", true) >= 1);
        assertTrue(accessLogRepository.countByActionAndSuccess("LAB_DELETE", true) >= 1);
        // 4 created - 1 deleted = 3 rows remain.
        assertEquals(3, labWorkRepository.count());
    }
}
