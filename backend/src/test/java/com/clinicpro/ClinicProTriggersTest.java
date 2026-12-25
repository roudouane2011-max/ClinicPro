package com.clinicpro;

import com.clinicpro.comms.ReminderService;
import com.clinicpro.domain.MessageLog;
import com.clinicpro.domain.ModuleLicence;
import com.clinicpro.domain.Patient;
import com.clinicpro.domain.Visit;
import com.clinicpro.repo.AccessLogRepository;
import com.clinicpro.repo.MessageLogRepository;
import com.clinicpro.repo.ModuleLicenceRepository;
import com.clinicpro.repo.PatientRepository;
import com.clinicpro.repo.VisitRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 3, Item C3 — messaging triggers: the fallback chain (WhatsApp
 * first, SMS fallback, one NO_CHANNEL_CONFIGURED trace when neither can
 * be attempted), the automatic public-booking confirmation (which must
 * NEVER fail the booking), the manual desk confirmation, the day-before
 * reminder job (driven through runOnce — no waiting for the cron), the
 * delay blast with its 60-minute dedupe, and the log resend.
 *
 * Same stub discipline as C2: the Graph API and the SMS gateway are a
 * local stub server; the fake secrets must never appear in any row.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:sqlite:${java.io.tmpdir}/clinicpro-triggers-test.db",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "clinicpro.data-dir=${java.io.tmpdir}/clinicpro-triggers-test-data"
})
class ClinicProTriggersTest {

    private static final String TOKEN = "FAKE-TOKEN-abcdef-9876";
    private static final String SMS_KEY = "SMSKEY-xyz-5555";

    /* ---------- local stub for Meta Graph + the SMS gateway ---------- */

    private static HttpServer stub;
    private static final List<String> waBodies = new CopyOnWriteArrayList<>();
    private static final List<String> smsBodies = new CopyOnWriteArrayList<>();
    private static volatile boolean waErrorMode = false;

