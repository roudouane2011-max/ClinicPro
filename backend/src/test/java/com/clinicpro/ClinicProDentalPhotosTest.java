package com.clinicpro;

import com.clinicpro.domain.Attachment;
import com.clinicpro.domain.ModuleLicence;
import com.clinicpro.repo.AccessLogRepository;
import com.clinicpro.repo.AttachmentRepository;
import com.clinicpro.repo.ModuleLicenceRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 2, Item D4 — before/after photos per treatment case (a D2 plan).
 * Photos are Attachment rows carrying plan + photoKind in the Phase-1 store;
 * the module gate runs first, upload/list follow the Phase-1 intake split
 * (any authenticated role), and the image BYTES stay doctor-only. Isolated
 * test DB + isolated data dir, so the other suites are unaffected.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:sqlite:${java.io.tmpdir}/clinicpro-dentalphotos-test.db",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "clinicpro.data-dir=${java.io.tmpdir}/clinicpro-dentalphotos-test-data"
})
class ClinicProDentalPhotosTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ModuleLicenceRepository licenceRepository;

    @Autowired
    AttachmentRepository attachmentRepository;

    @Autowired
    AccessLogRepository accessLogRepository;

    private final ObjectMapper mapper = new ObjectMapper();

    private static final Path DATA_DIR =
            Path.of(System.getProperty("java.io.tmpdir"), "clinicpro-dentalphotos-test-data");

    /**
     * Isolation (found at the Phase-2 D6 re-run): the test DB is create-drop
     * fresh on every run, but the attachment FILES under the tmp data dir
     * survive between runs, so the file-count assertions saw a previous run's
     * uploads (+3) and failed deterministically on any second run. Wipe the
     * data dir before the suite starts — the DB-side equivalent of create-drop.
     */
    @BeforeAll
    static void cleanTestDataDir() throws IOException {
        if (Files.exists(DATA_DIR)) {
            try (Stream<Path> walk = Files.walk(DATA_DIR)) {
                walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                    try {
                        Files.deleteIfExists(p);
                    } catch (IOException ignored) {
                        // best effort: a locked leftover fails the counts loudly below
                    }
                });
            }
        }
    }

    private static String doctorToken;
    private static String receptionToken;
    private static String assistantToken;
    private static long patientId;
    private static long planAId;
    private static long planBId;
    private static long photo1Id;   // BEFORE, doctor
    private static long photo2Id;   // BEFORE, reception
    private static long photo3Id;   // AFTER, assistant
    private static byte[] photo1Bytes;
    private static String photo1Sha256;

    /** A real 1x1 PNG plus a distinct trailing marker, so each photo's bytes differ. */
    private static byte[] png(String marker) {
        byte[] base = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==");
        byte[] tail = marker.getBytes(StandardCharsets.UTF_8);
        byte[] out = new byte[base.length + tail.length];
        System.arraycopy(base, 0, out, 0, base.length);
        System.arraycopy(tail, 0, out, base.length, tail.length);
        return out;
    }

    private static String sha256(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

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

    private MockHttpServletRequestBuilder photoUpload(long planId, String token,
                                                        String kind, String name,
                                                        String type, byte[] bytes) {
        MockMultipartFile file = new MockMultipartFile("file", name, type, bytes);
        MockMultipartHttpServletRequestBuilder req =
                multipart("/api/dental/plans/" + planId + "/photos").file(file);
        // param/header return the PARENT builder type: call them as statements.
        if (kind != null) {
            req.param("kind", kind);
        }
        req.header("Authorization", "Bearer " + token);
        return req;
    }

    private long createPlan(String title) throws Exception {
        MvcResult created = mockMvc.perform(post("/api/dental/patients/" + patientId + "/plans")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + title + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return mapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();
    }

    private long attachmentFileCount() throws Exception {
        Path dir = DATA_DIR.resolve("attachments");
        if (!Files.isDirectory(dir)) {
            return 0;
        }
        try (Stream<Path> s = Files.list(dir)) {
            return s.filter(Files::isRegularFile).count();
        }
    }

    @Test
    @Order(1)
    void setupUsersPatientAndPlans() throws Exception {
        mockMvc.perform(post("/api/setup/first-doctor")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dr.photo\",\"password\":\"DoctorPass1\",\"fullName\":\"Dr Photo\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
        doctorToken = login("dr.photo", "DoctorPass1");
        createUser("rec.photo", "ReceptionPass1", "RECEPTION");
        createUser("ast.photo", "AssistantPass1", "ASSISTANT");
        receptionToken = login("rec.photo", "ReceptionPass1");
        assistantToken = login("ast.photo", "AssistantPass1");

        MvcResult pat = mockMvc.perform(post("/api/patients")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lastName\":\"PhotoPatient\",\"firstName\":\"Test\",\"sex\":\"F\","
                                + "\"phone\":\"0664444444\",\"coverage\":\"CNAS\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        patientId = mapper.readTree(pat.getResponse().getContentAsString()).get("id").asLong();
        assertFalse(licenceRepository.findByModuleCode(ModuleLicence.ModuleCode.DENTAL)
                .orElseThrow().isEnabled());

        setDentalEnabled(true);
        planAId = createPlan("Cas couronne");
        planBId = createPlan("Cas bridge");
        setDentalEnabled(false);
    }

    @Test
    @Order(2)
    void moduleDisabledBlocksPhotos() throws Exception {
        mockMvc.perform(photoUpload(planAId, doctorToken, "BEFORE", "b1.png", "image/png", png("x")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
        mockMvc.perform(get("/api/dental/plans/" + planAId + "/photos")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
        mockMvc.perform(get("/api/dental/plans/" + planAId + "/photos/1/download")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
        assertEquals(0, attachmentRepository.count());
        setDentalEnabled(true);
    }

    @Test
    @Order(3)
    void uploadValidationRules() throws Exception {
        byte[] pdf = "%PDF-1.4\n%%EOF\n".getBytes(StandardCharsets.UTF_8);
        // A PDF is a document, not a case photo -> 400 INVALID_TYPE (the
        // Phase-1 patient endpoint keeps accepting it — proven in Order 5)
        mockMvc.perform(photoUpload(planAId, doctorToken, "BEFORE", "scan.pdf", "application/pdf", pdf))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_TYPE"));
        // An executable is refused the same way
        mockMvc.perform(photoUpload(planAId, doctorToken, "BEFORE", "evil.exe",
                        "application/octet-stream", "MZ".getBytes(StandardCharsets.UTF_8)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_TYPE"));
        // Kind is required and must be BEFORE or AFTER
        mockMvc.perform(photoUpload(planAId, doctorToken, null, "b1.png", "image/png", png("x")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_PHOTO_KIND"));
        mockMvc.perform(photoUpload(planAId, doctorToken, "DURING", "b1.png", "image/png", png("x")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_PHOTO_KIND"));
        // Unknown plan -> 404
        mockMvc.perform(photoUpload(999999L, doctorToken, "BEFORE", "b1.png", "image/png", png("x")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("PLAN_NOT_FOUND"));
        assertEquals(0, attachmentRepository.count());
        assertEquals(0, attachmentFileCount());
    }

    @Test
    @Order(4)
    void uploadHappyPathAnyRoleAndRowShape() throws Exception {
        photo1Bytes = png("before-1");
        photo1Sha256 = sha256(photo1Bytes);
        MvcResult up1 = mockMvc.perform(photoUpload(planAId, doctorToken, "BEFORE",
                        "avant-1.png", "image/png", photo1Bytes))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.kind").value("BEFORE"))
                .andExpect(jsonPath("$.planId").value((int) planAId))
                .andExpect(jsonPath("$.patientId").value((int) patientId))
                .andExpect(jsonPath("$.fileName").value("avant-1.png"))
                .andExpect(jsonPath("$.mime").value("image/png"))
                .andExpect(jsonPath("$.sizeBytes").value(photo1Bytes.length))
                .andReturn();
        photo1Id = mapper.readTree(up1.getResponse().getContentAsString()).get("id").asLong();

        // Reception uploads too (desk intake), assistant too (chairside photos)
        MvcResult up2 = mockMvc.perform(photoUpload(planAId, receptionToken, "BEFORE",
                        "avant-2.jpg", "image/jpeg", png("before-2")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.kind").value("BEFORE"))
                .andReturn();
        photo2Id = mapper.readTree(up2.getResponse().getContentAsString()).get("id").asLong();
        MvcResult up3 = mockMvc.perform(photoUpload(planAId, assistantToken, "AFTER",
                        "apres-1.png", "image/png", png("after-1")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.kind").value("AFTER"))
                .andReturn();
        photo3Id = mapper.readTree(up3.getResponse().getContentAsString()).get("id").asLong();

        // The row carries patient + plan + kind; the bytes are in the shared store
        Attachment row = attachmentRepository.findById(photo1Id).orElseThrow();
        assertEquals(patientId, row.getPatient().getId());
        assertEquals(planAId, row.getPlan().getId());
        assertEquals(Attachment.PhotoKind.BEFORE, row.getPhotoKind());
        assertTrue(row.getStoredPath().startsWith("attachments/"));
        Path stored = DATA_DIR.resolve(row.getStoredPath());
        assertTrue(Files.isRegularFile(stored));
        assertEquals(photo1Sha256, sha256(Files.readAllBytes(stored)));
        assertEquals(3, attachmentRepository.count());
        assertEquals(3, attachmentFileCount());
    }

    @Test
    @Order(5)
    void ordinaryAttachmentsUnchangedAndNotPlanPhotos() throws Exception {
        // Phase-1 behaviour intact: a PDF still uploads on the patient endpoint
        byte[] pdf = "%PDF-1.4\n%%EOF\n".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile("file", "analyse.pdf", "application/pdf", pdf);
        mockMvc.perform(multipart("/api/patients/" + patientId + "/attachments")
                        .file(file).header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isCreated());
        // ... and it does NOT leak into the plan's photo list (plan/kind NULL)
        mockMvc.perform(get("/api/dental/plans/" + planAId + "/photos")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
        assertEquals(4, attachmentRepository.count());
    }

    @Test
    @Order(6)
    void listIsGroupedBeforeThenAfterAndOpenToAllRoles() throws Exception {
        mockMvc.perform(get("/api/dental/plans/" + planAId + "/photos")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value((int) photo1Id))
                .andExpect(jsonPath("$[0].kind").value("BEFORE"))
                .andExpect(jsonPath("$[1].id").value((int) photo2Id))
                .andExpect(jsonPath("$[1].kind").value("BEFORE"))
                .andExpect(jsonPath("$[2].id").value((int) photo3Id))
                .andExpect(jsonPath("$[2].kind").value("AFTER"));
        mockMvc.perform(get("/api/dental/plans/" + planAId + "/photos")
                        .header("Authorization", "Bearer " + assistantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
        // The other plan has no photos; an unknown plan is a 404
        mockMvc.perform(get("/api/dental/plans/" + planBId + "/photos")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/dental/plans/999999/photos")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("PLAN_NOT_FOUND"));
    }

    @Test
    @Order(7)
    void downloadIsDoctorOnlyByteIdenticalAndPlanScoped() throws Exception {
        mockMvc.perform(get("/api/dental/plans/" + planAId + "/photos/" + photo1Id + "/download")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("DOCTOR_ONLY"));
        mockMvc.perform(get("/api/dental/plans/" + planAId + "/photos/" + photo1Id + "/download")
                        .header("Authorization", "Bearer " + assistantToken))
                .andExpect(status().isForbidden());

        MvcResult dl = mockMvc.perform(get("/api/dental/plans/" + planAId + "/photos/" + photo1Id + "/download")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        byte[] got = dl.getResponse().getContentAsByteArray();
        assertEquals(photo1Bytes.length, got.length);
        assertEquals(photo1Sha256, sha256(got));

        // The same photo id under the OTHER plan does not resolve -> 404
        mockMvc.perform(get("/api/dental/plans/" + planBId + "/photos/" + photo1Id + "/download")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("ATTACHMENT_NOT_FOUND"));
        mockMvc.perform(get("/api/dental/plans/" + planAId + "/photos/999999/download")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @Order(8)
    void deleteIsDoctorOnlyAndRemovesRowAndFile() throws Exception {
        mockMvc.perform(delete("/api/dental/plans/" + planAId + "/photos/" + photo2Id)
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("DOCTOR_ONLY"));
        // Scoped to the plan: deleting photo 2 through plan B is a 404
        mockMvc.perform(delete("/api/dental/plans/" + planBId + "/photos/" + photo2Id)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isNotFound());

        Attachment row = attachmentRepository.findById(photo2Id).orElseThrow();
        Path stored = DATA_DIR.resolve(row.getStoredPath());
        assertTrue(Files.isRegularFile(stored));
        long filesBefore = attachmentFileCount();

        mockMvc.perform(delete("/api/dental/plans/" + planAId + "/photos/" + photo2Id)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true));
        assertTrue(attachmentRepository.findById(photo2Id).isEmpty());
        assertFalse(Files.exists(stored), "the stored file must be deleted with the row");
        assertEquals(filesBefore - 1, attachmentFileCount());
        mockMvc.perform(get("/api/dental/plans/" + planAId + "/photos")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        assertTrue(accessLogRepository.countByActionAndSuccess("PHOTO_UPLOAD", true) >= 3);
        assertTrue(accessLogRepository.countByActionAndSuccess("PHOTO_DOWNLOAD", true) >= 1);
        assertTrue(accessLogRepository.countByActionAndSuccess("PHOTO_DELETE", true) >= 1);
    }
}
