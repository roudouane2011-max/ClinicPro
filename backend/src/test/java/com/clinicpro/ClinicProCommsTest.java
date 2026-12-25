package com.clinicpro;

import com.clinicpro.domain.MessageLog;
import com.clinicpro.domain.ModuleLicence;
import com.clinicpro.repo.AccessLogRepository;
import com.clinicpro.repo.MessageLogRepository;
import com.clinicpro.repo.ModuleLicenceRepository;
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
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 3, Item C2 — messaging core: comms settings (secrets masked,
 * write-only), the WhatsApp Cloud API + generic SMS senders, and the
 * message log. NO real network: the WhatsApp api-base property and the SMS
 * gateway URL both point at a local stub HTTP server in this JVM, which
 * captures the exact requests and answers canned Graph/SMS responses.
 *
 * The central security assertion runs through the whole suite: the fake
 * token «FAKE-TOKEN-abcdef-9876» and key «SMSKEY-xyz-5555» must NEVER
 * appear in any API response, log row, error summary, or audit target —
 * only in the Authorization header the stub receives.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:sqlite:${java.io.tmpdir}/clinicpro-comms-test.db",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "clinicpro.data-dir=${java.io.tmpdir}/clinicpro-comms-test-data"
})
class ClinicProCommsTest {

    private static final String TOKEN = "FAKE-TOKEN-abcdef-9876";
    private static final String SMS_KEY = "SMSKEY-xyz-5555";

    /* ---------- local stub for Meta Graph + the SMS gateway ---------- */

    private static HttpServer stub;
    private static final List<String> waBodies = new CopyOnWriteArrayList<>();
    private static final List<String> waAuths = new CopyOnWriteArrayList<>();
    private static final List<String> smsBodies = new CopyOnWriteArrayList<>();
    private static final List<String> smsAuths = new CopyOnWriteArrayList<>();
    private static volatile boolean waErrorMode = false;

