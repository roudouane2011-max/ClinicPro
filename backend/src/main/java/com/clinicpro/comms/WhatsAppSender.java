package com.clinicpro.comms;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

/**
 * WhatsApp Cloud API sender (Phase 3, Item C2, spec §2: «إرسال من الخادم
 * فقط»). Sends an APPROVED template message through the Meta Graph API:
 * POST {api-base}/{phoneNumberId}/messages with the clinic's access token
 * as a Bearer header. The token travels ONLY in that header — it is never
 * placed in the body, an error summary, or a log line.
 *
 * TEMPLATE PARAMETER CONTRACT (fixed, documented for the clinic's template
 * author): the body parameters are positional —
 *   CONFIRMATION / REMINDER: {{1}} patient full name, {{2}} clinic name,
 *                            {{3}} date dd/MM/yyyy, {{4}} time HH:MM.
 *   DELAY:                   {{1}} patient full name, {{2}} clinic name,
 *                            {{3}} delay text (free text, e.g. «30 دقيقة»).
 * The api-base is an app property (clinicpro.wa.api-base) so tests can
 * point it at a local stub; production uses graph.facebook.com.
 */
@Component
public class WhatsAppSender {

    /** Outcome of one send attempt. errorSummary NEVER contains the token. */
    public record SendResult(boolean ok, String providerMessageId, String errorSummary) {
        static SendResult sent(String providerMessageId) {
            return new SendResult(true, providerMessageId, null);
        }

        static SendResult failed(String errorSummary) {
            return new SendResult(false, null, errorSummary);
        }
    }

    private final String apiBase;
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public WhatsAppSender(@Value("${clinicpro.wa.api-base:https://graph.facebook.com/v21.0}") String apiBase) {
        this.apiBase = apiBase.replaceAll("/+$", "");
    }

    /** The exact JSON body posted to Graph — kept separate so tests can assert its shape. */
    public String buildPayload(String toInternational, String templateName, String languageCode,
                               List<String> params) {
        ObjectNode root = mapper.createObjectNode();
        root.put("messaging_product", "whatsapp");
        root.put("to", toInternational);
        root.put("type", "template");
        ObjectNode template = root.putObject("template");
        template.put("name", templateName);
        template.putObject("language").put("code", languageCode);
        if (params != null && !params.isEmpty()) {
            ArrayNode components = template.putArray("components");
            ObjectNode body = components.addObject();
            body.put("type", "body");
            ArrayNode parameters = body.putArray("parameters");
            for (String param : params) {
                parameters.addObject().put("type", "text").put("text", param == null ? "" : param);
            }
        }
        try {
            return mapper.writeValueAsString(root);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("cannot build WhatsApp payload", e);
        }
    }

    public SendResult send(String phoneNumberId, String accessToken, String toInternational,
                           String templateName, String languageCode, List<String> params) {
        String payload = buildPayload(toInternational, templateName, languageCode, params);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(apiBase + "/" + phoneNumberId + "/messages"))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + accessToken)
                .POST(HttpRequest.BodyPublishers.ofString(payload))
                .build();
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200) {
                JsonNode id = mapper.readTree(response.body())
                        .path("messages").path(0).path("id");
                if (id.isTextual()) {
                    return SendResult.sent(id.asText());
                }
                return SendResult.failed("WA UNEXPECTED_RESPONSE");
            }
            return SendResult.failed(graphError(response.statusCode(), response.body()));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return SendResult.failed("WA NETWORK: interrupted");
        } catch (Exception e) {
            // The exception message can carry the URL (phone number id — not a
            // secret) but never the token, which lives only in the header.
            return SendResult.failed("WA NETWORK: " + e.getClass().getSimpleName()
                    + ": " + String.valueOf(e.getMessage()));
        }
    }

    /** «WA {code}: {Graph message}», or «WA HTTP {status}» when the body is not a Graph error. */
    private String graphError(int status, String body) {
        try {
            JsonNode error = mapper.readTree(body).path("error");
            if (error.path("code").isNumber()) {
                return "WA " + error.path("code").asInt() + ": " + error.path("message").asText("");
            }
        } catch (Exception ignored) {
            // fall through to the plain HTTP form
        }
        return "WA HTTP " + status;
    }
}
