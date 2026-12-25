package com.clinicpro;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeAll;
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

import javax.crypto.SecretKey;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Date;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end boot behaviour of the v1.3.2 JWT secret fix: a fresh data dir
 * gets its own generated jwt-secret on boot, login works on it, and a token
 * forged with the OLD shipped default secret is refused with 401.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:sqlite:${java.io.tmpdir}/clinicpro-jwt-test.db",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "clinicpro.data-dir=${java.io.tmpdir}/clinicpro-jwt-test-data"
})
class ClinicProJwtSecretTest {

    private static final String OLD_SHIPPED_DEFAULT =
            "clinicpro-local-dev-secret-key-change-me-0123456789abcdef";
    private static final Path DATA_DIR =
            Path.of(System.getProperty("java.io.tmpdir"), "clinicpro-jwt-test-data");
    private static final Path DB_FILE =
            Path.of(System.getProperty("java.io.tmpdir"), "clinicpro-jwt-test.db");

    @Autowired
    MockMvc mockMvc;

    private final ObjectMapper mapper = new ObjectMapper();
    private static String doctorToken;

    @BeforeAll
    static void wipeSuiteState() throws Exception {
        // Runs before the context boots: a genuine first boot for this suite.
        if (Files.exists(DATA_DIR)) {
            try (Stream<Path> walk = Files.walk(DATA_DIR)) {
                walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                    try { Files.deleteIfExists(p); } catch (Exception ignored) { /* best effort */ }
                });
            }
        }
        Files.deleteIfExists(DB_FILE);
    }

    @Test
    @Order(1)
    void secretFileCreatedInDataDirOnFirstBoot() throws Exception {
        Path file = DATA_DIR.resolve("jwt-secret");
        assertTrue(Files.isRegularFile(file), "boot must generate the per-installation jwt-secret");
        String content = Files.readString(file, StandardCharsets.UTF_8).trim();
        assertTrue(content.length() >= 64, "generated secret must be long enough for HS256");
    }

    @Test
    @Order(2)
    void setupAndLoginIssueAWorkingToken() throws Exception {
        mockMvc.perform(get("/api/setup/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.setupRequired").value(true));
        mockMvc.perform(post("/api/setup/first-doctor")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dr.jwt\",\"password\":\"JwtPass123\",\"fullName\":\"Dr Jwt\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dr.jwt\",\"password\":\"JwtPass123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode node = mapper.readTree(login.getResponse().getContentAsString());
        doctorToken = node.get("token").asText();
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("dr.jwt"));
    }

    @Test
    @Order(3)
    void forgedTokenWithOldShippedDefaultGets401() throws Exception {
        SecretKey oldKey = Keys.hmacShaKeyFor(OLD_SHIPPED_DEFAULT.getBytes(StandardCharsets.UTF_8));
        Date now = new Date();
        String forged = Jwts.builder()
                .subject("dr.jwt")
                .claim("uid", 1L)
                .claim("role", "DOCTOR")
                .issuedAt(now)
                .expiration(new Date(now.getTime() + 3_600_000L))
                .signWith(oldKey)
                .compact();
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + forged))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Order(4)
    void shippedApplicationYmlHasNoDefaultSecret() throws Exception {
        String yml;
        try (InputStream in = getClass().getResourceAsStream("/application.yml")) {
            yml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertFalse(yml.contains(OLD_SHIPPED_DEFAULT), "the old default must be gone from the shipped yml");
        assertFalse(yml.contains("change-me"), "no change-me placeholder may ship");
        assertTrue(yml.contains("secret: ${CLINICPRO_JWT_SECRET:}"),
                "the jwt secret must default to EMPTY (env or per-install file)");
    }
}
