package com.clinicpro;

import com.clinicpro.repo.AccessLogRepository;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:sqlite:${java.io.tmpdir}/clinicpro-test.db",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class ClinicProAuthTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    AccessLogRepository accessLogRepository;

    private final ObjectMapper mapper = new ObjectMapper();

    private static String doctorToken;
    private static String receptionToken;

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode node = mapper.readTree(result.getResponse().getContentAsString());
        return node.get("token").asText();
    }

    @Test
    @Order(1)
    void setupStatusInitiallyRequired() throws Exception {
        mockMvc.perform(get("/api/setup/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.setupRequired").value(true));
    }

    @Test
    @Order(2)
    void setupCreatesDoctor() throws Exception {
        mockMvc.perform(post("/api/setup/first-doctor")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dr.test\",\"password\":\"DoctorPass1\",\"fullName\":\"Dr Test\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("DOCTOR"));
    }

    @Test
    @Order(3)
    void secondSetupAttemptRejected() throws Exception {
        mockMvc.perform(post("/api/setup/first-doctor")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dr.second\",\"password\":\"DoctorPass2\",\"fullName\":\"Dr Second\",\"language\":\"ar\"}"))
                .andExpect(status().isConflict());
        mockMvc.perform(get("/api/setup/status"))
                .andExpect(jsonPath("$.setupRequired").value(false));
    }

    @Test
    @Order(4)
    void unauthenticatedRequestsGet401() throws Exception {
        mockMvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/access-log")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/modules")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    @Order(5)
    void loginFailureIs401AndAudited() throws Exception {
        long before = accessLogRepository.countByActionAndSuccess("LOGIN", false);
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dr.test\",\"password\":\"WrongPassword\"}"))
                .andExpect(status().isUnauthorized());
        long after = accessLogRepository.countByActionAndSuccess("LOGIN", false);
        assertEquals(before + 1, after, "failed login must write an access_log row");
    }

    @Test
    @Order(6)
    void loginSuccessReturnsTokenAndMe() throws Exception {
        doctorToken = login("dr.test", "DoctorPass1");
        assertTrue(doctorToken != null && !doctorToken.isBlank());
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("dr.test"))
                .andExpect(jsonPath("$.role").value("DOCTOR"));
    }

    @Test
    @Order(7)
    void moduleFlagsSeededCorrectly() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/modules")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode modules = mapper.readTree(result.getResponse().getContentAsString());
        assertEquals(4, modules.size());
        for (JsonNode m : modules) {
            String code = m.get("moduleCode").asText();
            boolean enabled = m.get("enabled").asBoolean();
            if ("CORE".equals(code)) {
                assertTrue(enabled, "CORE must be enabled");
            } else {
                assertTrue(!enabled, code + " must be disabled by default");
            }
        }
    }

    @Test
    @Order(8)
    void doctorCanCreateReceptionUser() throws Exception {
        mockMvc.perform(post("/api/admin/users")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"rec.test\",\"password\":\"ReceptionPass1\",\"fullName\":\"Reception Test\",\"role\":\"RECEPTION\",\"language\":\"fr\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("RECEPTION"));
    }

    @Test
    @Order(9)
    void receptionIsForbiddenFromAdminEndpoints() throws Exception {
        receptionToken = login("rec.test", "ReceptionPass1");
        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/access-log")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden());
        // But any authenticated role may read module flags
        mockMvc.perform(get("/api/modules")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk());
        // And may not change them
        mockMvc.perform(patch("/api/modules/DENTAL")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":true}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @Order(10)
    void doctorCanReadUsersAndAccessLog() throws Exception {
        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        MvcResult result = mockMvc.perform(get("/api/admin/access-log")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode log = mapper.readTree(result.getResponse().getContentAsString());
        assertTrue(log.size() >= 3, "access log should contain setup + login entries, got " + log.size());
    }

    @Test
    @Order(11)
    void coreModuleCannotBeDisabled() throws Exception {
        mockMvc.perform(patch("/api/modules/CORE")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":false}"))
                .andExpect(status().isBadRequest());
    }
}
