package com.clinicpro;

import com.clinicpro.backup.BackupService;
import com.clinicpro.backup.RestoreOnStart;
import com.clinicpro.domain.BackupLog;
import com.clinicpro.repo.BackupLogRepository;
import com.fasterxml.jackson.databind.JsonNode;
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

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Item 8 — backups: scheduled/manual local zip backups, AES-256-GCM
 * encrypted export, verified staged import, and the restore-on-start swap.
 * Isolated test DB + data dir (same pattern as the other suites).
 *
 * Proven here: the local zip carries a VACUUM INTO snapshot whose patients
 * table really contains the fixture patient (consistency, not a raw file
 * copy); the export envelope starts with CLINICBAK1 and never with the PK
 * zip magic; a wrong password / corrupted archive stages NOTHING; the
 * restore pre-step swaps data and keeps the pre-restore safety copy;
 * retention keeps the newest 14 local FILES while the log rows stay;
 * reception is 403 on every backup endpoint.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:sqlite:${java.io.tmpdir}/clinicpro-backup-test.db",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "clinicpro.data-dir=${java.io.tmpdir}/clinicpro-backup-test-data"
})
class ClinicProBackupTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    BackupService backupService;

    @Autowired
    BackupLogRepository backupLogRepository;

    private final ObjectMapper mapper = new ObjectMapper();

    private static final Path DATA_DIR =
            Path.of(System.getProperty("java.io.tmpdir"), "clinicpro-backup-test-data");
    private static final String EXPORT_PASSWORD = "BackupPass8";
    private static final byte[] FIXTURE_ATTACHMENT =
            "fixture attachment bytes".getBytes(StandardCharsets.UTF_8);

    private static String doctorToken;
    private static String receptionToken;
    private static long manualBackupId;
    private static long exportLogId;
    private static byte[] exportBytes;

    @BeforeAll
    static void cleanDataDir() throws Exception {
        // A previous run's backups / staged restore must not leak into this
        // run (the DB itself is create-drop). Files are closed zips — safe.
        if (Files.exists(DATA_DIR)) {
            try (Stream<Path> walk = Files.walk(DATA_DIR)) {
                walk.sorted((a, b) -> b.getNameCount() - a.getNameCount())
                        .forEach(p -> {
                            try {
                                Files.deleteIfExists(p);
                            } catch (Exception ignored) {
                            }
                        });
            }
        }
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private Map<String, byte[]> unzip(byte[] zipBytes) throws Exception {
        Map<String, byte[]> entries = new HashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (!entry.isDirectory()) {
                    entries.put(entry.getName(), zip.readAllBytes());
                }
                zip.closeEntry();
            }
        }
        return entries;
    }

    @Test
    @Order(1)
    void setupDoctorReceptionAndFixturePatient() throws Exception {
        mockMvc.perform(post("/api/setup/first-doctor")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dr.backup\",\"password\":\"DoctorPass1\",\"fullName\":\"Dr Backup\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
        doctorToken = login("dr.backup", "DoctorPass1");
        mockMvc.perform(post("/api/admin/users")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"rec.backup\",\"password\":\"ReceptionPass1\",\"fullName\":\"Rec Backup\",\"role\":\"RECEPTION\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
        receptionToken = login("rec.backup", "ReceptionPass1");

        mockMvc.perform(post("/api/patients")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lastName\":\"BackupPatient\",\"firstName\":\"One\",\"sex\":\"M\",\"birthDate\":\"1990-05-17\",\"phone\":\"0633333333\",\"coverage\":\"CNAS\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    @Order(2)
    void receptionIsForbiddenOnEveryBackupEndpoint() throws Exception {
        mockMvc.perform(post("/api/admin/backup/now")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/backup/export")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"" + EXPORT_PASSWORD + "\"}"))
                .andExpect(status().isForbidden());
        MockMultipartFile file = new MockMultipartFile("file", "x.clinicbak",
                "application/octet-stream", "junk".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/admin/backup/import").file(file)
                        .param("password", EXPORT_PASSWORD)
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/backup/list")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/backup/list"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Order(3)
    void manualBackupZipCarriesConsistentSnapshotAndAttachments() throws Exception {
        // A fixture file inside the data unit (attachments tree).
        Path attachments = DATA_DIR.resolve("attachments");
        Files.createDirectories(attachments);
        Files.write(attachments.resolve("fixture-note.txt"), FIXTURE_ATTACHMENT);

        MvcResult created = mockMvc.perform(post("/api/admin/backup/now")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.kind").value("MANUAL"))
                .andExpect(jsonPath("$.encrypted").value(false))
                .andExpect(jsonPath("$.fileExists").value(true))
                .andReturn();
        JsonNode node = mapper.readTree(created.getResponse().getContentAsString());
        manualBackupId = node.get("id").asLong();
        assertTrue(manualBackupId > 0);

        // Download the stored zip through the API and inspect its entries.
        MvcResult download = mockMvc.perform(get("/api/admin/backup/download/" + manualBackupId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        Map<String, byte[]> entries = unzip(download.getResponse().getContentAsByteArray());
        assertTrue(entries.containsKey("clinicpro.db"), "zip carries the DB snapshot");
        assertArrayEquals(FIXTURE_ATTACHMENT, entries.get("attachments/fixture-note.txt"),
                "zip carries the attachments tree byte-for-byte");

        // The zipped DB is a real, consistent SQLite snapshot: it opens and
        // the fixture patient created through the API is in it (VACUUM INTO).
        Path dbCopy = Files.createTempFile("backup-zip-db-", ".db");
        Files.write(dbCopy, entries.get("clinicpro.db"));
        Class.forName("org.sqlite.JDBC");
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + dbCopy);
             Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(
                     "SELECT COUNT(*) FROM patients WHERE last_name = 'BackupPatient'")) {
            assertTrue(rs.next());
            assertEquals(1, rs.getInt(1), "snapshot DB contains the fixture patient");
        }
        Files.deleteIfExists(dbCopy);

        assertEquals(1, backupLogRepository.findAll().stream()
                .filter(b -> b.getKind() == BackupLog.Kind.MANUAL).count());
    }

    @Test
    @Order(4)
    void exportIsEncryptedEnvelopeAndKeepsNoServerCopy() throws Exception {
        // Too-short password -> 400 PASSWORD_TOO_SHORT
        mockMvc.perform(post("/api/admin/backup/export")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"short\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("PASSWORD_TOO_SHORT"));

        MvcResult exported = mockMvc.perform(post("/api/admin/backup/export")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"" + EXPORT_PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        exportBytes = exported.getResponse().getContentAsByteArray();
        String head = new String(exportBytes, 0, 10, StandardCharsets.US_ASCII);
        assertEquals("CLINICBAK1", head, "export starts with the CLINICBAK1 magic");
        assertFalse(exportBytes[0] == 'P' && exportBytes[1] == 'K',
                "export must NOT be a plain zip (no PK magic)");
        String disposition = exported.getResponse().getHeader("Content-Disposition");
        assertNotNull(disposition);
        assertTrue(disposition.contains(".clinicbak"), "download name is .clinicbak: " + disposition);

        // The EXPORT row exists, is flagged encrypted, and has NO server file:
        // downloading it through the local-backup endpoint is a 404.
        MvcResult list = mockMvc.perform(get("/api/admin/backup/list")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingRestore").value(false))
                .andReturn();
        JsonNode backups = mapper.readTree(list.getResponse().getContentAsString()).get("backups");
        JsonNode exportRow = null;
        for (JsonNode row : backups) {
            if ("EXPORT".equals(row.get("kind").asText())) {
                exportRow = row;
            }
        }
        assertNotNull(exportRow, "EXPORT row in the list");
        assertTrue(exportRow.get("encrypted").asBoolean());
        assertFalse(exportRow.get("fileExists").asBoolean(), "no server copy of an export");
        exportLogId = exportRow.get("id").asLong();
        mockMvc.perform(get("/api/admin/backup/download/" + exportLogId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @Order(5)
    void wrongPasswordAndCorruptionStageNothing() throws Exception {
        assertFalse(backupService.pendingRestoreExists());
        MockMultipartFile good = new MockMultipartFile("file", "clinicpro-backup.clinicbak",
                "application/octet-stream", exportBytes);

        // Wrong password -> 400 DECRYPT_FAILED, nothing staged.
        mockMvc.perform(multipart("/api/admin/backup/import").file(good)
                        .param("password", "WrongPass9")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("DECRYPT_FAILED"));
        assertFalse(backupService.pendingRestoreExists());
        assertFalse(Files.exists(DATA_DIR.resolve("restore-pending")));

        // One flipped byte in the ciphertext -> GCM tag fails -> 400, nothing staged.
        byte[] corrupted = exportBytes.clone();
        corrupted[corrupted.length - 1] = (byte) (corrupted[corrupted.length - 1] ^ 0xFF);
        MockMultipartFile bad = new MockMultipartFile("file", "clinicpro-backup.clinicbak",
                "application/octet-stream", corrupted);
        mockMvc.perform(multipart("/api/admin/backup/import").file(bad)
                        .param("password", EXPORT_PASSWORD)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("DECRYPT_FAILED"));
        assertFalse(backupService.pendingRestoreExists());

        // Not an envelope at all -> 400 INVALID_ARCHIVE.
        MockMultipartFile junk = new MockMultipartFile("file", "clinicpro-backup.clinicbak",
                "application/octet-stream", "this is not a backup".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/admin/backup/import").file(junk)
                        .param("password", EXPORT_PASSWORD)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_ARCHIVE"));
        assertFalse(backupService.pendingRestoreExists());
    }

    @Test
    @Order(6)
    void importStagesThenConflictThenCancelThenRestage() throws Exception {
        MockMultipartFile good = new MockMultipartFile("file", "clinicpro-backup.clinicbak",
                "application/octet-stream", exportBytes);

        // Round trip: the export stages successfully.
        mockMvc.perform(multipart("/api/admin/backup/import").file(good)
                        .param("password", EXPORT_PASSWORD)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.staged").value(true))
                .andExpect(jsonPath("$.restartRequired").value(true));
        assertTrue(backupService.pendingRestoreExists());
        Path pending = DATA_DIR.resolve(RestoreOnStart.PENDING_DIR_NAME);
        assertTrue(Files.isRegularFile(pending.resolve("clinicpro.db")), "staged DB present");
        assertTrue(Files.isRegularFile(pending.resolve(RestoreOnStart.MARKER_FILE_NAME)),
                "marker present — RestoreOnStart will swap at next boot");
        assertEquals(1, backupLogRepository.findAll().stream()
                .filter(b -> b.getKind() == BackupLog.Kind.IMPORT).count(),
                "IMPORT row logged");

        // A second import while one is staged -> 409.
        mockMvc.perform(multipart("/api/admin/backup/import").file(good)
                        .param("password", EXPORT_PASSWORD)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("RESTORE_ALREADY_PENDING"));

        // Cancel clears the staging; cancelling again is a 404.
        mockMvc.perform(delete("/api/admin/backup/pending")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk());
        assertFalse(backupService.pendingRestoreExists());
        mockMvc.perform(delete("/api/admin/backup/pending")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @Order(7)
    void restoreOnStartSwapsDataAndKeepsSafetyCopy() throws Exception {
        Path root = Files.createTempDirectory("restore-on-start-");
        Path data = root.resolve("data");
        Files.createDirectories(data.resolve("attachments"));
        Files.writeString(data.resolve("clinicpro.db"), "OLD-DB");
        Files.writeString(data.resolve("attachments").resolve("old.txt"), "old");

        Path pending = data.resolve(RestoreOnStart.PENDING_DIR_NAME);
        Files.createDirectories(pending.resolve("attachments"));
        Files.writeString(pending.resolve("clinicpro.db"), "NEW-DB");
        Files.writeString(pending.resolve("attachments").resolve("new.txt"), "new");
        Files.writeString(pending.resolve(RestoreOnStart.MARKER_FILE_NAME), "staged");

        assertTrue(RestoreOnStart.applyPendingRestore(data), "swap applied");
        assertEquals("NEW-DB", Files.readString(data.resolve("clinicpro.db")));
        assertTrue(Files.isRegularFile(data.resolve("attachments").resolve("new.txt")));
        assertFalse(Files.exists(pending), "pending dir consumed");

        // The safety copy holds the previous unit, untouched.
        Path safety;
        try (Stream<Path> dirs = Files.list(data)) {
            safety = dirs.filter(p -> p.getFileName().toString()
                            .startsWith(RestoreOnStart.SAFETY_PREFIX))
                    .findFirst().orElseThrow(() -> new AssertionError("no safety copy"));
        }
        assertEquals("OLD-DB", Files.readString(safety.resolve("clinicpro.db")));
        assertEquals("old", Files.readString(safety.resolve("attachments").resolve("old.txt")));

        // No marker -> no-op, live data untouched.
        Path plain = root.resolve("plain-data");
        Files.createDirectories(plain);
        Files.writeString(plain.resolve("clinicpro.db"), "KEEP");
        assertFalse(RestoreOnStart.applyPendingRestore(plain));
        assertEquals("KEEP", Files.readString(plain.resolve("clinicpro.db")));
    }

    @Test
    @Order(8)
    void scheduledAutoBackupAndRetentionPrune() throws Exception {
        // The AUTO path (what the 23:30 cron calls) logs a system row.
        backupService.scheduledAutoBackup();
        BackupLog auto = backupLogRepository.findAll().stream()
                .filter(b -> b.getKind() == BackupLog.Kind.AUTO)
                .findFirst().orElseThrow(() -> new AssertionError("no AUTO row"));
        assertNull(auto.getCreatedBy(), "AUTO backups are the system's (created_by null)");

        long manualBefore = backupLogRepository.findAll().stream()
                .filter(b -> b.getKind() == BackupLog.Kind.MANUAL).count();
        Long doctorId = backupLogRepository.findAll().stream()
                .filter(b -> b.getKind() == BackupLog.Kind.MANUAL)
                .map(BackupLog::getCreatedBy).findFirst().orElse(null);
        for (int i = 0; i < 16; i++) {
            backupService.createLocalBackup(BackupLog.Kind.MANUAL, doctorId);
        }
        long manualAfter = backupLogRepository.findAll().stream()
                .filter(b -> b.getKind() == BackupLog.Kind.MANUAL).count();
        assertEquals(manualBefore + 16, manualAfter, "pruning never deletes log rows");

        // 1 (Order 3) + 1 AUTO + 16 = 18 local backups taken; only the
        // newest 14 FILES survive.
        long zipFiles;
        try (Stream<Path> files = Files.list(DATA_DIR.resolve("backups"))) {
            zipFiles = files.filter(p -> p.getFileName().toString().endsWith(".zip")).count();
        }
        assertEquals(14, zipFiles, "retention keeps the newest 14 local backup files");

        // The oldest local rows now report fileExists=false (pruned), the
        // newest still exists.
        var local = backupLogRepository.findByKindInOrderByIdDesc(
                java.util.List.of(BackupLog.Kind.AUTO, BackupLog.Kind.MANUAL));
        assertFalse(backupService.fileExists(local.get(local.size() - 1)),
                "oldest local backup file pruned");
        assertTrue(backupService.fileExists(local.get(0)), "newest local backup file kept");
    }
}
