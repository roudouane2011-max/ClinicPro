package com.clinicpro;

import com.clinicpro.domain.ModuleLicence;
import com.clinicpro.domain.Patient;
import com.clinicpro.domain.Visit;
import com.clinicpro.repo.AccessLogRepository;
import com.clinicpro.repo.ModuleLicenceRepository;
import com.clinicpro.repo.PatientRepository;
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
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 3, Item C1 — Booking & Comms activation + public booking page.
 *
 * The public surface is paranoid by design and the suite proves it: module
 * off or unknown slug -> the same generic 404 everywhere; the staff link
 * endpoints are module-gated then doctor-only; a booking attaches to the
 * existing patient of that phone (never overwriting the file) or creates
 * one; the honeypot stores nothing; the per-phone daily limit holds.
 * Each test sends its own X-Forwarded-For so the in-memory per-IP rate
 * limiter never couples the tests together.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:sqlite:${java.io.tmpdir}/clinicpro-booking-test.db",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "clinicpro.data-dir=${java.io.tmpdir}/clinicpro-booking-test-data"
})
class ClinicProBookingTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ModuleLicenceRepository licenceRepository;

    @Autowired
    PatientRepository patientRepository;

    @Autowired
    VisitRepository visitRepository;

    @Autowired
    AccessLogRepository accessLogRepository;

    private final ObjectMapper mapper = new ObjectMapper();

    private static String doctorToken;
    private static String receptionToken;
    private static String slug;
    private static long publicPatientId;
    private static long firstPublicVisitId;

    private void setBookingEnabled(boolean enabled) {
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

    private String bookJson(String name, String phone, String date, String time, String website) {
        return "{\"fullName\":\"" + name + "\",\"phone\":\"" + phone + "\",\"date\":\"" + date
                + "\",\"time\":\"" + time + "\""
                + (website != null ? ",\"website\":\"" + website + "\"" : "") + "}";
    }

    private MvcResult book(String slugValue, String ip, String json) throws Exception {
        return mockMvc.perform(post("/api/public/" + slugValue + "/book")
                        .header("X-Forwarded-For", ip)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andReturn();
    }

    @Test
    @Order(1)
    void setupUsers() throws Exception {
        mockMvc.perform(post("/api/setup/first-doctor")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dr.book\",\"password\":\"DoctorPass1\",\"fullName\":\"Dr Book\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
        doctorToken = login("dr.book", "DoctorPass1");
        mockMvc.perform(post("/api/admin/users")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"rec.book\",\"password\":\"ReceptionPass1\",\"fullName\":\"Rec Book\",\"role\":\"RECEPTION\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
        receptionToken = login("rec.book", "ReceptionPass1");
    }

    @Test
    @Order(2)
    void moduleOffPublic404AndStaff403() throws Exception {
        // The page must not even confirm the clinic exists.
        mockMvc.perform(get("/book/anything")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/public/anything/info")).andExpect(status().isNotFound());
        mockMvc.perform(post("/api/public/anything/book")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookJson("A B", "0555123456", LocalDate.now().plusDays(1).toString(), "10:00", null)))
                .andExpect(status().isNotFound());
        // Staff endpoints: module gate first (403 MODULE_DISABLED), auth before that.
        mockMvc.perform(get("/api/booking/link")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/booking/link")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
        mockMvc.perform(post("/api/booking/link/regenerate")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
    }

    @Test
    @Order(3)
    void regenerateCreatesSlugAuditsAndIsDoctorOnly() throws Exception {
        setBookingEnabled(true);
        MvcResult empty = mockMvc.perform(get("/api/booking/link")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode emptyJson = mapper.readTree(empty.getResponse().getContentAsString());
        assertEquals("", emptyJson.get("slug").asText());
        assertTrue(emptyJson.get("url").isNull());

        MvcResult regen = mockMvc.perform(post("/api/booking/link/regenerate")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode regenJson = mapper.readTree(regen.getResponse().getContentAsString());
        slug = regenJson.get("slug").asText();
        assertTrue(slug.length() >= 16, "slug must be at least 16 chars, was: " + slug);
        assertEquals("/book/" + slug, regenJson.get("url").asText());
        assertTrue(accessLogRepository.countByActionAndSuccess("BOOKING_LINK_REGENERATE", true) >= 1);

        mockMvc.perform(get("/api/booking/link")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("DOCTOR_ONLY"));
        mockMvc.perform(post("/api/booking/link/regenerate")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("DOCTOR_ONLY"));
    }

    @Test
    @Order(4)
    void pageAndInfoServedForValidSlugOnly() throws Exception {
        MvcResult page = mockMvc.perform(get("/book/" + slug))
                .andExpect(status().isOk())
                .andReturn();
        String html = page.getResponse().getContentAsString();
        assertTrue(html.contains("book-form"), "booking page shell must carry the form");
        assertTrue(html.contains("f-website"), "booking page must carry the honeypot field");

        mockMvc.perform(get("/book/unknown-slug-xyz")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/public/unknown-slug-xyz/info")).andExpect(status().isNotFound());

        MvcResult info = mockMvc.perform(get("/api/public/" + slug + "/info"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode infoJson = mapper.readTree(info.getResponse().getContentAsString());
        assertTrue(infoJson.has("clinicName") && infoJson.has("phone") && infoJson.has("hours"));
        assertEquals(LocalDate.now().toString(), infoJson.get("days").get(0).get("date").asText());
        assertEquals(LocalDate.now().plusDays(14).toString(),
                infoJson.get("days").get(infoJson.get("days").size() - 1).get("date").asText());
        assertTrue(infoJson.get("days").get(0).get("open").asBoolean());
    }

    @Test
    @Order(5)
    void regenerateInvalidatesOldSlugImmediately() throws Exception {
        String old = slug;
        MvcResult regen = mockMvc.perform(post("/api/booking/link/regenerate")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        slug = mapper.readTree(regen.getResponse().getContentAsString()).get("slug").asText();
        assertNotEquals(old, slug);
        mockMvc.perform(get("/book/" + old)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/public/" + old + "/info")).andExpect(status().isNotFound());
        mockMvc.perform(get("/book/" + slug)).andExpect(status().isOk());
    }

    @Test
    @Order(6)
    void bookHappyPathCreatesPatientAndPublicVisit() throws Exception {
        String tomorrow = LocalDate.now().plusDays(1).toString();
        MvcResult result = book(slug, "10.1.0.1",
                bookJson("سمير بن عيسى", "0555 12 34 56", tomorrow, "10:30", null));
        assertEquals(201, result.getResponse().getStatus(), result.getResponse().getContentAsString());
        JsonNode json = mapper.readTree(result.getResponse().getContentAsString());
        String ref = json.get("bookingRef").asText();
        assertTrue(ref.startsWith("CP-"), "bookingRef must be the human code, was: " + ref);
        firstPublicVisitId = Long.parseLong(ref.substring(3));
        assertEquals(tomorrow, json.get("date").asText());
        assertEquals("10:30", json.get("time").asText());

        Visit visit = visitRepository.findByIdWithPatient(firstPublicVisitId).orElseThrow();
        assertEquals(Visit.VisitStatus.BOOKED, visit.getStatus());
        assertEquals(Visit.VisitType.APPOINTMENT, visit.getType());
        assertEquals(Visit.BookingSource.PUBLIC, visit.getBookingSource());
        assertEquals(LocalTime.of(10, 30), visit.getAppointmentTime());
        assertNull(visit.getQueueNo(), "a booking never consumes a queue number");

        assertEquals(1, patientRepository.count());
        Patient patient = visit.getPatient();
        publicPatientId = patient.getId();
        // Name split on the FIRST space: first token = firstName, remainder = lastName.
        assertEquals("سمير", patient.getFirstName());
        assertEquals("بن عيسى", patient.getLastName());
        assertEquals("0555123456", patient.getPhone(), "phone stored in normalized local form");
        assertEquals(Patient.Coverage.NONE, patient.getCoverage());
    }

    @Test
    @Order(7)
    void secondBookingSamePhoneAttachesSamePatientWithoutOverwrite() throws Exception {
        String tomorrow = LocalDate.now().plusDays(1).toString();
        MvcResult result = book(slug, "10.1.0.2",
                bookJson("اسم مختلف تماما", "+213555123456", tomorrow, "11:00", null));
        assertEquals(201, result.getResponse().getStatus(), result.getResponse().getContentAsString());
        String ref = mapper.readTree(result.getResponse().getContentAsString()).get("bookingRef").asText();
        Visit visit = visitRepository.findByIdWithPatient(Long.parseLong(ref.substring(3))).orElseThrow();
        assertEquals(publicPatientId, visit.getPatient().getId(), "same phone must attach to the same patient");
        assertEquals(1, patientRepository.count(), "no second patient file may be created");
        Patient patient = patientRepository.findById(publicPatientId).orElseThrow();
        assertEquals("سمير", patient.getFirstName(), "the file's name is never overwritten by a booking");
        assertEquals("بن عيسى", patient.getLastName());
    }

    @Test
    @Order(8)
    void validationErrorsCarryTheirCodes() throws Exception {
        String ip = "10.1.0.3";
        String tomorrow = LocalDate.now().plusDays(1).toString();
        assertBookError(ip, bookJson("A B", "012345", tomorrow, "10:00", null), "INVALID_PHONE");
        assertBookError(ip, bookJson("A B", "0555123456",
                LocalDate.now().plusDays(15).toString(), "10:00", null), "INVALID_DATE");
        assertBookError(ip, bookJson("A B", "0555123456",
                LocalDate.now().minusDays(1).toString(), "10:00", null), "INVALID_DATE");
        assertBookError(ip, bookJson("A B", "0555123456", tomorrow, "", null), "INVALID_TIME");
        assertBookError(ip, bookJson("A B", "0555123456", tomorrow, "25:00", null), "INVALID_TIME");
        assertBookError(ip, bookJson("  ", "0555123456", tomorrow, "10:00", null), "INVALID_NAME");
    }

    private void assertBookError(String ip, String json, String code) throws Exception {
        MvcResult result = book(slug, ip, json);
        assertEquals(400, result.getResponse().getStatus(), result.getResponse().getContentAsString());
        assertEquals(code, mapper.readTree(result.getResponse().getContentAsString()).get("error").asText());
    }

    @Test
    @Order(9)
    void honeypotGetsFakeSuccessAndStoresNothing() throws Exception {
        long visitsBefore = visitRepository.count();
        long patientsBefore = patientRepository.count();
        MvcResult result = book(slug, "10.1.0.4", bookJson("Bot Spam", "0771234567",
                LocalDate.now().plusDays(1).toString(), "12:00", "http://spam.example"));
        assertEquals(201, result.getResponse().getStatus(), "the trap must look like a success");
        assertTrue(mapper.readTree(result.getResponse().getContentAsString())
                .get("bookingRef").asText().startsWith("CP-"));
        assertEquals(visitsBefore, visitRepository.count(), "honeypot must create no visit");
        assertEquals(patientsBefore, patientRepository.count(), "honeypot must create no patient");
    }

    @Test
    @Order(10)
    void dailyLimitIsThreeActivePublicBookingsPerPhonePerDay() throws Exception {
        String ip = "10.1.0.5";
        String day = LocalDate.now().plusDays(2).toString();
        for (String time : new String[]{"09:00", "09:30", "10:00"}) {
            MvcResult r = book(slug, ip, bookJson("ليلى حداد", "0661234567", day, time, null));
            assertEquals(201, r.getResponse().getStatus(), r.getResponse().getContentAsString());
        }
        MvcResult fourth = book(slug, ip, bookJson("ليلى حداد", "0661234567", day, "10:30", null));
        assertEquals(400, fourth.getResponse().getStatus());
        assertEquals("DAILY_LIMIT",
                mapper.readTree(fourth.getResponse().getContentAsString()).get("error").asText());
        // The limit is per DAY: the same phone books fine on another day.
        MvcResult otherDay = book(slug, ip, bookJson("ليلى حداد", "0661234567",
                LocalDate.now().plusDays(3).toString(), "10:30", null));
        assertEquals(201, otherDay.getResponse().getStatus());
    }

    @Test
    @Order(11)
    void deskBookingStaysDeskAndPublicBadgeDataFlows() throws Exception {
        String tomorrow = LocalDate.now().plusDays(1).toString();
        mockMvc.perform(post("/api/visits")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":" + publicPatientId + ",\"date\":\"" + tomorrow
                                + "\",\"time\":\"15:00\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookingSource").value("DESK"));

        MvcResult day = mockMvc.perform(get("/api/visits?date=" + tomorrow)
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode rows = mapper.readTree(day.getResponse().getContentAsString());
        boolean sawPublic = false;
        for (JsonNode row : rows) {
            if (row.get("id").asLong() == firstPublicVisitId) {
                assertEquals("PUBLIC", row.get("bookingSource").asText(),
                        "the agenda DTO must expose the source so the UI can badge it");
                sawPublic = true;
            }
        }
        assertTrue(sawPublic, "the public visit must appear in the staff day list");
    }

    @Test
    @Order(12)
    void disablingModuleHidesPageAgainAndSlugSurvives() throws Exception {
        setBookingEnabled(false);
        mockMvc.perform(get("/book/" + slug)).andExpect(status().isNotFound());
        MvcResult result = book(slug, "10.1.0.6", bookJson("A B", "0555123456",
                LocalDate.now().plusDays(1).toString(), "09:00", null));
        assertEquals(404, result.getResponse().getStatus());
        setBookingEnabled(true);
        mockMvc.perform(get("/book/" + slug)).andExpect(status().isOk());
    }
}
