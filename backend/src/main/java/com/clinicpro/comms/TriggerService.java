package com.clinicpro.comms;

import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.MessageLog;
import com.clinicpro.domain.Patient;
import com.clinicpro.domain.Visit;
import com.clinicpro.repo.ClinicSettingRepository;
import com.clinicpro.repo.MessageLogRepository;
import com.clinicpro.repo.VisitRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * The messaging TRIGGERS of Phase 3, Item C3 (spec §2 Booking & Comms:
 * تأكيد الحجز، إشعارات التأخير). Every trigger goes through
 * MessageService.sendWithFallback — WhatsApp first, SMS as the fallback
 * channel — and every attempt lands in the message log.
 *
 * FAILURE ISOLATION (binding): a trigger must never break the workflow
 * that fired it. The public-booking hook swallows every exception (the
 * booking is already committed; a dead network or a bad stored number
 * must not turn a successful booking into an error page). The desk
 * endpoints call the same code WITHOUT the swallow, so the receptionist
 * sees a real failure instead of a silent one.
 *
 * Parameter contract (Item C2): CONFIRMATION / REMINDER take
 * [patient name, clinic, date dd/MM/yyyy, time HH:mm]; DELAY takes
 * [patient name, clinic, delayText] with delayText = «حوالي {m} دقيقة».
 * The patient name follows the product convention: lastName firstName.
 * A blank clinic name falls back to «ClinicPro», as in the SMS renderer.
 */
@Service
public class TriggerService {

    private static final Logger log = LoggerFactory.getLogger(TriggerService.class);
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    /** A second delay notice to the same visit inside this window is a duplicate. */
    static final int DELAY_DEDUPE_MINUTES = 60;

    private final MessageService messageService;
    private final ClinicSettingRepository settingRepository;
    private final VisitRepository visitRepository;
    private final MessageLogRepository messageLogRepository;

    public TriggerService(MessageService messageService,
                          ClinicSettingRepository settingRepository,
                          VisitRepository visitRepository,
                          MessageLogRepository messageLogRepository) {
        this.messageService = messageService;
        this.settingRepository = settingRepository;
        this.visitRepository = visitRepository;
        this.messageLogRepository = messageLogRepository;
    }

    /* ---------- shared parameter building ---------- */

    /** The clinic's display name from its settings; «ClinicPro» while unset. */
    public String clinicName() {
        String name = settingRepository.findById("clinic_name")
                .map(s -> s.getValue() == null ? "" : s.getValue().trim()).orElse("");
        return name.isEmpty() ? "ClinicPro" : name;
    }

    /** [lastName firstName, clinic, date, time] — the C2 template contract. */
    public static List<String> visitParams(Patient patient, Visit visit, String clinic) {
        String time = visit.getAppointmentTime() != null
                ? visit.getAppointmentTime().format(TIME_FMT) : "";
        return List.of(patientName(patient), clinic,
                visit.getVisitDate().format(DATE_FMT), time);
    }

    public static String patientName(Patient patient) {
        String last = patient.getLastName() == null ? "" : patient.getLastName().trim();
        String first = patient.getFirstName() == null ? "" : patient.getFirstName().trim();
        return (last + " " + first).trim();
    }

    /* ---------- booking confirmation ---------- */

    /**
     * Sends the CONFIRMATION for one visit through the fallback chain.
     * May throw CommsException (INVALID_PHONE) — desk callers surface it;
     * the public-booking hook below swallows it.
     */
    public List<MessageLog> confirmVisit(AppUser actor, Visit visit) {
        Patient patient = visit.getPatient();
        return messageService.sendWithFallback(actor, patient, visit,
                MessageLog.Kind.CONFIRMATION, patient.getPhone(),
                visitParams(patient, visit, clinicName()));
    }

    /**
     * The automatic confirmation of a PUBLIC booking (Item C1 hook). Runs
     * strictly AFTER the booking has committed and NEVER throws: messaging
     * is an add-on to the booking, never a condition of it.
     */
    public void onPublicBooking(Visit visit) {
        try {
            confirmVisit(null, visit);
        } catch (RuntimeException e) {
            log.warn("Public-booking confirmation failed for visit {}: {}",
                    visit != null ? visit.getId() : null, e.getMessage());
        }
    }

    /* ---------- delay notification ---------- */

    /** Per-visit outcome counts of one delay blast (see notifyDelay). */
    public record DelayResult(int targeted, int sent, int failed, int skipped) {
    }

    /**
     * Notifies TODAY's expected patients (visits WAITING or BOOKED, any
     * type — anyone physically expected today) about a delay of
     * {@code minutes}. Counting is PER VISIT:
     *  - skipped: the patient has no phone, or a DELAY row for the visit
     *    already exists from the last {@value #DELAY_DEDUPE_MINUTES}
     *    minutes (any status — the patient was already told);
     *  - targeted: a send was attempted for the visit;
     *  - sent: at least one of the visit's created rows is SENT;
     *  - failed: rows were created (or the stored number is unusable)
     *    but none reached SENT.
     * targeted always equals sent + failed.
     */
    public DelayResult notifyDelay(AppUser actor, int minutes) {
        String delayText = "حوالي " + minutes + " دقيقة";
        String clinic = clinicName();
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(DELAY_DEDUPE_MINUTES);
        List<Visit> todays = visitRepository.findByVisitDateAndStatusInWithPatient(
                LocalDate.now(),
                List.of(Visit.VisitStatus.WAITING, Visit.VisitStatus.BOOKED));
        int targeted = 0, sent = 0, failed = 0, skipped = 0;
        for (Visit visit : todays) {
            Patient patient = visit.getPatient();
            if (patient.getPhone() == null || patient.getPhone().isBlank()) {
                skipped++;
                continue;
            }
            if (messageLogRepository.existsByVisitIdAndKindAndCreatedAtAfter(
                    visit.getId(), MessageLog.Kind.DELAY, cutoff)) {
                skipped++;
                continue;
            }
            targeted++;
            try {
                List<MessageLog> rows = messageService.sendWithFallback(actor, patient, visit,
                        MessageLog.Kind.DELAY, patient.getPhone(),
                        List.of(patientName(patient), clinic, delayText));
                if (rows.stream().anyMatch(r -> r.getStatus() == MessageLog.Status.SENT)) {
                    sent++;
                } else {
                    failed++;
                }
            } catch (CommsException e) {
                failed++; // stored number unusable: an attempt that reached nobody
            }
        }
        return new DelayResult(targeted, sent, failed, skipped);
    }
}