    private static synchronized void startStub() throws IOException {
        if (stub != null) {
            return;
        }
        stub = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        stub.createContext("/wa", exchange -> {
            waBodies.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            int code;
            String payload;
            if (waErrorMode) {
                code = 401;
                payload = "{\"error\":{\"message\":\"Invalid OAuth access token\","
                        + "\"type\":\"OAuthException\",\"code\":190}}";
            } else {
                code = 200;
                payload = "{\"messaging_product\":\"whatsapp\",\"messages\":[{\"id\":\"wamid.TRIG1\"}]}";
            }
            byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(code, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        stub.createContext("/sms", exchange -> {
            smsBodies.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] bytes = "{}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        stub.start();
    }

    @DynamicPropertySource
    static void stubProperties(DynamicPropertyRegistry registry) throws IOException {
        startStub();
        registry.add("clinicpro.wa.api-base",
                () -> "http://127.0.0.1:" + stub.getAddress().getPort() + "/wa");
    }

    @AfterAll
    static void stopStub() {
        if (stub != null) {
            stub.stop(0);
            stub = null;
        }
    }

    private static String smsUrl() {
        return "http://127.0.0.1:" + stub.getAddress().getPort() + "/sms";
    }

    /* ---------- fixtures ---------- */

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ModuleLicenceRepository licenceRepository;

    @Autowired
    MessageLogRepository messageLogRepository;

    @Autowired
    AccessLogRepository accessLogRepository;

    @Autowired
    PatientRepository patientRepository;

    @Autowired
    VisitRepository visitRepository;

    @Autowired
    ReminderService reminderService;

    private final ObjectMapper mapper = new ObjectMapper();

    private static String doctorToken;
    private static String receptionToken;
    private static String assistantToken;
    private static String slug;
    private static long noChannelVisitId;
    private static long noChannelRowId;

    private void setCommsEnabled(boolean enabled) {
        ModuleLicence licence = licenceRepository
                .findByModuleCode(ModuleLicence.ModuleCode.BOOKING_COMMS).orElseThrow();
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

    private void putSettings(String json) throws Exception {
        mockMvc.perform(put("/api/comms/settings")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk());
    }

    /** Full working channel config against the stub (toggles per arguments). */
    private void configureChannels(boolean waOn, boolean smsOn) throws Exception {
        putSettings("{"
                + "\"waEnabled\":" + waOn + ",\"waPhoneNumberId\":\"15551234567\","
                + "\"waAccessToken\":\"" + TOKEN + "\","
                + "\"waTemplateConfirmation\":\"tpl_confirm\",\"waTemplateReminder\":\"tpl_remind\","
                + "\"waTemplateDelay\":\"tpl_delay\",\"waTemplateLang\":\"ar\","
                + "\"smsEnabled\":" + smsOn + ",\"smsApiUrl\":\"" + smsUrl() + "\","
                + "\"smsApiKey\":\"" + SMS_KEY + "\",\"smsSenderId\":\"CLINIC\"}");
    }

    private MvcResult publicBook(String ip, String name, String phone, String date, String time) throws Exception {
        return mockMvc.perform(post("/api/public/" + slug + "/book")
                        .header("X-Forwarded-For", ip)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"" + name + "\",\"phone\":\"" + phone
                                + "\",\"date\":\"" + date + "\",\"time\":\"" + time + "\"}"))
                .andReturn();
    }

    private long createPatient(String lastName, String firstName, String phone) throws Exception {
        MvcResult created = mockMvc.perform(post("/api/patients")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lastName\":\"" + lastName + "\",\"firstName\":\"" + firstName
                                + "\",\"sex\":\"F\",\"birthDate\":\"1990-05-01\",\"phone\":\"" + phone
                                + "\",\"coverage\":\"NONE\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return mapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();
    }

    private long deskAppointment(long patientId, LocalDate date, String time) throws Exception {
        MvcResult created = mockMvc.perform(post("/api/visits")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":" + patientId + ",\"date\":\"" + date
                                + "\",\"time\":\"" + time + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return mapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();
    }

    /** Direct fixture (bypasses the API where the API forbids the shape).
     *  A "phoneless" patient is seeded with a BLANK phone: the column is
     *  NOT NULL and the desk form requires a number, so blank is the only
     *  phoneless state the data can hold — and exactly what the services'
     *  blank checks guard against. */
    private Visit seedVisit(Long patientId, LocalDate date, Visit.VisitType type,
                            Visit.VisitStatus status, LocalTime time) {
        Visit v = new Visit();
        v.setPatient(patientRepository.findById(patientId).orElseThrow());
        v.setVisitDate(date);
        v.setAppointmentTime(time);
        v.setType(type);
        v.setStatus(status);
        return visitRepository.save(v);
    }

    private Patient seedPatient(String lastName, String firstName, String phone) {
        Patient p = new Patient();
        p.setLastName(lastName);
        p.setFirstName(firstName);
        p.setPhone(phone);
        p.setCoverage(Patient.Coverage.NONE);
        p.setFileNo(patientRepository.findMaxFileNo() + 1);
        return patientRepository.save(p);
    }

    private List<MessageLog> rowsForVisit(long visitId, MessageLog.Kind kind) {
        return messageLogRepository.findAll().stream()
                .filter(m -> m.getVisit() != null && m.getVisit().getId() == visitId
                        && (kind == null || m.getKind() == kind))
                .toList();
    }

    /* ---------- tests ---------- */

    @Test
    @Order(1)
    void setupUsersModuleAndSlug() throws Exception {
        mockMvc.perform(post("/api/setup/first-doctor")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dr.trig\",\"password\":\"DoctorPass1\",\"fullName\":\"Dr Trig\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
        doctorToken = login("dr.trig", "DoctorPass1");
        createUser("rec.trig", "ReceptionPass1", "RECEPTION");
        createUser("ast.trig", "AssistantPass1", "ASSISTANT");
        receptionToken = login("rec.trig", "ReceptionPass1");
        assistantToken = login("ast.trig", "AssistantPass1");
        setCommsEnabled(true);
        MvcResult regen = mockMvc.perform(post("/api/booking/link/regenerate")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        String url = mapper.readTree(regen.getResponse().getContentAsString()).get("url").asText();
        slug = url.substring("/book/".length());
        assertFalse(slug.isBlank());
    }

    @Test
    @Order(2)
    void moduleOffGatesTriggersAndJobInert() throws Exception {
        setCommsEnabled(false);
        try {
            mockMvc.perform(post("/api/comms/visits/1/confirm")
                            .header("Authorization", "Bearer " + doctorToken))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
            mockMvc.perform(post("/api/comms/delay")
                            .header("Authorization", "Bearer " + doctorToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"minutes\":30}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
            mockMvc.perform(post("/api/comms/log/1/resend")
                            .header("Authorization", "Bearer " + doctorToken))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
            assertEquals(0, reminderService.runOnce());
            assertEquals(0, messageLogRepository.count());
        } finally {
            setCommsEnabled(true);
        }
    }

    @Test
    @Order(3)
    void publicBookingConfirmationSent() throws Exception {
        configureChannels(true, false);
        waErrorMode = false;
        waBodies.clear();
        // +5 days: inside the booking window, outside the reminder job's tomorrow.
        String day = LocalDate.now().plusDays(5).toString();
        MvcResult res = publicBook("10.3.0.1", "Amina Benali", "0550112233", day, "10:00");
        assertEquals(201, res.getResponse().getStatus());
        JsonNode body = mapper.readTree(res.getResponse().getContentAsString());
        long visitId = Long.parseLong(body.get("bookingRef").asText().substring("CP-".length()));

        List<MessageLog> rows = rowsForVisit(visitId, MessageLog.Kind.CONFIRMATION);
        assertEquals(1, rows.size());
        MessageLog row = rows.get(0);
        assertEquals(MessageLog.Channel.WHATSAPP, row.getChannel());
        assertEquals(MessageLog.Status.SENT, row.getStatus());
        assertEquals("wamid.TRIG1", row.getProviderMessageId());
        assertNotNull(row.getPatient());
        assertTrue(row.getParamsSummary().contains("10:00"));
        assertEquals(1, waBodies.size());
    }

    @Test
    @Order(4)
    void publicBookingFallsBackToSmsWhenWhatsAppFails() throws Exception {
        configureChannels(true, true);
        waErrorMode = true;
        smsBodies.clear();
        try {
            String day = LocalDate.now().plusDays(5).toString();
            MvcResult res = publicBook("10.3.0.2", "Karim Haddad", "0661223344", day, "11:30");
            assertEquals(201, res.getResponse().getStatus());
            long visitId = Long.parseLong(mapper.readTree(res.getResponse().getContentAsString())
                    .get("bookingRef").asText().substring("CP-".length()));

            List<MessageLog> rows = rowsForVisit(visitId, MessageLog.Kind.CONFIRMATION);
            assertEquals(2, rows.size());
            MessageLog wa = rows.stream().filter(r -> r.getChannel() == MessageLog.Channel.WHATSAPP)
                    .findFirst().orElseThrow();
            MessageLog sms = rows.stream().filter(r -> r.getChannel() == MessageLog.Channel.SMS)
                    .findFirst().orElseThrow();
            assertEquals(MessageLog.Status.FAILED, wa.getStatus());
            assertTrue(wa.getErrorSummary().contains("190"));
            assertEquals(MessageLog.Status.SENT, sms.getStatus());
            assertEquals(1, smsBodies.size());
            JsonNode smsPayload = mapper.readTree(smsBodies.get(0));
            assertTrue(smsPayload.get("text").asText().contains("تم تأكيد موعدك"),
                    "SMS fallback must carry the C2 confirmation text");
        } finally {
            waErrorMode = false;
        }
    }

    @Test
    @Order(5)
    void publicBookingWithNoChannelConfiguredStillBooks() throws Exception {
        configureChannels(false, false);
        String day = LocalDate.now().plusDays(5).toString();
        MvcResult res = publicBook("10.3.0.3", "Sara Mansouri", "0770334455", day, "09:00");
        assertEquals(201, res.getResponse().getStatus(),
                "the booking must succeed even with no channel configured");
        noChannelVisitId = Long.parseLong(mapper.readTree(res.getResponse().getContentAsString())
                .get("bookingRef").asText().substring("CP-".length()));
        List<MessageLog> rows = rowsForVisit(noChannelVisitId, MessageLog.Kind.CONFIRMATION);
        assertEquals(1, rows.size(), "exactly one trace row");
        assertEquals(MessageLog.Channel.WHATSAPP, rows.get(0).getChannel());
        assertEquals(MessageLog.Status.FAILED, rows.get(0).getStatus());
        assertEquals("NO_CHANNEL_CONFIGURED", rows.get(0).getErrorSummary());
        noChannelRowId = rows.get(0).getId();
    }

    @Test
    @Order(6)
    void manualConfirmDeskRules() throws Exception {
        configureChannels(true, true);
        waErrorMode = false;
        long patientId = createPatient("DeskConfirm", "Lina", "0611223344");
        long visitId = deskAppointment(patientId, LocalDate.now().plusDays(3), "14:00");

        MvcResult res = mockMvc.perform(post("/api/comms/visits/" + visitId + "/confirm")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode rows = mapper.readTree(res.getResponse().getContentAsString());
        assertEquals(1, rows.size());
        assertEquals("CONFIRMATION", rows.get(0).get("kind").asText());
        assertEquals("SENT", rows.get(0).get("status").asText());
        assertEquals(visitId, rows.get(0).get("visitId").asLong());

        // Assistant may not confirm.
        mockMvc.perform(post("/api/comms/visits/" + visitId + "/confirm")
                        .header("Authorization", "Bearer " + assistantToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("DOCTOR_OR_RECEPTION_ONLY"));

        // Unknown visit -> 404.
        mockMvc.perform(post("/api/comms/visits/999999/confirm")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("VISIT_NOT_FOUND"));

        // A walk-in is not an appointment.
        MvcResult walk = mockMvc.perform(post("/api/visits/walk-in")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":" + patientId + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        long walkInId = mapper.readTree(walk.getResponse().getContentAsString()).get("id").asLong();
        mockMvc.perform(post("/api/comms/visits/" + walkInId + "/confirm")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("NOT_AN_APPOINTMENT"));
        // Retire the walk-in so the delay test's today-math stays exact.
        mockMvc.perform(post("/api/visits/" + walkInId + "/status")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"NO_SHOW\"}"))
                .andExpect(status().isOk());

        // Once checked in, the appointment is no longer confirmable.
        mockMvc.perform(post("/api/visits/" + visitId + "/check-in")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/comms/visits/" + visitId + "/confirm")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VISIT_NOT_BOOKABLE_STATE"));
    }

    @Test
    @Order(7)
    void reminderRemindsTomorrowOnce() throws Exception {
        configureChannels(true, false);
        waErrorMode = false;
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        Patient withPhone = seedPatient("Remind", "One", "0550998877");
        Patient noPhone = seedPatient("Remind", "NoPhone", "");
        Visit target = seedVisit(withPhone.getId(), tomorrow,
                Visit.VisitType.APPOINTMENT, Visit.VisitStatus.BOOKED, LocalTime.of(9, 0));
        Visit todayFixture = seedVisit(withPhone.getId(), LocalDate.now(),
                Visit.VisitType.APPOINTMENT, Visit.VisitStatus.BOOKED, LocalTime.of(9, 0));
        Visit yesterdayFixture = seedVisit(withPhone.getId(), LocalDate.now().minusDays(1),
                Visit.VisitType.APPOINTMENT, Visit.VisitStatus.BOOKED, LocalTime.of(9, 0));
        Visit noPhoneFixture = seedVisit(noPhone.getId(), tomorrow,
                Visit.VisitType.APPOINTMENT, Visit.VisitStatus.BOOKED, LocalTime.of(10, 0));
        Visit doneFixture = seedVisit(withPhone.getId(), tomorrow,
                Visit.VisitType.APPOINTMENT, Visit.VisitStatus.DONE, LocalTime.of(11, 0));

        assertEquals(1, reminderService.runOnce());
        List<MessageLog> rows = rowsForVisit(target.getId(), MessageLog.Kind.REMINDER);
        assertEquals(1, rows.size());
        assertEquals(MessageLog.Status.SENT, rows.get(0).getStatus());
        assertEquals(MessageLog.Channel.WHATSAPP, rows.get(0).getChannel());

        // Second pass: the SENT reminder dedupes — nothing new, for anyone.
        long total = messageLogRepository.count();
        assertEquals(0, reminderService.runOnce());
        assertEquals(total, messageLogRepository.count());

        // The non-target fixtures have no log rows; remove them so the
        // delay test's today-math sees only its own fixtures.
        visitRepository.deleteAllById(List.of(todayFixture.getId(), yesterdayFixture.getId(),
                noPhoneFixture.getId(), doneFixture.getId()));
    }

    @Test
    @Order(8)
    void reminderRetriesFailuresUpToThreeAttempts() throws Exception {
        configureChannels(true, false);
        Patient p = seedPatient("Remind", "Retry", "0550889900");
        Visit v = seedVisit(p.getId(), LocalDate.now().plusDays(1),
                Visit.VisitType.APPOINTMENT, Visit.VisitStatus.BOOKED, LocalTime.of(12, 0));
        waErrorMode = true;
        try {
            assertEquals(1, reminderService.runOnce());
            assertEquals(1, reminderService.runOnce());
            assertEquals(1, reminderService.runOnce());
            assertEquals(0, reminderService.runOnce(), "cap of 3 attempts reached");
        } finally {
            waErrorMode = false;
        }
        List<MessageLog> rows = rowsForVisit(v.getId(), MessageLog.Kind.REMINDER);
        assertEquals(3, rows.size());
        rows.forEach(r -> assertEquals(MessageLog.Status.FAILED, r.getStatus()));
        // Even with WhatsApp healthy again, the cap holds.
        assertEquals(0, reminderService.runOnce());
        assertEquals(3, rowsForVisit(v.getId(), MessageLog.Kind.REMINDER).size());
    }

    @Test
    @Order(9)
    void delayBlastCountsAndDedupe() throws Exception {
        configureChannels(true, false);
        waErrorMode = false;
        LocalDate today = LocalDate.now();
        Patient d1 = seedPatient("Delay", "Waiting", "0550776655");
        Patient d2 = seedPatient("Delay", "Booked", "0660776655");
        Patient d3 = seedPatient("Delay", "NoPhone", "");
        Patient d4 = seedPatient("Delay", "Done", "0770776655");
        seedVisit(d1.getId(), today, Visit.VisitType.WALK_IN, Visit.VisitStatus.WAITING, null);
        seedVisit(d2.getId(), today, Visit.VisitType.APPOINTMENT, Visit.VisitStatus.BOOKED, LocalTime.of(15, 0));
        seedVisit(d3.getId(), today, Visit.VisitType.WALK_IN, Visit.VisitStatus.WAITING, null);
        seedVisit(d4.getId(), today, Visit.VisitType.APPOINTMENT, Visit.VisitStatus.DONE, LocalTime.of(8, 0));

        MvcResult first = mockMvc.perform(post("/api/comms/delay")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"minutes\":30}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode counts = mapper.readTree(first.getResponse().getContentAsString());
        assertEquals(2, counts.get("targeted").asInt());
        assertEquals(2, counts.get("sent").asInt());
        assertEquals(0, counts.get("failed").asInt());
        assertEquals(1, counts.get("skipped").asInt());
        List<MessageLog> delayRows = messageLogRepository.findAll().stream()
                .filter(m -> m.getKind() == MessageLog.Kind.DELAY).toList();
        assertEquals(2, delayRows.size());
        delayRows.forEach(r -> assertTrue(r.getParamsSummary().contains("حوالي 30 دقيقة")));

        // Within the hour everyone is deduped (or phoneless): nothing new.
        MvcResult second = mockMvc.perform(post("/api/comms/delay")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"minutes\":45}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode counts2 = mapper.readTree(second.getResponse().getContentAsString());
        assertEquals(0, counts2.get("targeted").asInt());
        assertEquals(0, counts2.get("sent").asInt());
        assertEquals(0, counts2.get("failed").asInt());
        assertEquals(3, counts2.get("skipped").asInt());
        assertEquals(2, messageLogRepository.findAll().stream()
                .filter(m -> m.getKind() == MessageLog.Kind.DELAY).count());

        // Validation + role gates.
        mockMvc.perform(post("/api/comms/delay")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"minutes\":3}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_DELAY"));
        mockMvc.perform(post("/api/comms/delay")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"minutes\":300}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_DELAY"));
        mockMvc.perform(post("/api/comms/delay")
                        .header("Authorization", "Bearer " + assistantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"minutes\":30}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("DOCTOR_OR_RECEPTION_ONLY"));
        assertTrue(accessLogRepository.countByActionAndSuccess("DELAY_NOTIFY", true) >= 2);
    }

    @Test
    @Order(10)
    void resendRules() throws Exception {
        configureChannels(true, true);
        waErrorMode = false;

        // The NO_CHANNEL_CONFIGURED confirmation from Order 5 resends on
        // the same channel + kind and now succeeds; the original is frozen.
        MvcResult res = mockMvc.perform(post("/api/comms/log/" + noChannelRowId + "/resend")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode newRow = mapper.readTree(res.getResponse().getContentAsString());
        assertNotEquals(noChannelRowId, newRow.get("id").asLong());
        assertEquals("WHATSAPP", newRow.get("channel").asText());
        assertEquals("CONFIRMATION", newRow.get("kind").asText());
        assertEquals("SENT", newRow.get("status").asText());
        assertEquals(noChannelVisitId, newRow.get("visitId").asLong());
        MessageLog original = messageLogRepository.findById(noChannelRowId).orElseThrow();
        assertEquals(MessageLog.Status.FAILED, original.getStatus());
        assertEquals("NO_CHANNEL_CONFIGURED", original.getErrorSummary());

        // A SENT row cannot be resent; an unknown id 404s; assistant 403s.
        long sentRowId = newRow.get("id").asLong();
        mockMvc.perform(post("/api/comms/log/" + sentRowId + "/resend")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("NOT_FAILED"));
        mockMvc.perform(post("/api/comms/log/999999/resend")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("LOG_NOT_FOUND"));
        mockMvc.perform(post("/api/comms/log/" + noChannelRowId + "/resend")
                        .header("Authorization", "Bearer " + assistantToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("DOCTOR_OR_RECEPTION_ONLY"));

        // A failed DELAY row resends with its STORED delay text (45, not 30).
        Visit anyVisit = visitRepository.findById(noChannelVisitId).orElseThrow();
        MessageLog delaySeed = new MessageLog();
        delaySeed.setPatient(anyVisit.getPatient());
        delaySeed.setVisit(anyVisit);
        delaySeed.setChannel(MessageLog.Channel.SMS);
        delaySeed.setKind(MessageLog.Kind.DELAY);
        delaySeed.setRecipientPhone("213550112233");
        delaySeed.setParamsSummary("Benali Amina | ClinicPro | حوالي 45 دقيقة");
        delaySeed.setStatus(MessageLog.Status.FAILED);
        delaySeed.setErrorSummary("SEEDED");
        delaySeed.setCreatedAt(LocalDateTime.now());
        delaySeed = messageLogRepository.save(delaySeed);
        smsBodies.clear();
        MvcResult delayRes = mockMvc.perform(post("/api/comms/log/" + delaySeed.getId() + "/resend")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode delayRow = mapper.readTree(delayRes.getResponse().getContentAsString());
        assertEquals("SMS", delayRow.get("channel").asText());
        assertEquals("DELAY", delayRow.get("kind").asText());
        assertEquals("SENT", delayRow.get("status").asText());
        assertEquals(1, smsBodies.size());
        String smsText = mapper.readTree(smsBodies.get(0)).get("text").asText();
        assertTrue(smsText.contains("حوالي 45 دقيقة"), "stored delay text must be reused: " + smsText);
        assertTrue(smsText.contains("نعتذر عن التأخير"));

        // A failed TEST row resends as a fresh TEST to the same phone.
        MessageLog testSeed = new MessageLog();
        testSeed.setChannel(MessageLog.Channel.WHATSAPP);
        testSeed.setKind(MessageLog.Kind.TEST);
        testSeed.setRecipientPhone("213550123456");
        testSeed.setParamsSummary("seed");
        testSeed.setStatus(MessageLog.Status.FAILED);
        testSeed.setErrorSummary("SEEDED");
        testSeed.setCreatedAt(LocalDateTime.now());
        testSeed = messageLogRepository.save(testSeed);
        MvcResult testRes = mockMvc.perform(post("/api/comms/log/" + testSeed.getId() + "/resend")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode testRow = mapper.readTree(testRes.getResponse().getContentAsString());
        assertEquals("TEST", testRow.get("kind").asText());
        assertEquals("SENT", testRow.get("status").asText());
        assertEquals("213550123456", testRow.get("recipientPhone").asText());
    }

    @Test
    @Order(11)
    void secretsNeverReachTheLog() {
        assertTrue(messageLogRepository.findAll().stream().allMatch(m ->
                        (m.getErrorSummary() == null || !m.getErrorSummary().contains(TOKEN))
                                && (m.getErrorSummary() == null || !m.getErrorSummary().contains(SMS_KEY))
                                && (m.getParamsSummary() == null || !m.getParamsSummary().contains(TOKEN))
                                && (m.getParamsSummary() == null || !m.getParamsSummary().contains(SMS_KEY))),
                "a secret reached the message log");
    }
}
