package com.clinicpro.backup;

import com.clinicpro.domain.BackupLog;
import com.clinicpro.repo.BackupLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Backups (Item 8, spec §2 Core-8, architecture §1/§2).
 *
 * THE BACKUP UNIT is the whole data root minus backup machinery:
 * `clinicpro.db` + `attachments/` + `branding/`. `backups/`,
 * `restore-pending/` and `pre-restore-backup-*` are NEVER inside an archive
 * (no backups of backups, no staged restores leaking into exports).
 *
 * CONSISTENT DB SNAPSHOT: the app is running while a backup is taken, so the
 * live DB file is never copied raw. A second JDBC connection runs
 * `VACUUM INTO '<temp>'`, which produces a transactionally consistent copy
 * of the database; that snapshot is what enters the zip as `clinicpro.db`.
 *
 * LOCAL vs EXPORTED (architecture §1): local backups are plain zips kept
 * inside the clinic's own folder (`data/backups/`); anything that LEAVES
 * the machine is the encrypted export (AES-256-GCM, doctor-chosen password,
 * see BackupCrypto) — and no server copy of an export is kept.
 *
 * RETENTION: the newest {@value #LOCAL_RETENTION} local backups are kept;
 * older FILES are deleted but their backup_log ROWS stay (the list shows
 * them as pruned) so the backup history never silently shrinks.
 *
 * RESTORE is two-phase: stageImport validates + stages, RestoreOnStart
 * swaps at the next boot. This service never touches the live DB for a
 * restore. No @Transactional on callers (controllers) — repository saves are
 * their own transactions, per the codebase rule.
 */
@Service
public class BackupService {

    private static final Logger log = LoggerFactory.getLogger(BackupService.class);

    static final int LOCAL_RETENTION = 14;
    static final int MIN_PASSWORD_LENGTH = 8;
    private static final DateTimeFormatter FILE_TS = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final DateTimeFormatter EXPORT_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final String BACKUPS_DIR = "backups";

    private final BackupLogRepository backupLogRepository;
    private final Path dataDir;
    private final String jdbcUrl;

    public BackupService(BackupLogRepository backupLogRepository,
                         @Value("${clinicpro.data-dir:./data}") String dataDir,
                         @Value("${spring.datasource.url}") String jdbcUrl) {
        this.backupLogRepository = backupLogRepository;
        this.dataDir = Path.of(dataDir);
        this.jdbcUrl = jdbcUrl;
    }

    /** The produced encrypted archive: download name + bytes + its log row. */
    public record ExportArchive(String fileName, byte[] bytes, BackupLog entry) {
    }

    /* ---------- Scheduling ---------- */

    @EventListener(ApplicationReadyEvent.class)
    public void announceSchedule() {
        log.info("ClinicPro AUTO backup schedule registered: daily at 23:30 "
                + "(cron \"0 30 23 * * *\"), retention {} local backups", LOCAL_RETENTION);
    }

    /** Nightly local backup (system actor: created_by stays null). */
    @Scheduled(cron = "0 30 23 * * *")
    public void scheduledAutoBackup() {
        try {
            BackupLog entry = createLocalBackup(BackupLog.Kind.AUTO, null);
            log.info("AUTO backup written: {} ({} bytes)", entry.getFilePath(), entry.getSizeBytes());
        } catch (RuntimeException e) {
            // A failed night backup must never kill the scheduler thread.
            log.error("AUTO backup failed", e);
        }
    }

    /* ---------- Local backups ---------- */

    /**
     * Builds the backup zip and stores it under data/backups/, then logs the
     * row and prunes. Synchronized: receipt-number style, the service method
     * is the serialisation point (manual + scheduled must not interleave).
     */
    public synchronized BackupLog createLocalBackup(BackupLog.Kind kind, Long userId) {
        if (kind != BackupLog.Kind.AUTO && kind != BackupLog.Kind.MANUAL) {
            throw new BackupException("INVALID_KIND", "Local backups are AUTO or MANUAL");
        }
        byte[] zip = buildBackupZip();
        try {
            Path dir = dataDir.resolve(BACKUPS_DIR);
            Files.createDirectories(dir);
            String base = "backup-" + LocalDateTime.now().format(FILE_TS);
            // A file name must never be REUSED while any local backup row
            // still references it: retention pruning deletes by row path, so
            // reusing a pruned row's path would let a later prune delete the
            // NEW backup's file (Item C4 defect: rapid same-second backups
            // recycled "backup-<ts>.zip" after its prune, and the next prune
            // removed the live file — the retention count dropped below 14).
            Set<String> referenced = new HashSet<>();
            for (BackupLog row : backupLogRepository.findByKindInOrderByIdDesc(
                    List.of(BackupLog.Kind.AUTO, BackupLog.Kind.MANUAL))) {
                if (row.getFilePath() != null) {
                    referenced.add(row.getFilePath());
                }
            }
            Path target = dir.resolve(base + ".zip");
            int n = 2;
            while (Files.exists(target)
                    || referenced.contains(BACKUPS_DIR + "/" + target.getFileName())) {
                target = dir.resolve(base + "-" + n++ + ".zip");
            }
            Files.write(target, zip);
            BackupLog entry = new BackupLog();
            entry.setKind(kind);
            entry.setFilePath(BACKUPS_DIR + "/" + target.getFileName());
            entry.setEncrypted(false);
            entry.setSizeBytes(zip.length);
            entry.setCreatedBy(userId);
            BackupLog saved = backupLogRepository.save(entry);
            pruneLocalBackups();
            return saved;
        } catch (IOException e) {
            throw new BackupException("BACKUP_FAILED", "Could not write the local backup", e);
        }
    }

    /**
     * Keeps the newest {@value #LOCAL_RETENTION} local backup FILES; older
     * files are deleted. Rows are deliberately kept (see class doc).
     */
    public synchronized void pruneLocalBackups() {
        List<BackupLog> local = backupLogRepository.findByKindInOrderByIdDesc(
                List.of(BackupLog.Kind.AUTO, BackupLog.Kind.MANUAL));
        for (int i = LOCAL_RETENTION; i < local.size(); i++) {
            Path file = dataDir.resolve(local.get(i).getFilePath());
            try {
                Files.deleteIfExists(file);
            } catch (IOException e) {
                log.warn("Could not prune old backup {}", file, e);
            }
        }
    }

    /* ---------- Encrypted export ---------- */

    /**
     * Builds the backup zip and returns it AES-256-GCM encrypted under the
     * doctor's password. NO copy is kept on the server — the backup_log row
     * (kind EXPORT) records only the download name and the encrypted size.
     */
    public ExportArchive exportEncrypted(String password, Long userId) {
        requirePassword(password);
        byte[] zip = buildBackupZip();
        byte[] encrypted = BackupCrypto.encrypt(password, zip);
        String fileName = "clinicpro-backup-" + LocalDate.now().format(EXPORT_DATE) + ".clinicbak";
        BackupLog entry = new BackupLog();
        entry.setKind(BackupLog.Kind.EXPORT);
        entry.setFilePath(fileName);
        entry.setEncrypted(true);
        entry.setSizeBytes(encrypted.length);
        entry.setCreatedBy(userId);
        BackupLog saved = backupLogRepository.save(entry);
        return new ExportArchive(fileName, encrypted, saved);
    }

    /* ---------- Import: validate + stage (the swap happens on next start) ---------- */

    /**
     * Decrypts and validates an uploaded archive, then stages its tree under
     * data/restore-pending/ with the marker RestoreOnStart looks for. The
     * live data is NOT touched. Any failure leaves nothing staged.
     *
     * @throws BackupException RESTORE_ALREADY_PENDING (409) when a restore is
     *                         already staged; DECRYPT_FAILED /
     *                         INVALID_ARCHIVE (400) for wrong password,
     *                         corruption, or a zip that is not a ClinicPro
     *                         backup.
     */
    public synchronized BackupLog stageImport(byte[] envelope, String password, Long userId) {
        requirePassword(password);
        if (pendingRestoreExists()) {
            throw new BackupException("RESTORE_ALREADY_PENDING",
                    "A restore is already staged — restart the app or cancel it first");
        }
        byte[] zip = BackupCrypto.decrypt(password, envelope);
        Path validationDir = dataDir.resolve(".import-validate-" + UUID.randomUUID());
        try {
            unzipInto(zip, validationDir);
            validateBackupTree(validationDir);
            Path pending = dataDir.resolve(RestoreOnStart.PENDING_DIR_NAME);
            deleteTree(pending); // inert leftovers of an aborted staging
            Files.createDirectories(pending);
            moveIfExists(validationDir.resolve("clinicpro.db"), pending.resolve("clinicpro.db"));
            moveIfExists(validationDir.resolve("attachments"), pending.resolve("attachments"));
            moveIfExists(validationDir.resolve("branding"), pending.resolve("branding"));
            Files.writeString(pending.resolve(RestoreOnStart.MARKER_FILE_NAME),
                    "staged " + LocalDateTime.now() + " from an encrypted export ("
                            + envelope.length + " bytes)");
            BackupLog entry = new BackupLog();
            entry.setKind(BackupLog.Kind.IMPORT);
            entry.setFilePath(RestoreOnStart.PENDING_DIR_NAME);
            entry.setEncrypted(true);
            entry.setSizeBytes(envelope.length);
            entry.setCreatedBy(userId);
            return backupLogRepository.save(entry);
        } catch (IOException e) {
            throw new BackupException("BACKUP_FAILED", "Could not stage the import", e);
        } finally {
            deleteTreeQuietly(validationDir);
        }
    }

    /** Cancels a staged restore. Returns false when none was staged. */
    public synchronized boolean cancelPendingRestore() {
        if (!pendingRestoreExists()) {
            return false;
        }
        deleteTreeQuietly(dataDir.resolve(RestoreOnStart.PENDING_DIR_NAME));
        return true;
    }

    public boolean pendingRestoreExists() {
        Path pending = dataDir.resolve(RestoreOnStart.PENDING_DIR_NAME);
        return Files.isDirectory(pending)
                && Files.isRegularFile(pending.resolve(RestoreOnStart.MARKER_FILE_NAME));
    }

    /* ---------- List / download / delete ---------- */

    public List<BackupLog> listNewestFirst() {
        return backupLogRepository.findAllByOrderByIdDesc();
    }

    /** True when the row's file is actually on disk (false for EXPORT rows and pruned files). */
    public boolean fileExists(BackupLog entry) {
        if (entry.getKind() == BackupLog.Kind.EXPORT || entry.getKind() == BackupLog.Kind.IMPORT) {
            return false; // exports are never stored; imports live in restore-pending, not downloadable
        }
        return Files.isRegularFile(dataDir.resolve(entry.getFilePath()));
    }

    /** The on-disk zip of a LOCAL backup row, or null (EXPORT row / pruned / unknown id). */
    public Path localBackupFile(Long logId) {
        BackupLog entry = backupLogRepository.findById(logId).orElse(null);
        if (entry == null || !fileExists(entry)) {
            return null;
        }
        return dataDir.resolve(entry.getFilePath());
    }

    /** Deletes the local file (when present) AND the log row. Returns the row, or null. */
    public synchronized BackupLog deleteBackup(Long logId) {
        BackupLog entry = backupLogRepository.findById(logId).orElse(null);
        if (entry == null) {
            return null;
        }
        if (entry.getKind() == BackupLog.Kind.AUTO || entry.getKind() == BackupLog.Kind.MANUAL) {
            try {
                Files.deleteIfExists(dataDir.resolve(entry.getFilePath()));
            } catch (IOException e) {
                throw new BackupException("BACKUP_FAILED", "Could not delete the backup file", e);
            }
        }
        backupLogRepository.delete(entry);
        return entry;
    }

    /* ---------- The backup zip itself ---------- */

    /**
     * Builds the backup-unit zip in memory: a VACUUM INTO snapshot of the
     * live database as `clinicpro.db`, plus the attachments/ and branding/
     * trees. Package-visible for the service-level tests.
     */
    byte[] buildBackupZip() {
        Path snapshot = null;
        try {
            snapshot = Files.createTempFile("clinicpro-snapshot-", ".db");
            Files.delete(snapshot); // VACUUM INTO requires a non-existent target
            snapshotDatabase(snapshot);
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            try (ZipOutputStream zip = new ZipOutputStream(buffer)) {
                zip.putNextEntry(new ZipEntry("clinicpro.db"));
                Files.copy(snapshot, zip);
                zip.closeEntry();
                addTreeToZip(zip, dataDir.resolve("attachments"), "attachments");
                addTreeToZip(zip, dataDir.resolve("branding"), "branding");
            }
            return buffer.toByteArray();
        } catch (IOException e) {
            throw new BackupException("BACKUP_FAILED", "Could not build the backup archive", e);
        } finally {
            if (snapshot != null) {
                try {
                    Files.deleteIfExists(snapshot);
                } catch (IOException ignored) {
                    // a temp snapshot leftover is harmless
                }
            }
        }
    }

    /** Transactionally consistent copy of the live DB via SQLite VACUUM INTO. */
    private void snapshotDatabase(Path target) {
        try {
            Class.forName("org.sqlite.JDBC");
            try (Connection connection = DriverManager.getConnection(jdbcUrl);
                 Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA busy_timeout = 5000");
                String escaped = target.toAbsolutePath().toString().replace("'", "''");
                statement.execute("VACUUM INTO '" + escaped + "'");
            }
        } catch (Exception e) {
            throw new BackupException("BACKUP_FAILED", "Database snapshot failed", e);
        }
    }

    private void addTreeToZip(ZipOutputStream zip, Path root, String entryPrefix) throws IOException {
        if (!Files.isDirectory(root)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(root)) {
            for (Path file : walk.filter(Files::isRegularFile).toList()) {
                String entryName = entryPrefix + "/"
                        + root.relativize(file).toString().replace('\\', '/');
                zip.putNextEntry(new ZipEntry(entryName));
                Files.copy(file, zip);
                zip.closeEntry();
            }
        }
    }

    /* ---------- Import helpers ---------- */

    /** Unzips into the target dir with a zip-slip guard (no entry may escape it). */
    private void unzipInto(byte[] zipBytes, Path targetDir) {
        try {
            Files.createDirectories(targetDir);
            Path normalizedRoot = targetDir.toAbsolutePath().normalize();
            try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
                ZipEntry entry;
                boolean any = false;
                while ((entry = zip.getNextEntry()) != null) {
                    any = true;
                    Path out = normalizedRoot.resolve(entry.getName()).normalize();
                    if (!out.startsWith(normalizedRoot)) {
                        throw new BackupException("INVALID_ARCHIVE", "Archive entry escapes its folder");
                    }
                    if (entry.isDirectory()) {
                        Files.createDirectories(out);
                    } else {
                        Files.createDirectories(out.getParent());
                        try (var fileOut = Files.newOutputStream(out)) {
                            zip.transferTo(fileOut);
                        }
                    }
                    zip.closeEntry();
                }
                if (!any) {
                    throw new BackupException("INVALID_ARCHIVE", "The archive is empty");
                }
            }
        } catch (BackupException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            // ZipException and friends: the decrypted bytes are not a valid zip.
            throw new BackupException("INVALID_ARCHIVE", "The decrypted archive is not a valid backup zip", e);
        }
    }

    /**
     * A staged tree is a ClinicPro backup only if clinicpro.db exists, opens
     * as SQLite, and carries the core tables (patients / users / visits).
     * attachments/ and branding/ are optional.
     */
    private void validateBackupTree(Path dir) {
        Path db = dir.resolve("clinicpro.db");
        if (!Files.isRegularFile(db)) {
            throw new BackupException("INVALID_ARCHIVE", "The archive has no clinicpro.db");
        }
        Set<String> tables = new HashSet<>();
        try {
            Class.forName("org.sqlite.JDBC");
            try (Connection connection = DriverManager.getConnection(
                    "jdbc:sqlite:" + db.toAbsolutePath());
                 Statement statement = connection.createStatement();
                 ResultSet rs = statement.executeQuery(
                         "SELECT name FROM sqlite_master WHERE type = 'table'")) {
                while (rs.next()) {
                    tables.add(rs.getString(1));
                }
            }
        } catch (BackupException e) {
            throw e;
        } catch (Exception e) {
            throw new BackupException("INVALID_ARCHIVE", "clinicpro.db does not open as SQLite", e);
        }
        List<String> missing = new ArrayList<>();
        for (String required : List.of("patients", "users", "visits")) {
            if (!tables.contains(required)) {
                missing.add(required);
            }
        }
        if (!missing.isEmpty()) {
            throw new BackupException("INVALID_ARCHIVE",
                    "clinicpro.db is missing core tables: " + String.join(", ", missing));
        }
    }

    private void requirePassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new BackupException("PASSWORD_TOO_SHORT",
                    "The backup password must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }
    }

    private static void moveIfExists(Path from, Path to) throws IOException {
        if (Files.exists(from)) {
            Files.move(from, to);
        }
    }

    private static void deleteTree(Path root) throws IOException {
        if (!Files.exists(root)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(root)) {
            for (Path p : walk.sorted((a, b) -> b.getNameCount() - a.getNameCount()).toList()) {
                Files.deleteIfExists(p);
            }
        }
    }

    private static void deleteTreeQuietly(Path root) {
        try {
            deleteTree(root);
        } catch (IOException ignored) {
            // staging leftovers without a marker are inert
        }
    }
}
