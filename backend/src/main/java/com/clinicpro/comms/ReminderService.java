package com.clinicpro.comms;

import com.clinicpro.domain.MessageLog;
import com.clinicpro.domain.ModuleLicence;
import com.clinicpro.domain.Patient;
import com.clinicpro.domain.Visit;
import com.clinicpro.module.ModuleGuard;
import com.clinicpro.repo.MessageLogRepository;
import com.clinicpro.repo.VisitRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

/**
 * The day-before reminder job (Phase 3, Item C3, spec §2: «تذكير قبل
 * الموعد بيوم»). Runs HOURLY (cron `0 5 * * * *`): a clinic PC that is
 * off at midnight still reminds during the day, and the dedupe rules
 * below make repeated runs harmless.
 *
 * Selection: APPOINTMENT visits with visit_date = tomorrow, still BOOKED,
 * whose patient has a phone (no phone → skipped silently, NO row: there
 * is nobody to remind and nothing was attempted). A visit is skipped when
 *  - a REMINDER row with status SENT already exists for it (it was
 *    reminded — never remind twice), or
 *  - it already had {@value #MAX_ATTEMPTS} attempts.
 *
 * ATTEMPT COUNTING: one attempt is one pass through the fallback chain,
 * which writes 1–2 rows. Attempts are therefore counted on the FIRST
 * channel the chain would try under the CURRENT configuration (WhatsApp
 * rows when WhatsApp is usable, else SMS rows, else all rows — the
 * no-channel trace is a single WhatsApp row per attempt). With a stable
 * configuration this counts chain passes exactly.
 *
 * The job is INERT while the BOOKING_COMMS licence is off (returns 0, no
 * rows) and the scheduled wrapper never lets an exception escape into
 * the scheduler. runOnce() is public so tests drive it directly.
 */
@Service
public class ReminderService {

    private static final Logger log = LoggerFactory.getLogger(ReminderService.class);
    static final int MAX_ATTEMPTS = 3;

    private final ModuleGuard moduleGuard;
    private final VisitRepository visitRepository;
    private final MessageLogRepository messageLogRepository;
    private final MessageService messageService;
    private final TriggerService triggerService;

    public ReminderService(ModuleGuard moduleGuard,
                           VisitRepository visitRepository,
                           MessageLogRepository messageLogRepository,
                           MessageService messageService,
                           TriggerService triggerService) {
        this.moduleGuard = moduleGuard;
        this.visitRepository = visitRepository;
        this.messageLogRepository = messageLogRepository;
        this.messageService = messageService;
        this.triggerService = triggerService;
    }

    @Scheduled(cron = "0 5 * * * *")
    public void scheduled() {
        try {
            runOnce();
        } catch (RuntimeException e) {
            log.warn("Reminder run failed: {}", e.getMessage());
        }
    }

    /** One reminder pass; returns how many visits a send was attempted for. */
    public int runOnce() {
        if (!moduleGuard.isEnabled(ModuleLicence.ModuleCode.BOOKING_COMMS)) {
            return 0;
        }
        List<Visit> visits = visitRepository.findByVisitDateAndTypeAndStatusWithPatient(
                LocalDate.now().plusDays(1), Visit.VisitType.APPOINTMENT, Visit.VisitStatus.BOOKED);
        String clinic = triggerService.clinicName();
        int attempted = 0;
        for (Visit visit : visits) {
            Patient patient = visit.getPatient();
            if (patient == null || patient.getPhone() == null || patient.getPhone().isBlank()) {
                continue;
            }
            if (messageLogRepository.existsByVisitIdAndKindAndStatus(
                    visit.getId(), MessageLog.Kind.REMINDER, MessageLog.Status.SENT)) {
                continue;
            }
            if (attempts(visit.getId()) >= MAX_ATTEMPTS) {
                continue;
            }
            try {
                messageService.sendWithFallback(null, patient, visit,
                        MessageLog.Kind.REMINDER, patient.getPhone(),
                        TriggerService.visitParams(patient, visit, clinic));
                attempted++;
            } catch (CommsException e) {
                // Stored number unusable: nothing was attempted, no row.
            }
        }
        return attempted;
    }

    private long attempts(Long visitId) {
        if (messageService.whatsAppUsable(MessageLog.Kind.REMINDER)) {
            return messageLogRepository.countByVisitIdAndKindAndChannel(
                    visitId, MessageLog.Kind.REMINDER, MessageLog.Channel.WHATSAPP);
        }
        if (messageService.smsUsable()) {
            return messageLogRepository.countByVisitIdAndKindAndChannel(
                    visitId, MessageLog.Kind.REMINDER, MessageLog.Channel.SMS);
        }
        return messageLogRepository.countByVisitIdAndKind(visitId, MessageLog.Kind.REMINDER);
    }
}
