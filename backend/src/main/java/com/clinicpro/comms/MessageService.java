package com.clinicpro.comms;

import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.MessageLog;
import com.clinicpro.domain.Patient;
import com.clinicpro.domain.Visit;
import com.clinicpro.repo.MessageLogRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * The single send path for every patient message (Phase 3, Item C2). It
 * ALWAYS writes the message_log row first (QUEUED), then checks the channel
 * is enabled + configured — an unconfigured or disabled channel produces a
 * FAILED row with a clear code and NO network call — then attempts the send
 * and records the outcome on the same row.
 *
 * Failure codes: WA_DISABLED / SMS_DISABLED (channel toggle off),
 * NOT_CONFIGURED (toggle on but credentials/template/url missing),
 * otherwise the sender's provider summary («WA 190: …», «SMS HTTP 500»,
 * «WA NETWORK: …»). Every summary passes through sanitize(): any configured
 * secret appearing in it is masked and it is truncated to the column width,
 * so a credential can never land in the log, an API response, or a test.
 *
 * SMS TEXTS are rendered here from fixed ARABIC patterns (one language in
 * this item, stated): the parameter list follows the same contract as the
 * WhatsApp templates — [name, clinic, date, time], DELAY [name, clinic,
 * delayText] with delayText = «حوالي {minutes} دقيقة» (Item C3). A blank
 * clinic name falls back to «ClinicPro».
 *
 * Item C3 adds {@link #sendWithFallback}: the spec's channel order made
 * concrete — WhatsApp first when usable, SMS as the FALLBACK channel when
 * WhatsApp is unusable or its send FAILED, and exactly one FAILED row
 * (error NO_CHANNEL_CONFIGURED) when neither channel can be attempted.
 */
@Service
public class MessageService {

    private final MessageLogRepository messageLogRepository;
    private final CommsConfig config;
    private final WhatsAppSender whatsAppSender;
    private final SmsSender smsSender;

    public MessageService(MessageLogRepository messageLogRepository, CommsConfig config,
                          WhatsAppSender whatsAppSender, SmsSender smsSender) {
        this.messageLogRepository = messageLogRepository;
        this.config = config;
        this.whatsAppSender = whatsAppSender;
        this.smsSender = smsSender;
    }

    /**
     * Sends one message and returns its completed log row.
     *
     * @throws CommsException 400 INVALID_PHONE when the number is not an
     *                        Algerian mobile (no row is written in that case)
     */
    public MessageLog send(AppUser actor, Patient patient, Visit visit,
                           MessageLog.Channel channel, MessageLog.Kind kind,
                           String phoneRaw, List<String> params) {
        String to = PhoneNumbers.toInternational(phoneRaw);
        if (to == null) {
            throw new CommsException(400, "INVALID_PHONE");
        }
        List<String> safeParams = params == null ? List.of() : params;

        MessageLog row = new MessageLog();
        row.setPatient(patient);
        row.setVisit(visit);
        row.setChannel(channel);
        row.setKind(kind);
        row.setRecipientPhone(to);
        row.setParamsSummary(String.join(" | ", safeParams));
        row.setStatus(MessageLog.Status.QUEUED);
        row.setCreatedBy(actor != null ? actor.getId() : null);
        row.setCreatedAt(LocalDateTime.now());
        row = messageLogRepository.save(row);

        return channel == MessageLog.Channel.WHATSAPP
                ? sendWhatsApp(row, to, kind, safeParams)
                : sendSms(row, to, kind, safeParams);
    }

    /* ---------- Item C3: the fallback chain ---------- */

    /** WhatsApp can actually be attempted: toggle on + phone id + token + the kind's template set. */
    public boolean whatsAppUsable(MessageLog.Kind kind) {
        return config.enabled(CommsConfig.WA_ENABLED)
                && !config.get(CommsConfig.WA_PHONE_NUMBER_ID).isBlank()
                && !config.get(CommsConfig.WA_ACCESS_TOKEN).isBlank()
                && !config.templateFor(kind).isBlank();
    }

    /** SMS can actually be attempted: toggle on + gateway url + key set. */
    public boolean smsUsable() {
        return config.enabled(CommsConfig.SMS_ENABLED)
                && !config.get(CommsConfig.SMS_API_URL).isBlank()
                && !config.get(CommsConfig.SMS_API_KEY).isBlank();
    }

    /**
     * Sends through the fallback chain and returns every log row created
     * (1–2, in attempt order):
     *  - WhatsApp usable → attempt it; SENT ends the chain (1 row).
     *  - WhatsApp unusable OR its send FAILED → SMS attempted when usable
     *    (the FAILED WhatsApp row stays in the log — it really happened).
     *  - NEITHER channel usable → exactly ONE row: channel WHATSAPP,
     *    status FAILED, error NO_CHANNEL_CONFIGURED, and no network call.
     * The SMS text is the fixed pattern rendered from the same params
     * (the C2 contract), so both channels carry the same content.
     *
     * @throws CommsException 400 INVALID_PHONE (no row written), like send()
     */
    public List<MessageLog> sendWithFallback(AppUser actor, Patient patient, Visit visit,
                                             MessageLog.Kind kind, String phoneRaw,
                                             List<String> params) {
        boolean wa = whatsAppUsable(kind);
        boolean sms = smsUsable();
        if (!wa && !sms) {
            return List.of(logNoChannel(actor, patient, visit, kind, phoneRaw, params));
        }
        List<MessageLog> rows = new ArrayList<>(2);
        if (wa) {
            MessageLog waRow = send(actor, patient, visit,
                    MessageLog.Channel.WHATSAPP, kind, phoneRaw, params);
            rows.add(waRow);
            if (waRow.getStatus() == MessageLog.Status.SENT) {
                return rows;
            }
        }
        if (sms) {
            rows.add(send(actor, patient, visit,
                    MessageLog.Channel.SMS, kind, phoneRaw, params));
        }
        return rows;
    }

    /** The single trace left when no channel can even be attempted. */
    private MessageLog logNoChannel(AppUser actor, Patient patient, Visit visit,
                                    MessageLog.Kind kind, String phoneRaw, List<String> params) {
        String to = PhoneNumbers.toInternational(phoneRaw);
        if (to == null) {
            throw new CommsException(400, "INVALID_PHONE");
        }
        MessageLog row = new MessageLog();
        row.setPatient(patient);
        row.setVisit(visit);
        row.setChannel(MessageLog.Channel.WHATSAPP);
        row.setKind(kind);
        row.setRecipientPhone(to);
        row.setParamsSummary(String.join(" | ", params == null ? List.of() : params));
        row.setStatus(MessageLog.Status.FAILED);
        row.setErrorSummary("NO_CHANNEL_CONFIGURED");
        row.setCreatedBy(actor != null ? actor.getId() : null);
        row.setCreatedAt(LocalDateTime.now());
        return messageLogRepository.save(row);
    }

    private MessageLog sendWhatsApp(MessageLog row, String to, MessageLog.Kind kind, List<String> params) {
        if (!config.enabled(CommsConfig.WA_ENABLED)) {
            return fail(row, "WA_DISABLED");
        }
        String phoneNumberId = config.get(CommsConfig.WA_PHONE_NUMBER_ID).trim();
        String token = config.get(CommsConfig.WA_ACCESS_TOKEN).trim();
        String template = config.templateFor(kind).trim();
        if (phoneNumberId.isEmpty() || token.isEmpty() || template.isEmpty()) {
            return fail(row, "NOT_CONFIGURED");
        }
        row.setTemplateName(template);
        String lang = config.get(CommsConfig.WA_TEMPLATE_LANG).trim();
        if (lang.isEmpty()) {
            lang = "fr";
        }
        WhatsAppSender.SendResult result =
                whatsAppSender.send(phoneNumberId, token, to, template, lang, params);
        if (result.ok()) {
            row.setStatus(MessageLog.Status.SENT);
            row.setProviderMessageId(result.providerMessageId());
            row.setSentAt(LocalDateTime.now());
        } else {
            row.setStatus(MessageLog.Status.FAILED);
            row.setErrorSummary(sanitize(result.errorSummary(), token));
        }
        return messageLogRepository.save(row);
    }

    private MessageLog sendSms(MessageLog row, String to, MessageLog.Kind kind, List<String> params) {
        if (!config.enabled(CommsConfig.SMS_ENABLED)) {
            return fail(row, "SMS_DISABLED");
        }
        String url = config.get(CommsConfig.SMS_API_URL).trim();
        String key = config.get(CommsConfig.SMS_API_KEY).trim();
        if (url.isEmpty() || key.isEmpty()) {
            return fail(row, "NOT_CONFIGURED");
        }
        String text = renderSmsText(kind, params);
        SmsSender.SendResult result = smsSender.send(url, key, to,
                config.get(CommsConfig.SMS_SENDER_ID).trim(), text);
        if (result.ok()) {
            row.setStatus(MessageLog.Status.SENT);
            row.setSentAt(LocalDateTime.now());
        } else {
            row.setStatus(MessageLog.Status.FAILED);
            row.setErrorSummary(sanitize(result.errorSummary(), key));
        }
        return messageLogRepository.save(row);
    }

    private MessageLog fail(MessageLog row, String code) {
        row.setStatus(MessageLog.Status.FAILED);
        row.setErrorSummary(code);
        return messageLogRepository.save(row);
    }

    /**
     * The fixed Arabic SMS patterns (one language in this item).
     * Params: [0] patient name, [1] clinic name, [2] date or delay text,
     * [3] time. Missing slots render empty; a blank clinic becomes ClinicPro.
     */
    public static String renderSmsText(MessageLog.Kind kind, List<String> params) {
        String clinic = param(params, 1);
        if (clinic.isBlank()) {
            clinic = "ClinicPro";
        }
        return switch (kind) {
            case CONFIRMATION, MANUAL ->
                    "تم تأكيد موعدك عند " + clinic + " يوم " + param(params, 2)
                            + " على الساعة " + param(params, 3);
            case REMINDER ->
                    "تذكير: موعدك عند " + clinic + " يوم " + param(params, 2)
                            + " على الساعة " + param(params, 3);
            case DELAY ->
                    // Item C3 pattern: param 2 is the composed delay text
                    // («حوالي 30 دقيقة»), so the sentence reads e.g.
                    // «نعتذر عن التأخير: موعدك عند عيادة النور سيتأخر حوالي 30 دقيقة».
                    "نعتذر عن التأخير: موعدك عند " + clinic + " سيتأخر " + param(params, 2);
            case TEST ->
                    "رسالة تجريبية من " + clinic + ": نظام الرسائل يعمل بشكل صحيح";
        };
    }

    private static String param(List<String> params, int idx) {
        return params != null && idx < params.size() && params.get(idx) != null
                ? params.get(idx).trim() : "";
    }

    /** Masks any secret occurrence and truncates to the error_summary column width (255). */
    public static String sanitize(String summary, String... secrets) {
        if (summary == null) {
            return null;
        }
        String out = summary;
        for (String secret : secrets) {
            if (secret != null && !secret.isBlank()) {
                out = out.replace(secret, "***");
            }
        }
        return out.length() > 255 ? out.substring(0, 255) : out;
    }
}
