package com.clinicpro;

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
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Item 5b — the owner-approved luxury prescription template + per-clinic
 * uploaded logo. Isolated test DB + data dir, so the other suites are
 * untouched. Binding owner rules proven here: every clinic datum on the
 * printed sheet comes from clinic_settings, the logo is an uploaded image
 * (never a built-in graphic), and the word he removed appears NOWHERE in
 * the rendered luxury HTML.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:sqlite:${java.io.tmpdir}/clinicpro-luxe-test.db",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "clinicpro.data-dir=${java.io.tmpdir}/clinicpro-luxe-test-data"
})
class ClinicProLuxeTest {

    @Autowired
    MockMvc mockMvc;

    private final ObjectMapper mapper = new ObjectMapper();

    private static String doctorToken;
    private static String receptionToken;
    private static long prescriptionId;

    private static final String CLINIC_NAME = "عيادة النور";
    private static final String HOURS = "الأحد – الخميس : 08:00 – 16:00";

    /** A real 1x1 PNG (transparent pixel), the smallest honest logo upload. */
    private static final byte[] PNG_BYTES = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==");

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private String printHtml(String query, String token) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/prescriptions/" + prescriptionId + "/print" + query)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        return result.getResponse().getContentAsString();
    }

    @Test
    @Order(1)
    void setupDoctorAndReception() throws Exception {
        mockMvc.perform(post("/api/setup/first-doctor")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dr.luxe\",\"password\":\"DoctorPass1\",\"fullName\":\"Dr Luxe\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
        doctorToken = login("dr.luxe", "DoctorPass1");
        mockMvc.perform(post("/api/admin/users")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"rec.luxe\",\"password\":\"ReceptionPass1\",\"fullName\":\"Rec Luxe\",\"role\":\"RECEPTION\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
        receptionToken = login("rec.luxe", "ReceptionPass1");
    }

    @Test
    @Order(2)
    void templateSettingDefaultsClassicAndPersistsLuxe() throws Exception {
        // Fresh clinic: the template choice defaults to CLASSIC
        mockMvc.perform(get("/api/admin/settings")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.prescriptionTemplate").value("CLASSIC"))
                .andExpect(jsonPath("$.clinicLogo").value(""));

        // Doctor writes the full identity + hours + LUXE; all readable back
        String body = "{\"clinicName\":\"" + CLINIC_NAME + "\",\"doctorName\":\"Dr Luxe Test\","
                + "\"specialty\":\"طب عام\",\"phone\":\"0551111111\",\"address\":\"El Golea, Ghardaia\","
                + "\"clinicHours\":\"" + HOURS + "\",\"prescriptionTemplate\":\"LUXE\"}";
        mockMvc.perform(put("/api/admin/settings")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.prescriptionTemplate").value("LUXE"))
                .andExpect(jsonPath("$.clinicHours").value(HOURS))
                .andExpect(jsonPath("$.clinicName").value(CLINIC_NAME));
        mockMvc.perform(get("/api/admin/settings")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.prescriptionTemplate").value("LUXE"));

        // A value outside CLASSIC|LUXE is a 400 and changes nothing
        mockMvc.perform(put("/api/admin/settings")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prescriptionTemplate\":\"GOLD\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/admin/settings")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(jsonPath("$.prescriptionTemplate").value("LUXE"));

        // Reception cannot touch settings at all
        mockMvc.perform(put("/api/admin/settings")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    @Order(3)
    void buildPrescriptionFlow() throws Exception {
        MvcResult drug = mockMvc.perform(post("/api/drugs")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dci\":\"paracetamol\",\"brandName\":\"Doliprane\",\"form\":\"comprime\",\"dosage\":\"1000 mg\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long drugId = mapper.readTree(drug.getResponse().getContentAsString()).get("id").asLong();

        MvcResult patient = mockMvc.perform(post("/api/patients")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lastName\":\"LuxePatient\",\"firstName\":\"Test\",\"sex\":\"M\",\"birthDate\":\"1990-05-17\",\"phone\":\"0622222222\",\"coverage\":\"CNAS\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long patientId = mapper.readTree(patient.getResponse().getContentAsString()).get("id").asLong();

        MvcResult walk = mockMvc.perform(post("/api/visits/walk-in")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":" + patientId + ",\"reason\":\"Controle\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long visitId = mapper.readTree(walk.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/visits/" + visitId + "/status")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_CONSULT\"}"))
                .andExpect(status().isOk());

        MvcResult sheet = mockMvc.perform(post("/api/visits/" + visitId + "/consultation")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"complaint\":\"Douleur\",\"diagnosis\":\"Test\",\"plan\":\"Traitement\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long consultationId = mapper.readTree(sheet.getResponse().getContentAsString()).get("id").asLong();

        String rx = "{\"items\":["
                + "{\"drugId\":" + drugId + ",\"dosage\":\"1000 mg\",\"frequency\":\"1 comprime x3 par jour\",\"duration\":\"5 jours\",\"quantity\":\"1 boite\",\"instructions\":\"Apres les repas\"},"
                + "{\"freeText\":\"Vitamine D3 1000 UI\",\"frequency\":\"1 par jour\",\"duration\":\"1 mois\",\"quantity\":\"1 flacon\"}]}";
        MvcResult created = mockMvc.perform(post("/api/consultations/" + consultationId + "/prescriptions")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(rx))
                .andExpect(status().isCreated())
                .andReturn();
        prescriptionId = mapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();
        assertTrue(prescriptionId > 0);
    }

    @Test
    @Order(4)
    void luxeIsTheSettingDefaultAndTplParamOverrides() throws Exception {
        // Setting is LUXE (Order 2): a plain print renders the luxury sheet
        String luxe = printHtml("?size=A5", doctorToken);
        assertTrue(luxe.contains("class=\"frame\""), "luxury frame marker");
        assertTrue(luxe.contains("gold-rule"), "gold rule marker");
        assertTrue(luxe.contains(CLINIC_NAME), "clinic name from settings");
        assertTrue(luxe.contains(HOURS), "clinic hours from settings in the footer");
        assertTrue(luxe.contains("ختم العيادة"), "seal text built from settings");
        assertTrue(luxe.contains("وصفة طبية") && luxe.contains("Ordonnance"), "bilingual title");
        assertTrue(luxe.contains("PARACETAMOL"), "item snapshot rendered");
        assertFalse(luxe.toLowerCase().contains("vip"),
                "the removed word must appear NOWHERE in the luxury HTML");
        // No logo uploaded yet: NO logo image block at all (never a built-in graphic)
        assertFalse(luxe.contains("<img"), "no logo <img> without an uploaded logo");

        // ?tpl=CLASSIC overrides the LUXE setting for this one print
        String classic = printHtml("?size=A5&tpl=CLASSIC", doctorToken);
        assertTrue(classic.contains("patient-box"), "classic template marker");
        assertFalse(classic.contains("class=\"frame\""), "classic has no luxury frame");

        // Switch the setting to CLASSIC: plain print follows the setting...
        mockMvc.perform(put("/api/admin/settings")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prescriptionTemplate\":\"CLASSIC\"}"))
                .andExpect(status().isOk());
        String classicBySetting = printHtml("?size=A5", doctorToken);
        assertTrue(classicBySetting.contains("patient-box"));
        assertFalse(classicBySetting.contains("class=\"frame\""));

        // ...and ?tpl=LUXE overrides it back for a single print
        String luxeByParam = printHtml("?size=A4&tpl=LUXE", doctorToken);
        assertTrue(luxeByParam.contains("class=\"frame\""));
        assertTrue(luxeByParam.contains("size: A4"), "page size still follows ?size=");
        assertFalse(luxeByParam.toLowerCase().contains("vip"));

        // Restore LUXE as the clinic's chosen template for the logo tests
        mockMvc.perform(put("/api/admin/settings")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prescriptionTemplate\":\"LUXE\"}"))
                .andExpect(status().isOk());
    }

    @Test
    @Order(5)
    void logoUploadServeAndPrintEmbedding() throws Exception {
        MockMultipartFile png = new MockMultipartFile("file", "logo.png", "image/png", PNG_BYTES);

        // Reception may not upload (doctor-only admin) -> 403
        mockMvc.perform(multipart("/api/admin/settings/logo").file(png)
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden());

        // No logo yet: the public-to-staff endpoint 404s
        mockMvc.perform(get("/api/branding/logo")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isNotFound());

        // Doctor uploads -> 200, settings now carry the stored path
        mockMvc.perform(multipart("/api/admin/settings/logo").file(png)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clinicLogo").value("branding/logo.png"));

        // The endpoint serves the identical bytes with the image content type,
        // to any authenticated role; unauthenticated is 401.
        MvcResult served = mockMvc.perform(get("/api/branding/logo")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals("image/png", served.getResponse().getContentType());
        assertArrayEquals(PNG_BYTES, served.getResponse().getContentAsByteArray());
        mockMvc.perform(get("/api/branding/logo")).andExpect(status().isUnauthorized());

        // The luxury print now embeds the uploaded logo image
        String luxe = printHtml("?size=A5", doctorToken);
        assertTrue(luxe.contains("<img"), "logo image present after upload");
        assertTrue(luxe.contains("data:image/png;base64,"), "logo embedded from the stored file");
        assertTrue(luxe.contains(Base64.getEncoder().encodeToString(PNG_BYTES)),
                "the embedded bytes are the uploaded logo");
        assertFalse(luxe.toLowerCase().contains("vip"));
    }

    @Test
    @Order(6)
    void logoValidationAndDelete() throws Exception {
        // A non-image upload is a 400
        MockMultipartFile exe = new MockMultipartFile("file", "evil.exe",
                "application/octet-stream", "MZ".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/admin/settings/logo").file(exe)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isBadRequest());

        // Over the 2 MB ceiling is a 400 even with an image content type
        MockMultipartFile big = new MockMultipartFile("file", "big.png", "image/png",
                new byte[2 * 1024 * 1024 + 1]);
        mockMvc.perform(multipart("/api/admin/settings/logo").file(big)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isBadRequest());

        // Reception cannot delete either
        mockMvc.perform(delete("/api/admin/settings/logo")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden());

        // Doctor deletes: setting cleared, endpoint 404s, print loses the image
        mockMvc.perform(delete("/api/admin/settings/logo")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clinicLogo").value(""));
        mockMvc.perform(get("/api/branding/logo")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isNotFound());
        String luxe = printHtml("?size=A5", doctorToken);
        assertFalse(luxe.contains("<img"), "logo block gone after delete");
        assertFalse(luxe.toLowerCase().contains("vip"));
    }
}
