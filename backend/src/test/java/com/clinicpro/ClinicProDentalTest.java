package com.clinicpro;

import com.clinicpro.domain.ModuleLicence;
import com.clinicpro.repo.AccessLogRepository;
import com.clinicpro.repo.ModuleLicenceRepository;
import com.clinicpro.repo.ToothStateHistoryRepository;
import com.clinicpro.repo.ToothStateRepository;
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
 * Phase 2, Item D1 — dental module: licence gating + FDI tooth chart.
 * The DENTAL flag is toggled through the repository (the local licence
 * mirror), exactly like the smoke does through the modules endpoint.
 * Isolated test DB, so the Phase 1 suites are untouched.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:sqlite:${java.io.tmpdir}/clinicpro-dental-test.db",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "clinicpro.data-dir=${java.io.tmpdir}/clinicpro-dental-test-data"
})
class ClinicProDentalTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ModuleLicenceRepository licenceRepository;

    @Autowired
    ToothStateRepository stateRepository;

    @Autowired
    ToothStateHistoryRepository historyRepository;

    @Autowired
    AccessLogRepository accessLogRepository;

    private final ObjectMapper mapper = new ObjectMapper();

    private static String doctorToken;
    private static String receptionToken;
    private static String assistantToken;
    private static long patientId;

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
                                + "\",\"fullName\":\"" + username + "\",\"role\":\"" + role + "\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    @Order(1)
    void setupUsersAndPatient() throws Exception {
        mockMvc.perform(post("/api/setup/first-doctor")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dr.dent\",\"password\":\"DoctorPass1\",\"fullName\":\"Dr Dent\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
        doctorToken = login("dr.dent", "DoctorPass1");
        createUser("rec.dent", "ReceptionPass1", "RECEPTION");
        createUser("ast.dent", "AssistantPass1", "ASSISTANT");
        receptionToken = login("rec.dent", "ReceptionPass1");
        assistantToken = login("ast.dent", "AssistantPass1");

        MvcResult result = mockMvc.perform(post("/api/patients")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lastName\":\"DentalPatient\",\"firstName\":\"Test\",\"sex\":\"M\","
                                + "\"phone\":\"0655555555\",\"coverage\":\"CNAS\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        patientId = mapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
        // Shipped default: DENTAL disabled
        assertFalse(licenceRepository.findByModuleCode(ModuleLicence.ModuleCode.DENTAL)
                .orElseThrow().isEnabled());
    }

    @Test
    @Order(2)
    void moduleDisabledBlocksEveryoneIncludingDoctor() throws Exception {
        // Doctor: 403 MODULE_DISABLED on read AND write
        mockMvc.perform(get("/api/dental/patients/" + patientId + "/chart")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
        mockMvc.perform(put("/api/dental/patients/" + patientId + "/teeth/11")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"condition\":\"CARIES\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
        // The module gate runs BEFORE the role gate: reception also gets MODULE_DISABLED
        mockMvc.perform(get("/api/dental/patients/" + patientId + "/chart")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
        // Unauthenticated -> 401 (security chain, before the controller)
        mockMvc.perform(get("/api/dental/patients/" + patientId + "/chart"))
                .andExpect(status().isUnauthorized());
        assertEquals(0, stateRepository.count());
    }

    @Test
    @Order(3)
    void enabledModuleDoctorGetsEmptyAdultChart() throws Exception {
        setDentalEnabled(true);
        mockMvc.perform(get("/api/dental/patients/" + patientId + "/chart")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.patientId").value((int) patientId))
                .andExpect(jsonPath("$.dentition").value("ADULT"))
                .andExpect(jsonPath("$.states.length()").value(0));
        // Unknown patient -> 404
        mockMvc.perform(get("/api/dental/patients/999999/chart")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @Order(4)
    void receptionAndAssistantGetDoctorOnly403() throws Exception {
        for (String token : new String[]{receptionToken, assistantToken}) {
            mockMvc.perform(get("/api/dental/patients/" + patientId + "/chart")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error").value("DOCTOR_ONLY"));
            mockMvc.perform(put("/api/dental/patients/" + patientId + "/teeth/11")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"condition\":\"CARIES\"}"))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/dental/patients/" + patientId + "/history")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
            mockMvc.perform(delete("/api/dental/patients/" + patientId + "/teeth/11")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }
        assertEquals(0, stateRepository.count());
    }

    @Test
    @Order(5)
    void profileChildAndToothWritesWithHistory() throws Exception {
        // Profile: switch to CHILD (created -> 201)
        mockMvc.perform(put("/api/dental/patients/" + patientId + "/profile")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dentition\":\"CHILD\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dentition").value("CHILD"));
        // Invalid dentition -> 400
        mockMvc.perform(put("/api/dental/patients/" + patientId + "/profile")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dentition\":\"MIXED\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_DENTITION"));

        // First write on tooth 51 -> 201, history row with old = null
        mockMvc.perform(put("/api/dental/patients/" + patientId + "/teeth/51")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"condition\":\"CARIES\",\"note\":\"face occlusale\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.toothFdi").value(51))
                .andExpect(jsonPath("$.condition").value("CARIES"))
                .andExpect(jsonPath("$.note").value("face occlusale"));
        mockMvc.perform(put("/api/dental/patients/" + patientId + "/teeth/61")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"condition\":\"FILLED\"}"))
                .andExpect(status().isCreated());

        // Adult tooth on a CHILD profile -> 400; invalid condition -> 400
        mockMvc.perform(put("/api/dental/patients/" + patientId + "/teeth/11")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"condition\":\"CARIES\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_TOOTH_FOR_DENTITION"));
        mockMvc.perform(put("/api/dental/patients/" + patientId + "/teeth/52")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"condition\":\"BROKEN\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_CONDITION"));

        // Chart shows both child teeth
        mockMvc.perform(get("/api/dental/patients/" + patientId + "/chart")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dentition").value("CHILD"))
                .andExpect(jsonPath("$.states.length()").value(2));

        // Second write on 51 -> 200 update; history captures CARIES -> FILLED
        mockMvc.perform(put("/api/dental/patients/" + patientId + "/teeth/51")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"condition\":\"FILLED\",\"note\":\"composite\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.condition").value("FILLED"));
        assertEquals(2, stateRepository.countByPatientId(patientId));
        assertEquals(3, historyRepository.countByPatientId(patientId));

        MvcResult hist = mockMvc.perform(get("/api/dental/patients/" + patientId + "/history?tooth=51")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode rows = mapper.readTree(hist.getResponse().getContentAsString());
        assertEquals(2, rows.size());
        // Newest first: the update row, then the creation row
        assertEquals("CARIES", rows.get(0).get("oldCondition").asText());
        assertEquals("FILLED", rows.get(0).get("newCondition").asText());
        assertTrue(rows.get(1).get("oldCondition").isNull());
        assertEquals("CARIES", rows.get(1).get("newCondition").asText());
    }

    @Test
    @Order(6)
    void dentitionSwitchKeepsOtherDentitionStates() throws Exception {
        // Switch to ADULT: the chart filters child states OUT, but they stay stored
        mockMvc.perform(put("/api/dental/patients/" + patientId + "/profile")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dentition\":\"ADULT\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/dental/patients/" + patientId + "/chart")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dentition").value("ADULT"))
                .andExpect(jsonPath("$.states.length()").value(0));
        assertEquals(2, stateRepository.countByPatientId(patientId));

        // Adult write works now; child tooth is refused
        mockMvc.perform(put("/api/dental/patients/" + patientId + "/teeth/11")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"condition\":\"HEALTHY\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(put("/api/dental/patients/" + patientId + "/teeth/51")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"condition\":\"CARIES\"}"))
                .andExpect(status().isBadRequest());

        // Back to CHILD: the two child states are visible again
        mockMvc.perform(put("/api/dental/patients/" + patientId + "/profile")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dentition\":\"CHILD\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/dental/patients/" + patientId + "/chart")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.states.length()").value(2));
        assertEquals(3, stateRepository.countByPatientId(patientId));
    }

    @Test
    @Order(7)
    void deleteClearsCurrentStateAndAppendsHistory() throws Exception {
        mockMvc.perform(delete("/api/dental/patients/" + patientId + "/teeth/51")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cleared").value(true));
        // Current state gone; the adult 11 + child 61 rows remain
        assertTrue(stateRepository.findByPatientIdAndToothFdi(patientId, 51).isEmpty());
        assertEquals(2, stateRepository.countByPatientId(patientId));
        mockMvc.perform(get("/api/dental/patients/" + patientId + "/chart")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.states.length()").value(1))
                .andExpect(jsonPath("$.states[0].toothFdi").value(61));

        // History for tooth 51: newest row is the CLEARED entry (newCondition null)
        MvcResult hist = mockMvc.perform(get("/api/dental/patients/" + patientId + "/history?tooth=51")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode rows = mapper.readTree(hist.getResponse().getContentAsString());
        assertEquals(3, rows.size());
        assertEquals("FILLED", rows.get(0).get("oldCondition").asText());
        assertTrue(rows.get(0).get("newCondition").isNull(), "CLEARED is newCondition == null");

        // Deleting again -> 404
        mockMvc.perform(delete("/api/dental/patients/" + patientId + "/teeth/51")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isNotFound());

        // Full history is newest-first across teeth: first row is the 51 clear
        MvcResult all = mockMvc.perform(get("/api/dental/patients/" + patientId + "/history")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode allRows = mapper.readTree(all.getResponse().getContentAsString());
        assertEquals(51, allRows.get(0).get("toothFdi").asInt());
        assertTrue(allRows.size() >= 5);

        // Writes were audited
        assertTrue(accessLogRepository.countByActionAndSuccess("DENTAL_CHART_UPDATE", true) >= 5);
    }

    @Test
    @Order(8)
    void disablingModuleBlocksAgain() throws Exception {
        setDentalEnabled(false);
        mockMvc.perform(get("/api/dental/patients/" + patientId + "/chart")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
        setDentalEnabled(true);
        mockMvc.perform(get("/api/dental/patients/" + patientId + "/chart")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk());
    }
}
