package com.clinicpro.comms;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Generic SMS gateway sender (Phase 3, Item C2, spec §2: «SMS قناة
 * احتياطية»). THE GATEWAY CONTRACT (documented for whoever configures a
 * provider): the app POSTs JSON to the configured sms_api_url with header
 * «Authorization: Bearer {sms_api_key}» and body
 *   {"to": "<international digits>", "from": "<sms_sender_id>", "text": "..."}
 * ANY HTTP 2xx answer means the gateway accepted the message (SENT); the
 * gateway's own delivery receipts are out of scope. The API key travels
 * ONLY in the header — never in the body, an error summary, or a log line.
 */
@Component
public class SmsSender {

    /** Outcome of one send attempt. errorSummary NEVER contains the API key. */
    public record SendResult(boolean ok, String errorSummary) {
        static SendResult sent() {
            return new SendResult(true, null);
        }

        static SendResult failed(String errorSummary) {
            return new SendResult(false, errorSummary);
        }
    }

    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    /** The exact JSON body posted to the gateway — kept separate so tests can assert its shape. */
    public String buildBody(String toInternational, String senderId, String text) {
        ObjectNode root = mapper.createObjectNode();
        root.put("to", toInternational);
        root.put("from", senderId == null ? "" : senderId);
        root.put("text", text == null ? "" : text);
        try {
            return mapper.writeValueAsString(root);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("cannot build SMS body", e);
        }
    }

    public SendResult send(String apiUrl, String apiKey, String toInternational,
                           String senderId, String text) {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(apiUrl))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(buildBody(toInternational, senderId, text)))
                .build();
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                return SendResult.sent();
            }
            // Code only: a gateway error body is untrusted content and could
            // echo anything — it never lands in the log.
            return SendResult.failed("SMS HTTP " + response.statusCode());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return SendResult.failed("SMS NETWORK: interrupted");
        } catch (Exception e) {
            return SendResult.failed("SMS NETWORK: " + e.getClass().getSimpleName()
                    + ": " + String.valueOf(e.getMessage()));
        }
    }
}
