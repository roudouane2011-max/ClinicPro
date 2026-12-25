package com.clinicpro.backup;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.stream.Stream;

/**
 * Restore-on-start (Item 8): the second half of the import flow.
 *
 * Importing a backup NEVER touches the live database while the app runs.
 * BackupService only decrypts + validates the archive and stages its tree
 * under {@code <dataDir>/restore-pending/} with a marker file. On the NEXT
 * start, {@link ClinicProApplication#main} calls
 * {@link #applyPendingRestore(Path)} BEFORE Spring opens the database, and
 * this class performs the swap with plain java.nio only:
 *
 *   1. the CURRENT data unit (clinicpro.db + attachments/ + branding/) is
 *      moved to {@code <dataDir>/pre-restore-backup-yyyyMMdd-HHmmss/} — a
 *      safety copy that is NEVER auto-deleted, so a mistaken restore is
 *      itself recoverable by hand;
 *   2. the staged tree moves into place;
 *   3. the pending directory (marker included) is removed.
 *
 * Contract: this method NEVER throws. Any failure leaves the current data
 * untouched (a best-effort roll-back moves the safety copy back when the
 * swap failed half-way) and is reported loudly on stderr — the app must
 * always be able to start on its existing data.
 */
public final class RestoreOnStart {

    /** Directory (inside the data root) holding a staged restore. */
    public static final String PENDING_DIR_NAME = "restore-pending";
    /** Marker file inside the pending directory: its presence arms the swap. */
    public static final String MARKER_FILE_NAME = "RESTORE_PENDING.txt";
    /** Prefix of the safety copies kept next to the live data. */
    public static final String SAFETY_PREFIX = "pre-restore-backup-";

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    /** The data unit: exactly what a backup archive contains. */
    private static final String[] UNIT_FILES = {"clinicpro.db", "clinicpro.db-wal", "clinicpro.db-shm"};
    private static final String[] UNIT_DIRS = {"attachments", "branding"};

    private RestoreOnStart() {
    }

    /** Data-dir resolution identical to the app property clinicpro.data-dir. */
    public static Path resolveDataDir() {
        String env = System.getenv("CLINICPRO_DATA_DIR");
        if (env != null && !env.isBlank()) {
            return Path.of(env);
        }
        return Path.of("./data");
    }

    /**
     * Applies a staged restore if one is armed.
     *
     * @return true when a restore was applied, false when none was pending
     *         (or the swap failed and the live data was left untouched).
     */
    public static boolean applyPendingRestore(Path dataDir) {
        PrintStream err = System.err;
        try {
            Path pending = dataDir.resolve(PENDING_DIR_NAME);
            if (!Files.isDirectory(pending) || !Files.isRegularFile(pending.resolve(MARKER_FILE_NAME))) {
                return false; // nothing staged — the normal start path
            }
            if (!Files.isRegularFile(pending.resolve("clinicpro.db"))) {
                err.println("[ClinicPro] RESTORE ABORTED: staged restore has no clinicpro.db — live data untouched.");
                return false;
            }
            Path safety = dataDir.resolve(SAFETY_PREFIX + LocalDateTime.now().format(TS));
            int n = 2;
            while (Files.exists(safety)) {
                safety = dataDir.resolve(SAFETY_PREFIX + LocalDateTime.now().format(TS) + "-" + n++);
            }
            Files.createDirectories(safety);
            boolean currentMovedAside = false;
            try {
                // Phase 1: current unit -> safety copy.
                for (String f : UNIT_FILES) {
                    moveIfExists(dataDir.resolve(f), safety.resolve(f));
                }
                for (String d : UNIT_DIRS) {
                    moveIfExists(dataDir.resolve(d), safety.resolve(d));
                }
                currentMovedAside = true;
                // Phase 2: staged unit -> live place.
                for (String f : UNIT_FILES) {
                    moveIfExists(pending.resolve(f), dataDir.resolve(f));
                }
                for (String d : UNIT_DIRS) {
                    moveIfExists(pending.resolve(d), dataDir.resolve(d));
                }
            } catch (IOException swapFailure) {
                err.println("[ClinicPro] RESTORE FAILED mid-swap: " + swapFailure);
                if (currentMovedAside) {
                    // Best-effort roll-back: put the safety copy back so the
                    // clinic starts on the data it had before the restore.
                    try {
                        for (String f : UNIT_FILES) {
                            moveIfExists(safety.resolve(f), dataDir.resolve(f));
                        }
                        for (String d : UNIT_DIRS) {
                            moveIfExists(safety.resolve(d), dataDir.resolve(d));
                        }
                        err.println("[ClinicPro] Roll-back done: previous data restored from " + safety);
                    } catch (IOException rollbackFailure) {
                        err.println("[ClinicPro] ROLL-BACK FAILED: " + rollbackFailure
                                + " — manual recovery: copy the contents of " + safety
                                + " back into " + dataDir);
                    }
                }
                return false;
            }
            deleteTreeQuietly(pending);
            System.out.println("[ClinicPro] Restore applied on start. Previous data kept at " + safety);
            return true;
        } catch (Throwable t) {
            // Never fatal: starting on the existing data always wins.
            err.println("[ClinicPro] RESTORE PRE-STEP ERROR (live data untouched): " + t);
            return false;
        }
    }

    private static void moveIfExists(Path from, Path to) throws IOException {
        if (Files.exists(from)) {
            Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void deleteTreeQuietly(Path root) {
        try (Stream<Path> walk = Files.walk(root)) {
            walk.sorted((a, b) -> b.getNameCount() - a.getNameCount())
                    .forEach(p -> {
                        try {
                            Files.deleteIfExists(p);
                        } catch (IOException ignored) {
                            // leftover staging files are inert without the marker
                        }
                    });
        } catch (IOException ignored) {
            // same: inert leftovers
        }
    }
}
