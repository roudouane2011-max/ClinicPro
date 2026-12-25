package com.clinicpro;

import com.clinicpro.repo.AccessLogRepository;
import com.clinicpro.repo.DrugCatalogRepository;
import com.clinicpro.repo.PrescriptionItemRepository;
import com.clinicpro.repo.PrescriptionRepository;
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

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Item 5 — drug catalog + prescriptions + bilingual print + re-prescribe.
 * Isolated test DB, so Items 1–4 suites are untouched. The heart of the
 * suite: prescriptions are doctor-only medical content, item identity is a
 * SNAPSHOT (later catalog edits never rewrite a written prescription), and
 * every print is counted.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:sqlite:${java.io.tmpdir}/clinicpro-rx-test.db",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "clinicpro.data-dir=${java.io.tmpdir}/clinicpro-rx-test-data"
})
class ClinicProPrescriptionTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    DrugCatalogRepository drugRepository;

    @Autowired
    PrescriptionRepository prescriptionRepository;

    @Autowired
    PrescriptionItemRepository itemRepository;

    @Autowired
    AccessLogRepository accessLogRepository;

    private final ObjectMapper mapper = new ObjectMapper();

    private static String doctorToken;
    private static String receptionToken;
    private static long drugId;
    private static long patientId;
    private static long patient2Id;
    private static long consultationId;   // patient 1, visit 1
    private static long consultation2Id;  // patient 1, visit 2 (duplicate target)
    private static long consultation3Id;  // patient 2 (wrong-patient target)
    private static long prescriptionId;

    private static final String CLINIC_NAME = "Clinique Smoke Test";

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
                + "\"birthDate\":\"1990-05-17\",\"phone\":\"" + phone + "\",\"coverage\":\"CNAS\"}";
        MvcResult result = mockMvc.perform(post("/api/patients")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    /** Walks a patient in, starts the consultation, saves the sheet; returns the consultation id. */
    private long consultationFor(String patientIdValue) throws Exception {
        MvcResult walk = mockMvc.perform(post("/api/visits/walk-in")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":" + patientIdValue + ",\"reason\":\"Controle\"}"))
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
        return mapper.readTree(sheet.getResponse().getContentAsString()).get("id").asLong();
    }

    private String drugJson(String dci, String brand) {
        return "{\"dci\":\"" + dci + "\",\"brandName\":\"" + brand + "\",\"form\":\"comprime\","
                + "\"dosage\":\"1000 mg\",\"defaultInstructions\":\"Apres les repas\"}";
    }

    @Test
    @Order(1)
    void setupDoctorAndReception() throws Exception {
        mockMvc.perform(post("/api/setup/first-doctor")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dr.rx\",\"password\":\"DoctorPass1\",\"fullName\":\"Dr Rx\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
        doctorToken = login("dr.rx", "DoctorPass1");
        mockMvc.perform(post("/api/admin/users")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"rec.rx\",\"password\":\"ReceptionPass1\",\"fullName\":\"Rec Rx\",\"role\":\"RECEPTION\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
        receptionToken = login("rec.rx", "ReceptionPass1");
    }

    @Test
    @Order(2)
    void unauthenticatedRequestsGet401() throws Exception {
        mockMvc.perform(get("/api/drugs")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/drugs").contentType(MediaType.APPLICATION_JSON)
                        .content(drugJson("paracetamol", "Doliprane")))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/consultations/1/prescriptions")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"items\":[]}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/prescriptions/1/print")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/settings")).andExpect(status().isUnauthorized());
    }

    @Test
    @Order(3)
    void drugCatalogDoctorOnlyWritesAndSearch() throws Exception {
        // Catalog starts EMPTY (no invented national list)
        mockMvc.perform(get("/api/drugs").header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // Reception may READ but never write -> 403
        mockMvc.perform(post("/api/drugs")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(drugJson("paracetamol", "Doliprane")))
                .andExpect(status().isForbidden());

        // Doctor creates -> 201
        MvcResult created = mockMvc.perform(post("/api/drugs")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(drugJson("paracetamol", "Doliprane")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dci").value("paracetamol"))
                .andExpect(jsonPath("$.brandName").value("Doliprane"))
                .andExpect(jsonPath("$.active").value(true))
                .andReturn();
        drugId = mapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/drugs")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(drugJson("amoxicilline", "Clamoxyl")))
                .andExpect(status().isCreated());

        // Search finds by DCI and by brand (case-insensitive)
        mockMvc.perform(get("/api/drugs?q=PARA").header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value((int) drugId));
        mockMvc.perform(get("/api/drugs?q=clamox").header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].dci").value("amoxicilline"));
        // Reception write attempts on existing rows -> 403
        mockMvc.perform(put("/api/drugs/" + drugId)
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(drugJson("paracetamol", "Autre")))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/drugs/" + drugId)
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @Order(4)
    void clinicSettingsDoctorOnlyWriteAndRead() throws Exception {
        String body = "{\"clinicName\":\"" + CLINIC_NAME + "\",\"doctorName\":\"Dr Rx Test\","
                + "\"specialty\":\"Medecine generale\",\"phone\":\"0550000000\","
                + "\"address\":\"El Golea\",\"defaultFeeDzd\":\"2000\"}";
        // Reception cannot write settings (doctor-only admin area)
        mockMvc.perform(put("/api/admin/settings")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/settings")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden());
        // Doctor writes -> 200, values readable back
        mockMvc.perform(put("/api/admin/settings")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clinicName").value(CLINIC_NAME))
                .andExpect(jsonPath("$.doctorName").value("Dr Rx Test"))
                .andExpect(jsonPath("$.defaultFeeDzd").value("2000"));
        mockMvc.perform(get("/api/admin/settings")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clinicName").value(CLINIC_NAME));
    }

    @Test
    @Order(5)
    void prescriptionCreateSnapshotsAndSecrecy() throws Exception {
        patientId = createPatient(receptionToken, "RxPatient", "0611111111");
        consultationId = consultationFor(String.valueOf(patientId));

        String rx = "{\"items\":["
                + "{\"drugId\":" + drugId + ",\"dosage\":\"1000 mg\",\"frequency\":\"1 comprime x3 par jour\","
                + "\"duration\":\"5 jours\",\"quantity\":\"1 boite\",\"instructions\":\"Apres les repas\"},"
                + "{\"freeText\":\"Vitamine C maison\",\"frequency\":\"1 par jour\",\"duration\":\"10 jours\"}"
                + "]}";

        // Reception cannot create a prescription (medical content) -> 403
        mockMvc.perform(post("/api/consultations/" + consultationId + "/prescriptions")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON).content(rx))
                .andExpect(status().isForbidden());

        // Doctor creates -> 201 with SNAPSHOT identity on the catalog line
        MvcResult created = mockMvc.perform(post("/api/consultations/" + consultationId + "/prescriptions")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(rx))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.consultationId").value((int) consultationId))
                .andExpect(jsonPath("$.patientId").value((int) patientId))
                .andExpect(jsonPath("$.printedCount").value(0))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].dci").value("paracetamol"))
                .andExpect(jsonPath("$.items[0].brandName").value("Doliprane"))
                .andExpect(jsonPath("$.items[0].form").value("comprime"))
                .andExpect(jsonPath("$.items[0].freeText").value(false))
                .andExpect(jsonPath("$.items[1].freeText").value(true))
                .andExpect(jsonPath("$.items[1].dci").value("Vitamine C maison"))
                .andReturn();
        prescriptionId = mapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        // Unknown drug / empty items / mixed item -> 400
        mockMvc.perform(post("/api/consultations/" + consultationId + "/prescriptions")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"drugId\":999999}]}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/consultations/" + consultationId + "/prescriptions")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"drugId\":" + drugId + ",\"freeText\":\"Les deux\"}]}"))
                .andExpect(status().isBadRequest());
        // Unknown consultation -> 404
        mockMvc.perform(post("/api/consultations/999999/prescriptions")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(rx))
                .andExpect(status().isNotFound());

        // Reception cannot read the consultation's prescriptions either
        mockMvc.perform(get("/api/consultations/" + consultationId + "/prescriptions")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden());
        assertTrue(accessLogRepository.countByActionAndSuccess("PRESCRIPTION_CREATE", true) >= 1);
    }

    @Test
    @Order(6)
    void catalogEditNeverRewritesSnapshot() throws Exception {
        // The doctor renames the brand in the catalog AFTER the prescription was written
        mockMvc.perform(put("/api/drugs/" + drugId)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(drugJson("paracetamol", "MARQUE-CHANGEE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.brandName").value("MARQUE-CHANGEE"));

        // The stored prescription still carries the ORIGINAL snapshot
        mockMvc.perform(get("/api/consultations/" + consultationId + "/prescriptions")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].items[0].brandName").value("Doliprane"))
                .andExpect(jsonPath("$[0].items[0].dci").value("paracetamol"));
        assertEquals("Doliprane",
                itemRepository.findByPrescriptionIdOrderByIdAsc(prescriptionId).get(0).getBrandSnapshot());
    }

    @Test
    @Order(7)
    void printIsBilingualCountedAndDoctorOnly() throws Exception {
        // Reception print -> 403 (and must NOT increment the counter)
        mockMvc.perform(get("/api/prescriptions/" + prescriptionId + "/print")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden());
        assertEquals(0, prescriptionRepository.findById(prescriptionId).orElseThrow().getPrintedCount());

        // Doctor print A5 -> 200 HTML with the bilingual document content
        MvcResult print1 = mockMvc.perform(get("/api/prescriptions/" + prescriptionId + "/print?size=A5")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        String html = print1.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(html.contains("وصفة طبية"), "Arabic title missing");
        assertTrue(html.contains("Ordonnance"), "French title missing");
        assertTrue(html.contains("PARACETAMOL"), "DCI must print uppercase");
        assertTrue(html.contains("Doliprane"), "snapshot brand must print (not the edited catalog brand)");
        assertFalse(html.contains("MARQUE-CHANGEE"), "edited catalog brand must NOT leak into old prescriptions");
        assertTrue(html.contains("RxPatient"), "patient name missing");
        assertTrue(html.contains(CLINIC_NAME), "clinic name from settings missing");
        assertTrue(html.contains("size: A5"), "@page must be A5");
        assertTrue(html.contains("Signature du médecin"), "signature line missing");
        assertEquals(1, prescriptionRepository.findById(prescriptionId).orElseThrow().getPrintedCount());

        // Second print (A4) -> counter 2, @page A4
        MvcResult print2 = mockMvc.perform(get("/api/prescriptions/" + prescriptionId + "/print?size=A4")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(print2.getResponse().getContentAsString(StandardCharsets.UTF_8).contains("size: A4"));
        assertEquals(2, prescriptionRepository.findById(prescriptionId).orElseThrow().getPrintedCount());
        assertTrue(accessLogRepository.countByActionAndSuccess("PRESCRIPTION_PRINT", true) >= 2);
    }

    @Test
    @Order(8)
    void duplicateCopiesItemsSamePatientOnly() throws Exception {
        consultation2Id = consultationFor(String.valueOf(patientId));
        patient2Id = createPatient(receptionToken, "OtherPatient", "0622222222");
        consultation3Id = consultationFor(String.valueOf(patient2Id));

        // Duplicate onto ANOTHER PATIENT's consultation -> 400
        mockMvc.perform(post("/api/prescriptions/" + prescriptionId + "/duplicate")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"consultationId\":" + consultation3Id + "}"))
                .andExpect(status().isBadRequest());
        // Unknown target -> 400
        mockMvc.perform(post("/api/prescriptions/" + prescriptionId + "/duplicate")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"consultationId\":999999}"))
                .andExpect(status().isBadRequest());
        // Reception duplicate -> 403
        mockMvc.perform(post("/api/prescriptions/" + prescriptionId + "/duplicate")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"consultationId\":" + consultation2Id + "}"))
                .andExpect(status().isForbidden());

        // Happy path: same patient, new consultation -> new prescription, items copied as-is
        MvcResult dup = mockMvc.perform(post("/api/prescriptions/" + prescriptionId + "/duplicate")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"consultationId\":" + consultation2Id + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.consultationId").value((int) consultation2Id))
                .andExpect(jsonPath("$.patientId").value((int) patientId))
                .andExpect(jsonPath("$.printedCount").value(0))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].brandName").value("Doliprane"))
                .andExpect(jsonPath("$.items[1].dci").value("Vitamine C maison"))
                .andReturn();
        long dupId = mapper.readTree(dup.getResponse().getContentAsString()).get("id").asLong();
        assertNotEquals(prescriptionId, dupId);

        // Patient history: 2 prescriptions, newest first, with visit dates + item counts
        mockMvc.perform(get("/api/patients/" + patientId + "/prescriptions")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value((int) dupId))
                .andExpect(jsonPath("$[0].itemCount").value(2))
                .andExpect(jsonPath("$[1].id").value((int) prescriptionId))
                .andExpect(jsonPath("$[1].printedCount").value(2));
        // Reception history -> 403
        mockMvc.perform(get("/api/patients/" + patientId + "/prescriptions")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden());
        assertTrue(accessLogRepository.countByActionAndSuccess("PRESCRIPTION_DUPLICATE", true) >= 1);
    }

    @Test
    @Order(9)
    void deactivateKeepsRowAndSnapshots() throws Exception {
        mockMvc.perform(delete("/api/drugs/" + drugId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        assertEquals(2, drugRepository.count());
        // activeOnly hides it from the prescription builder search
        mockMvc.perform(get("/api/drugs?activeOnly=true&q=paracetamol")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/drugs?q=paracetamol")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].active").value(false));
    }
}
