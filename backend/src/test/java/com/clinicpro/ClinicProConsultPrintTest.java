package com.clinicpro;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Phase 4, Item S3 — the consultation print is FRONTEND-ONLY (rendered in
 * app.js from the doctor-only GET endpoints), so the hard exclusion rule
 * «the patient's secretNotes NEVER print» is guarded here at the source
 * seam, the same static-file strategy as ClinicProI18nTest: the print
 * builder region of the shipped app.js must not reference secretNotes at
 * all, must read the module-gated filled-sheets endpoint, and the print
 * button must exist in the consultation view. The behavioural proof
 * (a distinctive secret string absent from the actually generated
 * document) runs in the S3 live acceptance.
 */
class ClinicProConsultPrintTest {

    private String readStatic(String path) throws Exception {
        try (InputStream in = getClass().getResourceAsStream(path)) {
            assertTrue(in != null, "missing static resource: " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void printBuilderNeverReadsSecretNotes() throws Exception {
        String js = readStatic("/static/js/app.js");
        int start = js.indexOf("async function buildConsultationPrintHtml()");
        assertTrue(start >= 0, "buildConsultationPrintHtml missing from app.js");
        int end = js.indexOf("async function printConsultation()", start);
        assertTrue(end > start, "printConsultation missing after the builder");
        String builder = js.substring(start, end);
        assertFalse(builder.contains("secretNotes"),
                "the consultation print builder must never read secretNotes");
        assertTrue(builder.contains("/api/consultations/"),
                "the print must read the filled sheets from the gated endpoint");
        assertTrue(builder.contains("/sheets"),
                "the print must read the filled sheets endpoint");
        assertTrue(builder.contains("/api/admin/settings"),
                "the print header must come from the doctor-only clinic settings");
    }

    @Test
    void printButtonExistsInConsultationView() throws Exception {
        String html = readStatic("/static/index.html");
        assertTrue(html.contains("id=\"consult-print-btn\""),
                "the consultation view must carry the print button");
        assertTrue(html.contains("data-i18n=\"printConsultation\""),
                "the print button label must be i18n-driven");
    }
}
