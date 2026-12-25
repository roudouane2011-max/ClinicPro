package com.clinicpro;

import com.clinicpro.comms.MessageService;
import com.clinicpro.comms.PhoneNumbers;
import com.clinicpro.comms.SmsSender;
import com.clinicpro.comms.WhatsAppSender;
import com.clinicpro.domain.MessageLog;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Phase 3, Item C2 — pure unit tests (no Spring, no network): the exact
 * WhatsApp template payload shape and parameter ORDER (the contract the
 * clinic's approved templates are authored against), the generic SMS
 * gateway body, phone normalization to international digits, the fixed
 * Arabic SMS patterns, and the error-summary sanitizer that keeps secrets
 * out of the message log.
 */
class CommsPayloadTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final WhatsAppSender whatsApp = new WhatsAppSender("http://stub.invalid");
    private final SmsSender sms = new SmsSender();

    @Test
    void whatsAppPayloadShapeAndParamOrder() throws Exception {
        String json = whatsApp.buildPayload("213550123456", "tpl_delay", "fr",
                List.of("Amina Benali", "عيادة النور", "30 دقيقة"));
        JsonNode root = mapper.readTree(json);
        assertEquals("whatsapp", root.get("messaging_product").asText());
        assertEquals("213550123456", root.get("to").asText());
        assertEquals("template", root.get("type").asText());
        JsonNode template = root.get("template");
        assertEquals("tpl_delay", template.get("name").asText());
        assertEquals("fr", template.get("language").get("code").asText());
        JsonNode params = template.get("components").get(0).get("parameters");
        assertEquals(3, params.size());
        assertEquals("text", params.get(0).get("type").asText());
        assertEquals("Amina Benali", params.get(0).get("text").asText());
        assertEquals("عيادة النور", params.get(1).get("text").asText());
        assertEquals("30 دقيقة", params.get(2).get("text").asText());
    }

    @Test
    void whatsAppPayloadWithoutParamsOmitsComponents() throws Exception {
        JsonNode root = mapper.readTree(
                whatsApp.buildPayload("213550123456", "tpl_plain", "ar", List.of()));
        assertFalse(root.get("template").has("components"));
    }

    @Test
    void smsBodyShape() throws Exception {
        JsonNode root = mapper.readTree(sms.buildBody("213550123456", "CLINIC", "نص الرسالة"));
        assertEquals("213550123456", root.get("to").asText());
        assertEquals("CLINIC", root.get("from").asText());
        assertEquals("نص الرسالة", root.get("text").asText());
        assertEquals(3, root.size());
    }

    @Test
    void phoneNormalizationToInternational() {
        assertEquals("213550123456", PhoneNumbers.toInternational("0550123456"));
        assertEquals("213550123456", PhoneNumbers.toInternational("0550 12 34 56"));
        assertEquals("213550123456", PhoneNumbers.toInternational("+213550123456"));
        assertEquals("213550123456", PhoneNumbers.toInternational("00213550123456"));
        assertEquals("213550123456", PhoneNumbers.toInternational("213550123456"));
        assertEquals("213661234567", PhoneNumbers.toInternational("0661234567"));
        assertNull(PhoneNumbers.toInternational("123"));
        assertNull(PhoneNumbers.toInternational("021234567")); // landline: not a mobile
        assertNull(PhoneNumbers.toInternational(null));
        assertNull(PhoneNumbers.toInternational(""));
    }

    @Test
    void smsTextPatterns() {
        List<String> params = List.of("Amina Benali", "عيادة النور", "23/11/2026", "09:30");
        assertEquals("تم تأكيد موعدك عند عيادة النور يوم 23/11/2026 على الساعة 09:30",
                MessageService.renderSmsText(MessageLog.Kind.CONFIRMATION, params));
        assertEquals("تذكير: موعدك عند عيادة النور يوم 23/11/2026 على الساعة 09:30",
                MessageService.renderSmsText(MessageLog.Kind.REMINDER, params));
        // Item C3 pattern: param 2 is the composed delay text («حوالي {m} دقيقة»).
        assertEquals("نعتذر عن التأخير: موعدك عند عيادة النور سيتأخر حوالي 30 دقيقة",
                MessageService.renderSmsText(MessageLog.Kind.DELAY,
                        List.of("Amina Benali", "عيادة النور", "حوالي 30 دقيقة")));
        assertEquals("رسالة تجريبية من ClinicPro: نظام الرسائل يعمل بشكل صحيح",
                MessageService.renderSmsText(MessageLog.Kind.TEST,
                        List.of("مريض تجريبي", "", "23/11/2026", "09:30")));
    }

    @Test
    void sanitizeMasksSecretsAndTruncates() {
        String out = MessageService.sanitize(
                "provider echoed FAKE-TOKEN-abcdef-9876 back", "FAKE-TOKEN-abcdef-9876");
        assertFalse(out.contains("FAKE-TOKEN"));
        assertTrue(out.contains("***"));
        String longText = "x".repeat(300);
        assertEquals(255, MessageService.sanitize(longText).length());
        assertNull(MessageService.sanitize(null, "whatever"));
    }
}
