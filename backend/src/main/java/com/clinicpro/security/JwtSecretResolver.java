package com.clinicpro.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Resolves the JWT signing secret (post-plan security fix, v1.3.2).
 *
 * Up to v1.3.1 the app shipped ONE default secret in application.yml — the
 * same known string in every installation, extractable from the jar, so
 * anyone holding the jar could forge a token for any clinic still running
 * the default. There is no shipped default any more. Resolution order:
 *
 *   1. the CLINICPRO_JWT_SECRET environment variable (the
 *      clinicpro.jwt.secret property) when non-blank — hosted deployments
 *      keep full control and no file is read or written;
 *   2. otherwise a per-installation secret file named "jwt-secret" in the
 *      app data dir (clinicpro.data-dir — the same @Value resolution the
 *      rest of the app uses): read (trimmed) when present and non-empty;
 *      generated — 64 bytes from SecureRandom, Base64-encoded — and written
 *      on first boot otherwise.
 *
 * The file is installation identity, NOT data: the backup unit is exactly
 * clinicpro.db + attachments/ + branding/, so the secret never enters a
 * backup and a restore never touches it (sessions do not survive a machine
 * move either way). Deleting the file only logs everyone out: a fresh
 * secret is generated on the next boot.
 *
 * Failure behaviour: an unreadable/unwritable secret file fails the boot
 * fast with a message naming the PATH — the app never falls back to any
 * constant, and the secret VALUE is never logged anywhere.
 */
@Component
public class JwtSecretResolver {

    private static final Logger log = LoggerFactory.getLogger(JwtSecretResolver.class);

    static final String SECRET_FILE_NAME = "jwt-secret";
    private static final int SECRET_BYTES = 64;

    private final String configuredSecret;
    private final Path dataDir;

    public JwtSecretResolver(@Value("${clinicpro.jwt.secret:}") String configuredSecret,
                             @Value("${clinicpro.data-dir:./data}") String dataDir) {
        this.configuredSecret = configuredSecret;
        this.dataDir = Path.of(dataDir);
    }

    /** The effective signing secret. Never returns blank; fails fast on IO errors. */
    public String resolveSecret() {
        if (configuredSecret != null && !configuredSecret.isBlank()) {
            return configuredSecret;
        }
        Path file = dataDir.resolve(SECRET_FILE_NAME);
        try {
            if (Files.isRegularFile(file)) {
                String existing = Files.readString(file, StandardCharsets.UTF_8).trim();
                if (!existing.isEmpty()) {
                    return existing;
                }
            }
            byte[] random = new byte[SECRET_BYTES];
            new SecureRandom().nextBytes(random);
            String generated = Base64.getEncoder().encodeToString(random);
            Files.createDirectories(dataDir);
            Files.writeString(file, generated, StandardCharsets.UTF_8);
            log.info("Generated a per-installation JWT signing secret at {}", file.toAbsolutePath());
            return generated;
        } catch (IOException e) {
            throw new IllegalStateException(
                    "Cannot read or create the JWT secret file at " + file.toAbsolutePath()
                            + " (" + e.getMessage() + "). Fix the data-directory permissions"
                            + " or set the CLINICPRO_JWT_SECRET environment variable.", e);
        }
    }
}
