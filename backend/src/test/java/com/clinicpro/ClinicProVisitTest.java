package com.clinicpro;

import com.clinicpro.domain.Visit;
import com.clinicpro.repo.AccessLogRepository;
import com.clinicpro.repo.VisitRepository;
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

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Item 3 — agenda + waiting-room queue in ONE flow.
 * Isolated test DB (separate file + create-drop) so Items 1–2 suites are untouched.
 *
 * Scenario (all on today's date, ONE shared queue sequence):
 *   P1 walk-in -> queue 1 ; P3 walk-in -> queue 2 ; P2 appointment check-in -> queue 3.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:sqlite:${java.io.tmpdir}/clinicpro-visit-test.db",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class ClinicProVisitTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    VisitRepository visitRepository;

    @Autowired
    AccessLogRepository accessLogRepository;

    private final ObjectMapper mapper = new ObjectMapper();

    private static String doctorToken;
    private static String receptionToken;
    private static long patient1Id;
    private static long patient2Id;
    private static long patient3Id;
    private static long appointmentId;  // P2, BOOKED -> check-in (queue 3) -> NO_SHOW
    private static long walkIn1Id;      // P1, queue 1, WAITING -> IN_CONSULT -> DONE
    private static long walkIn2Id;      // P3, queue 2, stays WAITING

    private static final String TODAY = LocalDate.now().toString();

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private long createPatient(String token, String lastName, String phone) throws Exception {
        String body = "{\"lastName\":\"" + lastName + "\",\"firstName\":\"Test\",\"sex\":\"M\","
                + "\"phone\":\"" + phone + "\",\"coverage\":\"NONE\"}";
        MvcResult result = mockMvc.perform(post("/api/patients")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private JsonNode dayList(String token) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/visits").param("date", TODAY)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        return mapper.readTree(result.getResponse().getContentAsString());
    }

    private int indexOf(JsonNode list, long visitId) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).get("id").asLong() == visitId) return i;
        }
        return -1;
    }

    @Test
    @Order(1)
    void setupDoctorReceptionAndPatients() throws Exception {
        mockMvc.perform(post("/api/setup/first-doctor")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dr.vis\",\"password\":\"DoctorPass1\",\"fullName\":\"Dr Visit\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
        doctorToken = login("dr.vis", "DoctorPass1");
        mockMvc.perform(post("/api/admin/users")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"rec.vis\",\"password\":\"ReceptionPass1\",\"fullName\":\"Reception Visit\",\"role\":\"RECEPTION\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
        receptionToken = login("rec.vis", "ReceptionPass1");
        patient1Id = createPatient(receptionToken, "WalkinOne", "0500000001");
        patient2Id = createPatient(receptionToken, "BookedTwo", "0500000002");
        patient3Id = createPatient(receptionToken, "WalkinThree", "0500000003");
    }

    @Test
    @Order(2)
    void unauthenticatedVisitRequestsGet401() throws Exception {
        mockMvc.perform(get("/api/visits").param("date", TODAY)).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/visits")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":1,\"date\":\"" + TODAY + "\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/visits/walk-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":1}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/visits/1/check-in")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/visits/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DONE\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Order(3)
    void bookAppointmentStartsBookedWithoutQueueNo() throws Exception {
        String body = "{\"patientId\":" + patient2Id + ",\"date\":\"" + TODAY + "\","
                + "\"time\":\"10:30\",\"reason\":\"Controle\"}";
        MvcResult result = mockMvc.perform(post("/api/visits")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("BOOKED"))
                .andExpect(jsonPath("$.type").value("APPOINTMENT"))
                .andExpect(jsonPath("$.patientId").value((int) patient2Id))
                .andReturn();
        JsonNode node = mapper.readTree(result.getResponse().getContentAsString());
        assertTrue(node.get("queueNo") == null || node.get("queueNo").isNull(),
                "booking must NOT consume a queue number");
        appointmentId = node.get("id").asLong();
    }

    @Test
    @Order(4)
    void walkInsTakeQueueNumbers1And2() throws Exception {
        MvcResult r1 = mockMvc.perform(post("/api/visits/walk-in")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":" + patient1Id + ",\"reason\":\"Douleur\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("WAITING"))
                .andExpect(jsonPath("$.type").value("WALK_IN"))
                .andExpect(jsonPath("$.queueNo").value(1))
                .andReturn();
        walkIn1Id = mapper.readTree(r1.getResponse().getContentAsString()).get("id").asLong();

        MvcResult r2 = mockMvc.perform(post("/api/visits/walk-in")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":" + patient3Id + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.queueNo").value(2))
                .andReturn();
        walkIn2Id = mapper.readTree(r2.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    @Order(5)
    void checkInOfAppointmentTakesQueueNo3() throws Exception {
        // THE single-flow proof: the appointment joins the SAME per-day sequence
        // as the walk-ins (1, 2 already handed out) and takes number 3.
        mockMvc.perform(post("/api/visits/" + appointmentId + "/check-in")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WAITING"))
                .andExpect(jsonPath("$.queueNo").value(3));
        // Checking in twice is an invalid transition
        mockMvc.perform(post("/api/visits/" + appointmentId + "/check-in")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    @Order(6)
    void receptionCannotStartConsultation() throws Exception {
        mockMvc.perform(post("/api/visits/" + walkIn1Id + "/status")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_CONSULT\"}"))
                .andExpect(status().isForbidden());
        // Visit is still WAITING
        JsonNode list = dayList(doctorToken);
        int idx = indexOf(list, walkIn1Id);
        assertTrue(idx >= 0);
        assertEquals("WAITING", list.get(idx).get("status").asText());
    }

    @Test
    @Order(7)
    void doctorRunsWaitingToInConsultToDone() throws Exception {
        long auditBefore = accessLogRepository.countByActionAndSuccess("VISIT_STATUS", true);
        mockMvc.perform(post("/api/visits/" + walkIn1Id + "/status")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_CONSULT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_CONSULT"));
        mockMvc.perform(post("/api/visits/" + walkIn1Id + "/status")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DONE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"));
        long auditAfter = accessLogRepository.countByActionAndSuccess("VISIT_STATUS", true);
        assertTrue(auditAfter >= auditBefore + 2, "status changes must be audited (VISIT_STATUS)");
    }

    @Test
    @Order(8)
    void invalidTransitionsGet400() throws Exception {
        // DONE -> WAITING (WAITING is only reachable via check-in anyway)
        mockMvc.perform(post("/api/visits/" + walkIn1Id + "/status")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"WAITING\"}"))
                .andExpect(status().isBadRequest());
        // DONE -> NO_SHOW
        mockMvc.perform(post("/api/visits/" + walkIn1Id + "/status")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"NO_SHOW\"}"))
                .andExpect(status().isBadRequest());
        // WAITING -> DONE skipping the consultation
        mockMvc.perform(post("/api/visits/" + walkIn2Id + "/status")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DONE\"}"))
                .andExpect(status().isBadRequest());
        // Unknown status string
        mockMvc.perform(post("/api/visits/" + walkIn2Id + "/status")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"FLYING\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @Order(9)
    void receptionMarksNoShowAndRepoCountsIt() throws Exception {
        // The checked-in appointment (queue 3, WAITING) is marked absent by reception.
        mockMvc.perform(post("/api/visits/" + appointmentId + "/status")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"NO_SHOW\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NO_SHOW"));
        // Counted by the repository query Item 7's absence report will use
        assertEquals(1, visitRepository.countByVisitDateAndStatus(
                LocalDate.now(), Visit.VisitStatus.NO_SHOW));
        // Status filter endpoint agrees
        mockMvc.perform(get("/api/visits").param("date", TODAY).param("status", "NO_SHOW")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value((int) appointmentId));
    }

    @Test
    @Order(10)
    void dayListOrdersWaitingByQueueBeforeBooked() throws Exception {
        // A fresh BOOKED appointment for today (stays un-arrived)
        long p4 = createPatient(receptionToken, "BookedFour", "0500000004");
        MvcResult booked = mockMvc.perform(post("/api/visits")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":" + p4 + ",\"date\":\"" + TODAY + "\",\"time\":\"09:00\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long bookedId = mapper.readTree(booked.getResponse().getContentAsString()).get("id").asLong();

        JsonNode list = dayList(receptionToken);
        List<Long> ids = new ArrayList<>();
        list.forEach(n -> ids.add(n.get("id").asLong()));
        // The remaining WAITING visit (queue 2) must come before any BOOKED row,
        // and finished rows (DONE queue 1, NO_SHOW queue 3) come after BOOKED.
        assertTrue(indexOf(list, walkIn2Id) >= 0 && indexOf(list, bookedId) >= 0);
        assertTrue(indexOf(list, walkIn2Id) < indexOf(list, bookedId),
                "waiting flow (by queue_no) must precede booked appointments");
        assertTrue(indexOf(list, bookedId) < indexOf(list, walkIn1Id),
                "finished rows come last");
        assertTrue(indexOf(list, bookedId) < indexOf(list, appointmentId),
                "finished rows come last");
        // Rows carry public patient fields only — never any secret-notes key
        String raw = mapper.writeValueAsString(list);
        assertFalse(raw.contains("secretNotes"), "visit rows must never carry secretNotes");
        JsonNode waiting = list.get(indexOf(list, walkIn2Id));
        assertEquals(2, waiting.get("queueNo").asInt());
        assertEquals("WalkinThree Test", waiting.get("patientName").asText());
    }

    @Test
    @Order(11)
    void bookingForSoftDeletedPatientFails() throws Exception {
        long p5 = createPatient(receptionToken, "DeletedFive", "0500000005");
        mockMvc.perform(delete("/api/patients/" + p5)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/visits")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":" + p5 + ",\"date\":\"" + TODAY + "\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/visits/walk-in")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":" + p5 + "}"))
                .andExpect(status().isNotFound());
        // And a patient that does not exist at all
        mockMvc.perform(post("/api/visits")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":999999,\"date\":\"" + TODAY + "\"}"))
                .andExpect(status().isNotFound());
    }
}