    private static synchronized void startStub() throws IOException {
        if (stub != null) {
            return;
        }
        stub = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        stub.createContext("/wa", exchange -> {
            waBodies.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            waAuths.add(exchange.getRequestHeaders().getFirst("Authorization"));
            int code;
            String payload;
            if (waErrorMode) {
                code = 401;
                payload = "{\"error\":{\"message\":\"Invalid OAuth access token\","
                        + "\"type\":\"OAuthException\",\"code\":190}}";
            } else {
                code = 200;
                payload = "{\"messaging_product\":\"whatsapp\",\"messages\":[{\"id\":\"wamid.TEST123\"}]}";
            }
            byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(code, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        stub.createContext("/sms", exchange -> {
            smsBodies.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            smsAuths.add(exchange.getRequestHeaders().getFirst("Authorization"));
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

    private final ObjectMapper mapper = new ObjectMapper();

    private static String doctorToken;
    private static String receptionToken;
    private static String assistantToken;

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

    private MvcResult putSettings(String json) throws Exception {
        return mockMvc.perform(put("/api/comms/settings")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andReturn();
    }

    private MvcResult testSend(String channel, String phone) throws Exception {
        return mockMvc.perform(post("/api/comms/test")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channel\":\"" + channel + "\",\"phone\":\"" + phone + "\"}"))
                .andReturn();
    }

    /* ---------- tests ---------- */

    @Test
    @Order(1)
    void setupUsers() throws Exception {
        mockMvc.perform(post("/api/setup/first-doctor")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dr.comms\",\"password\":\"DoctorPass1\",\"fullName\":\"Dr Comms\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
        doctorToken = login("dr.comms", "DoctorPass1");
        createUser("rec.comms", "ReceptionPass1", "RECEPTION");
        createUser("ast.comms", "AssistantPass1", "ASSISTANT");
        receptionToken = login("rec.comms", "ReceptionPass1");
        assistantToken = login("ast.comms", "AssistantPass1");
    }

    @Test
    @Order(2)
    void moduleOff403Everywhere() throws Exception {
        mockMvc.perform(get("/api/comms/settings")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/comms/settings")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
        mockMvc.perform(post("/api/comms/test")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channel\":\"WHATSAPP\",\"phone\":\"0550123456\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
        mockMvc.perform(get("/api/comms/log")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
        assertEquals(0, messageLogRepository.count());
    }

    @Test
    @Order(3)
    void roleGates() throws Exception {
        setCommsEnabled(true);
        mockMvc.perform(get("/api/comms/settings")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("DOCTOR_ONLY"));
        mockMvc.perform(post("/api/comms/test")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channel\":\"SMS\",\"phone\":\"0550123456\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("DOCTOR_ONLY"));
        mockMvc.perform(get("/api/comms/log")
                        .header("Authorization", "Bearer " + assistantToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("DOCTOR_OR_RECEPTION_ONLY"));
        mockMvc.perform(get("/api/comms/log")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @Order(4)
    void settingsMaskingAndSecretLifecycle() throws Exception {
        MvcResult put = putSettings("{"
                + "\"waEnabled\":true,\"waPhoneNumberId\":\"15551234567\","
                + "\"waAccessToken\":\"" + TOKEN + "\","
                + "\"waTemplateConfirmation\":\"tpl_confirm\",\"waTemplateReminder\":\"tpl_remind\","
                + "\"waTemplateDelay\":\"tpl_delay\",\"waTemplateLang\":\"ar\","
                + "\"smsEnabled\":true,\"smsApiUrl\":\"" + smsUrl() + "\","
                + "\"smsApiKey\":\"" + SMS_KEY + "\",\"smsSenderId\":\"CLINIC\"}");
        String putBody = put.getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode dto = mapper.readTree(putBody);
        assertTrue(dto.get("waAccessTokenSet").asBoolean());
        assertEquals("9876", dto.get("waAccessTokenLast4").asText());
        assertTrue(dto.get("smsApiKeySet").asBoolean());
        assertEquals("5555", dto.get("smsApiKeyLast4").asText());
        assertEquals("tpl_confirm", dto.get("waTemplateConfirmation").asText());
        assertFalse(putBody.contains(TOKEN), "PUT response leaked the token");
        assertFalse(putBody.contains(SMS_KEY), "PUT response leaked the SMS key");

        MvcResult get = mockMvc.perform(get("/api/comms/settings")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        String getBody = get.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(getBody.contains(TOKEN), "GET response leaked the token");
        assertFalse(getBody.contains(SMS_KEY), "GET response leaked the SMS key");

        // Empty object: nothing changes. Empty secret: keeps the stored value.
        JsonNode afterEmpty = mapper.readTree(putSettings("{}")
                .getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertEquals("9876", afterEmpty.get("waAccessTokenLast4").asText());
        JsonNode afterBlank = mapper.readTree(putSettings("{\"waAccessToken\":\"\"}")
                .getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertEquals("9876", afterBlank.get("waAccessTokenLast4").asText());

        // A new value replaces; __CLEAR__ wipes.
        JsonNode replaced = mapper.readTree(putSettings("{\"waAccessToken\":\"NEWTOKEN-00001111\"}")
                .getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertEquals("1111", replaced.get("waAccessTokenLast4").asText());
        JsonNode cleared = mapper.readTree(putSettings("{\"waAccessToken\":\"__CLEAR__\"}")
                .getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertFalse(cleared.get("waAccessTokenSet").asBoolean());
        assertTrue(cleared.get("waAccessTokenLast4").isNull());

        // Restore the working token for the send tests.
        putSettings("{\"waAccessToken\":\"" + TOKEN + "\"}");

        // Audited — and no audit target may carry a secret.
        assertTrue(accessLogRepository.countByActionAndSuccess("COMMS_SETTINGS_UPDATE", true) >= 5);
        assertTrue(accessLogRepository.findAll().stream()
                .noneMatch(a -> a.getTarget() != null
                        && (a.getTarget().contains(TOKEN) || a.getTarget().contains(SMS_KEY))),
                "an audit target leaked a secret");
    }

    @Test
    @Order(5)
    void testSendWhatsAppDisabled() throws Exception {
        putSettings("{\"waEnabled\":false}");
        MvcResult res = testSend("WHATSAPP", "0550 12 34 56");
        assertEquals(200, res.getResponse().getStatus());
        JsonNode row = mapper.readTree(res.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertEquals("FAILED", row.get("status").asText());
        assertEquals("WA_DISABLED", row.get("errorSummary").asText());
        assertEquals("TEST", row.get("kind").asText());
        assertEquals("WHATSAPP", row.get("channel").asText());
        assertEquals("213550123456", row.get("recipientPhone").asText());
        putSettings("{\"waEnabled\":true}");
    }

    @Test
    @Order(6)
    void testSendWhatsAppNotConfigured() throws Exception {
        putSettings("{\"waTemplateConfirmation\":\"\"}");
        MvcResult res = testSend("WHATSAPP", "0550123456");
        JsonNode row = mapper.readTree(res.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertEquals("FAILED", row.get("status").asText());
        assertEquals("NOT_CONFIGURED", row.get("errorSummary").asText());
        putSettings("{\"waTemplateConfirmation\":\"tpl_confirm\"}");
    }

    @Test
    @Order(7)
    void testSendWhatsAppSuccessPayloadAndSecrecy() throws Exception {
        waErrorMode = false;
        waBodies.clear();
        waAuths.clear();
        MvcResult res = testSend("WHATSAPP", "0550123456");
        String body = res.getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode row = mapper.readTree(body);
        assertEquals("SENT", row.get("status").asText());
        assertEquals("wamid.TEST123", row.get("providerMessageId").asText());
        assertEquals("tpl_confirm", row.get("templateName").asText());
        assertFalse(body.contains(TOKEN), "test-send response leaked the token");

        // The stub received exactly one Graph call, token ONLY in the header.
        assertEquals(1, waBodies.size());
        assertEquals("Bearer " + TOKEN, waAuths.get(0));
        JsonNode payload = mapper.readTree(waBodies.get(0));
        assertEquals("whatsapp", payload.get("messaging_product").asText());
        assertEquals("213550123456", payload.get("to").asText());
        assertEquals("template", payload.get("type").asText());
        assertEquals("tpl_confirm", payload.get("template").get("name").asText());
        assertEquals("ar", payload.get("template").get("language").get("code").asText());
        JsonNode params = payload.get("template").get("components").get(0).get("parameters");
        assertEquals(4, params.size());
        assertEquals("مريض تجريبي", params.get(0).get("text").asText());
        assertEquals("ClinicPro", params.get(1).get("text").asText());
        assertTrue(params.get(2).get("text").asText().matches("\\d{2}/\\d{2}/\\d{4}"));
        assertEquals("09:30", params.get(3).get("text").asText());
        assertTrue(row.get("paramsSummary").asText().contains("09:30"));
    }

    @Test
    @Order(8)
    void testSendWhatsAppGraphError() throws Exception {
        waErrorMode = true;
        try {
            MvcResult res = testSend("WHATSAPP", "0550123456");
            String body = res.getResponse().getContentAsString(StandardCharsets.UTF_8);
            JsonNode row = mapper.readTree(body);
            assertEquals("FAILED", row.get("status").asText());
            assertTrue(row.get("errorSummary").asText().contains("190"),
                    "error summary must carry the Graph code: " + row.get("errorSummary").asText());
            assertTrue(row.get("errorSummary").asText().contains("Invalid OAuth"));
            assertFalse(body.contains(TOKEN), "error path leaked the token");
        } finally {
            waErrorMode = false;
        }
    }

    @Test
    @Order(9)
    void testSendSmsDisabledThenSuccess() throws Exception {
        putSettings("{\"smsEnabled\":false}");
        MvcResult off = testSend("SMS", "0550123456");
        JsonNode offRow = mapper.readTree(off.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertEquals("FAILED", offRow.get("status").asText());
        assertEquals("SMS_DISABLED", offRow.get("errorSummary").asText());

        putSettings("{\"smsEnabled\":true}");
        smsBodies.clear();
        smsAuths.clear();
        MvcResult res = testSend("SMS", "0550123456");
        String body = res.getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode row = mapper.readTree(body);
        assertEquals("SENT", row.get("status").asText());
        assertTrue(row.get("providerMessageId").isNull());
        assertFalse(body.contains(SMS_KEY), "SMS response leaked the key");

        assertEquals(1, smsBodies.size());
        assertEquals("Bearer " + SMS_KEY, smsAuths.get(0));
        JsonNode sms = mapper.readTree(smsBodies.get(0));
        assertEquals("213550123456", sms.get("to").asText());
        assertEquals("CLINIC", sms.get("from").asText());
        assertTrue(sms.get("text").asText().contains("رسالة تجريبية"));
        assertTrue(sms.get("text").asText().contains("ClinicPro"));
    }

    @Test
    @Order(10)
    void logFilters() throws Exception {
        seedRow(MessageLog.Channel.WHATSAPP, MessageLog.Kind.CONFIRMATION, MessageLog.Status.SENT);
        seedRow(MessageLog.Channel.SMS, MessageLog.Kind.REMINDER, MessageLog.Status.FAILED);
        seedRow(MessageLog.Channel.WHATSAPP, MessageLog.Kind.DELAY, MessageLog.Status.FAILED);

        MvcResult delay = mockMvc.perform(get("/api/comms/log?kind=DELAY")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode delayRows = mapper.readTree(delay.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertEquals(1, delayRows.size());
        assertEquals("DELAY", delayRows.get(0).get("kind").asText());

        MvcResult smsReminder = mockMvc.perform(get("/api/comms/log?channel=SMS&kind=REMINDER")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode srRows = mapper.readTree(smsReminder.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertEquals(1, srRows.size());
        assertEquals("FAILED", srRows.get(0).get("status").asText());

        MvcResult failed = mockMvc.perform(get("/api/comms/log?status=FAILED")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode failedRows = mapper.readTree(failed.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertTrue(failedRows.size() >= 4);
        failedRows.forEach(r -> assertEquals("FAILED", r.get("status").asText()));

        MvcResult limited = mockMvc.perform(get("/api/comms/log?limit=2")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(2, mapper.readTree(limited.getResponse()
                .getContentAsString(StandardCharsets.UTF_8)).size());
    }

    private void seedRow(MessageLog.Channel channel, MessageLog.Kind kind, MessageLog.Status status) {
        MessageLog row = new MessageLog();
        row.setChannel(channel);
        row.setKind(kind);
        row.setStatus(status);
        row.setRecipientPhone("213550123456");
        row.setParamsSummary("seed");
        row.setCreatedAt(LocalDateTime.now());
        if (status == MessageLog.Status.FAILED) {
            row.setErrorSummary("SEEDED");
        }
        messageLogRepository.save(row);
    }

    @Test
    @Order(11)
    void invalidPhoneAndChannelWriteNoRow() throws Exception {
        long before = messageLogRepository.count();
        mockMvc.perform(post("/api/comms/test")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channel\":\"WHATSAPP\",\"phone\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_PHONE"));
        mockMvc.perform(post("/api/comms/test")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channel\":\"PIGEON\",\"phone\":\"0550123456\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_CHANNEL"));
        assertEquals(before, messageLogRepository.count());
    }
}
