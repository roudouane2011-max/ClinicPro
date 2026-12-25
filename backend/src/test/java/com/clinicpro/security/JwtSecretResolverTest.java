package com.clinicpro.security;

import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.Role;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * JWT secret resolution (v1.3.2): no shipped default — env var wins, else a
 * per-installation file in the data dir, generated once and re-read forever.
 * The old v1.3.1 shipped default string appears here ONLY as the attacker's
 * known key in the forgery tests; it must never come back in main code.
 */
class JwtSecretResolverTest {

    private static final String OLD_SHIPPED_DEFAULT =
            "clinicpro-local-dev-secret-key-change-me-0123456789abcdef";
    private static final String TEST_ENV_SECRET =
            "unit-test-only-env-secret-value-0123456789abcdef-not-shipped";

    private static AppUser user() {
        AppUser u = new AppUser();
        u.setId(7L);
        u.setUsername("dr.unit");
        u.setRole(Role.DOCTOR);
        return u;
    }

    private static JwtService serviceFor(Path dataDir) {
        return new JwtService(new JwtSecretResolver("", dataDir.toString()), 43_200_000L);
    }

    @Test
    void generatesSecretFileWhenNoEnvSecret(@TempDir Path dir) throws Exception {
        String secret = new JwtSecretResolver("", dir.toString()).resolveSecret();
        assertNotNull(secret);
        assertFalse(secret.isBlank());
        // 64 random bytes, Base64-encoded = 88 chars.
        assertEquals(88, secret.length());
        Path file = dir.resolve("jwt-secret");
        assertTrue(Files.isRegularFile(file), "jwt-secret must be created in the data dir");
        assertEquals(secret, Files.readString(file, StandardCharsets.UTF_8).trim());
    }

    @Test
    void secretIsStableAcrossRestarts(@TempDir Path dir) throws Exception {
        String first = new JwtSecretResolver("", dir.toString()).resolveSecret();
        Path file = dir.resolve("jwt-secret");
        // Pin the mtime to a known past instant: a second resolve must NOT
        // rewrite the file (a regenerated secret would invalidate sessions).
        FileTime pinned = FileTime.from(Instant.parse("2020-01-01T00:00:00Z"));
        Files.setLastModifiedTime(file, pinned);
        String second = new JwtSecretResolver("", dir.toString()).resolveSecret();
        assertEquals(first, second);
        assertEquals(pinned, Files.getLastModifiedTime(file));
    }

    @Test
    void envSecretTakesPrecedenceAndCreatesNoFile(@TempDir Path dir) {
        String resolved = new JwtSecretResolver(TEST_ENV_SECRET, dir.toString()).resolveSecret();
        assertEquals(TEST_ENV_SECRET, resolved);
        assertFalse(Files.exists(dir.resolve("jwt-secret")),
                "no secret file may be created when the env secret is set");
    }

    @Test
    void blankEnvSecretFallsBackToTheFile(@TempDir Path dir) {
        String resolved = new JwtSecretResolver("   ", dir.toString()).resolveSecret();
        assertEquals(88, resolved.length());
        assertTrue(Files.isRegularFile(dir.resolve("jwt-secret")));
    }

    @Test
    void differentDataDirsGetDifferentSecrets(@TempDir Path dirA, @TempDir Path dirB) {
        JwtService a = serviceFor(dirA);
        JwtService b = serviceFor(dirB);
        String tokenFromA = a.generateToken(user());
        assertEquals("dr.unit", a.validateAndGetUsername(tokenFromA));
        assertNull(b.validateAndGetUsername(tokenFromA),
                "a token from installation A must not validate on installation B");
        assertNotEquals(new JwtSecretResolver("", dirA.toString()).resolveSecret(),
                new JwtSecretResolver("", dirB.toString()).resolveSecret());
    }

    @Test
    void tokenSignedWithTheOldShippedDefaultIsRejected(@TempDir Path dir) {
        JwtService service = serviceFor(dir);
        SecretKey oldKey = Keys.hmacShaKeyFor(OLD_SHIPPED_DEFAULT.getBytes(StandardCharsets.UTF_8));
        Date now = new Date();
        String forged = Jwts.builder()
                .subject("dr.unit")
                .claim("uid", 7L)
                .claim("role", "DOCTOR")
                .issuedAt(now)
                .expiration(new Date(now.getTime() + 3_600_000L))
                .signWith(oldKey)
                .compact();
        assertNull(service.validateAndGetUsername(forged),
                "the old shipped default must never validate again");
        // Control: the service's own token does validate.
        assertEquals("dr.unit", service.validateAndGetUsername(service.generateToken(user())));
    }
}
