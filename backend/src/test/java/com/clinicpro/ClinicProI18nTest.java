package com.clinicpro;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Item 9 — full French UI (spec §6 acceptance 5): the whole interface must be
 * sound in Arabic RTL and in French, and the prints sound in both languages.
 *
 * PROOF STRATEGY (declared): the UI is driven by one I18N map in app.js
 * (ar/fr, applied by applyLang) plus bilingual server-rendered print pages.
 * This test reads the SHIPPED static files from the classpath and asserts:
 *  (a) the ar and fr key sets are identical — no key renders Arabic in
 *      French mode because its fr value is missing;
 *  (b) no fr value contains an Arabic character (a copy-paste miss);
 *  (c) every fr value is non-empty;
 *  (d) every data-i18n / data-i18n-placeholder key in index.html and every
 *      literal t('key') call in app.js exists in both maps (dynamic keys
 *      built by concatenation, e.g. 'status'+..., are asserted explicitly);
 *  (e) applyLang sets document.title from the map (the one static-Arabic
 *      title found by the Item 9 audit).
 * Keys are extracted from the map regions AFTER string literals are stripped,
 * so words inside values (e.g. "Attention :" in a French sentence) are never
 * mistaken for keys, and several keys on one source line are all found.
 * Print pages are bilingual by construction (Arabic label + French twin on
 * every line) and are covered by ClinicProPrescriptionTest / ClinicProLuxeTest
 * / ClinicProCashTest content assertions.
 */
class ClinicProI18nTest {

    // Literal t('key') calls; the lookbehind excludes createElement('div'),
    // set('cf-...'), get('...') and friends (the 't' of another identifier).
    private static final Pattern T_CALL =
            Pattern.compile("(?<![A-Za-z])t\\('([A-Za-z0-9_]+)'\\)");
    private static final Pattern DATA_I18N =
            Pattern.compile("data-i18n(?:-placeholder)?=\"([^\"]+)\"");
    private static final Pattern KEY_IN_STRIPPED =
            Pattern.compile("([A-Za-z][A-Za-z0-9_]*)\\s*:");
    // ONE combined pattern (not two passes): a French value like
    // "Nom d'utilisateur" carries an apostrophe inside double quotes, and
    // stripping single-quoted strings first would swallow the following key.
    private static final Pattern STRING_LITERAL =
            Pattern.compile("'(?:[^'\\\\]|\\\\.)*'|\"(?:[^\"\\\\]|\\\\.)*\"");

    private String readStatic(String path) throws Exception {
        try (InputStream in = getClass().getResourceAsStream(path)) {
            assertTrue(in != null, "missing static resource: " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** Map keys of a region, with string literals blanked so value words are ignored. */
    private Set<String> keysOf(String region) {
        String stripped = STRING_LITERAL.matcher(region).replaceAll("''");
        Set<String> keys = new HashSet<>();
        Matcher m = KEY_IN_STRIPPED.matcher(stripped);
        while (m.find()) {
            keys.add(m.group(1));
        }
        return keys;
    }

    @Test
    void i18nMapsAreCompleteAndFrench() throws Exception {
        String js = readStatic("/static/js/app.js");
        int arStart = js.indexOf("  ar: {");
        int frStart = js.indexOf("  fr: {");
        assertTrue(arStart > 0 && frStart > arStart, "I18N maps not found");
        int i18nEnd = js.indexOf("\n};", frStart);
        assertTrue(i18nEnd > frStart, "I18N object end not found");
        // Regions start AFTER the "ar: {"/"fr: {" header lines.
        String arRegion = js.substring(arStart + "  ar: {".length(), frStart);
        String frRegion = js.substring(frStart + "  fr: {".length(), i18nEnd);

        Set<String> arKeys = keysOf(arRegion);
        Set<String> frKeys = keysOf(frRegion);
        assertFalse(arKeys.isEmpty(), "no ar keys parsed");
        assertEquals(arKeys, frKeys,
                "ar/fr key sets must be identical (missing fr = Arabic shown in French mode)");

        // (b) no Arabic character anywhere in the fr map values.
        for (int i = 0; i < frRegion.length(); i++) {
            char c = frRegion.charAt(i);
            assertFalse(c >= '\u0600' && c <= '\u06FF',
                    "Arabic character in fr map at offset " + i);
        }

        // (c) every fr value is non-empty. The nested moduleNames object is
        // checked separately (its four values are plain strings, not keys).
        String frNoModules = frRegion.replaceAll("moduleNames:\\s*\\{[^}]*\\}", "moduleNames: {}");
        for (String key : frKeys) {
            if (key.equals("moduleNames")
                    || key.equals("CORE") || key.equals("DENTAL")
                    || key.equals("BOOKING_COMMS") || key.equals("SPECIALTIES")) {
                continue; // nested moduleNames values, checked below
            }
            Pattern valuePat = Pattern.compile(
                    Pattern.quote(key) + "\\s*:\\s*(['\"])(.*?)\\1");
            Matcher vm = valuePat.matcher(frNoModules);
            assertTrue(vm.find(), "no fr value found for key " + key);
            assertFalse(vm.group(2).trim().isEmpty(), "empty fr value for key " + key);
        }
        assertTrue(frRegion.contains("CORE: 'Noyau'"), "moduleNames fr value missing");

        // (d) every key the UI actually asks for exists in both maps.
        String html = readStatic("/static/index.html");
        Set<String> used = new HashSet<>();
        Matcher dm = DATA_I18N.matcher(html);
        while (dm.find()) {
            used.add(dm.group(1));
        }
        Matcher tm = T_CALL.matcher(js.substring(i18nEnd));
        while (tm.find()) {
            used.add(tm.group(1));
        }
        // Dynamic keys built by concatenation in the code.
        used.add("statusBooked");
        used.add("statusWaiting");
        used.add("statusInConsult");
        used.add("statusDone");
        used.add("statusNoShow");
        used.add("statusCancelled");
        used.add("backupKindAUTO");
        used.add("backupKindMANUAL");
        used.add("backupKindEXPORT");
        used.add("backupKindIMPORT");
        for (String key : used) {
            assertTrue(arKeys.contains(key), "key used by UI but missing in ar: " + key);
            assertTrue(frKeys.contains(key), "key used by UI but missing in fr: " + key);
        }

        // (e) the browser tab title follows the language.
        assertTrue(js.contains("document.title = 'ClinicPro — ' + t('clinic')"),
                "applyLang must set document.title from the i18n map");

        // (f) boot() with a stored token applies the user's own language,
        // like the login form does — otherwise a returning French user
        // reopens the app in Arabic until they log out and back in.
        int bootStart = js.indexOf("async function boot()");
        int authStart = js.indexOf("/* ---------- Auth ---------- */", bootStart);
        assertTrue(bootStart > 0 && authStart > bootStart, "boot() not found");
        String bootBody = js.substring(bootStart, authStart);
        assertTrue(bootBody.contains("state.user.language"),
                "boot() must apply the user's language on a token boot");
    }
}
