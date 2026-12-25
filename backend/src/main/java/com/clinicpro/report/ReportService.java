package com.clinicpro.report;

import com.clinicpro.api.Dtos;
import com.clinicpro.domain.Visit;
import com.clinicpro.repo.ConsultationRepository;
import com.clinicpro.repo.PatientRepository;
import com.clinicpro.repo.PaymentRepository;
import com.clinicpro.repo.PrescriptionRepository;
import com.clinicpro.repo.VisitRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * Basic reports (Item 7, spec §2 Core-7: نشاط اليوم والشهر، المداخيل، نسبة
 * الغياب — acceptance 4). Everything is computed LIVE from the existing
 * tables; nothing is stored, so a report can never drift from the records.
 * Every aggregate is a SEPARATE scalar repository query — a single
 * multi-column Object[] JPQL aggregate collapses to length 1 through Spring
 * Data (live-proven in Item 6), so aggregates are never combined.
 *
 * Period semantics: visits / consultations / prescriptions are counted by
 * the VISIT's visit_date; new patients by the patient file's created_at;
 * income by the payment's created_at (a receipt belongs to the day it was
 * issued). All amounts are integer dinars — sums are exact, no rounding.
 *
 * NO-SHOW RATE — BINDING DEFINITION (Item 7): among APPOINTMENT-type visits
 * in the period whose status is one of WAITING / IN_CONSULT / DONE / NO_SHOW
 * (the patient was expected and the appointment resolved or is in today's
 * flow; CANCELLED and still-BOOKED appointments are EXCLUDED), the rate is
 * NO_SHOW ÷ that denominator × 100, rounded to one decimal. A denominator
 * of 0 yields rate 0. Walk-ins never enter the rate (they had no
 * appointment to miss).
 *
 * outstandingTotal is deliberately NOT period-bound: it is the current
 * all-time sum of patient balances (SUM(amount_due) − SUM(amount_paid) over
 * every payment ever issued) — the money the clinic is still owed today.
 */
@Service
public class ReportService {

    /** Statuses that make an appointment «expected and resolved / in flow» for the rate. */
    private static final List<Visit.VisitStatus> NO_SHOW_ELIGIBLE = List.of(
            Visit.VisitStatus.WAITING, Visit.VisitStatus.IN_CONSULT,
            Visit.VisitStatus.DONE, Visit.VisitStatus.NO_SHOW);

    private final VisitRepository visitRepository;
    private final PatientRepository patientRepository;
    private final ConsultationRepository consultationRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final PaymentRepository paymentRepository;

    public ReportService(VisitRepository visitRepository,
                         PatientRepository patientRepository,
                         ConsultationRepository consultationRepository,
                         PrescriptionRepository prescriptionRepository,
                         PaymentRepository paymentRepository) {
        this.visitRepository = visitRepository;
        this.patientRepository = patientRepository;
        this.consultationRepository = consultationRepository;
        this.prescriptionRepository = prescriptionRepository;
        this.paymentRepository = paymentRepository;
    }

    public Dtos.ReportSummaryDto day(LocalDate date) {
        return aggregate("day", date, date, List.of());
    }

    public Dtos.ReportSummaryDto month(YearMonth month) {
        LocalDate from = month.atDay(1);
        LocalDate to = month.atEndOfMonth();
        List<Dtos.ReportDayDto> days = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            long visits = visitRepository.countByVisitDate(d);
            LocalDateTime dayFrom = d.atStartOfDay();
            LocalDateTime dayTo = d.plusDays(1).atStartOfDay();
            long payments = paymentRepository.countForDay(dayFrom, dayTo);
            if (visits == 0 && payments == 0) {
                continue; // the breakdown lists only days with any visit or payment
            }
            days.add(new Dtos.ReportDayDto(d, visits,
                    visitRepository.countByVisitDateAndStatus(d, Visit.VisitStatus.DONE),
                    visitRepository.countByVisitDateAndStatus(d, Visit.VisitStatus.NO_SHOW),
                    paymentRepository.sumPaidForDay(dayFrom, dayTo)));
        }
        return aggregate("month", from, to, days);
    }

    private Dtos.ReportSummaryDto aggregate(String mode, LocalDate from, LocalDate to,
                                            List<Dtos.ReportDayDto> days) {
        Dtos.VisitStatusCountsDto byStatus = new Dtos.VisitStatusCountsDto(
                visitRepository.countByVisitDateBetweenAndStatus(from, to, Visit.VisitStatus.BOOKED),
                visitRepository.countByVisitDateBetweenAndStatus(from, to, Visit.VisitStatus.WAITING),
                visitRepository.countByVisitDateBetweenAndStatus(from, to, Visit.VisitStatus.IN_CONSULT),
                visitRepository.countByVisitDateBetweenAndStatus(from, to, Visit.VisitStatus.DONE),
                visitRepository.countByVisitDateBetweenAndStatus(from, to, Visit.VisitStatus.NO_SHOW),
                visitRepository.countByVisitDateBetweenAndStatus(from, to, Visit.VisitStatus.CANCELLED));

        LocalDateTime periodFrom = from.atStartOfDay();
        LocalDateTime periodTo = to.plusDays(1).atStartOfDay();

        long noShowAppointments = visitRepository.countByVisitDateBetweenAndTypeAndStatus(
                from, to, Visit.VisitType.APPOINTMENT, Visit.VisitStatus.NO_SHOW);
        long eligible = visitRepository.countByVisitDateBetweenAndTypeAndStatusIn(
                from, to, Visit.VisitType.APPOINTMENT, NO_SHOW_ELIGIBLE);
        double noShowRate = eligible == 0 ? 0.0
                : Math.round(noShowAppointments * 1000.0 / eligible) / 10.0;

        return new Dtos.ReportSummaryDto(
                mode, from, to,
                visitRepository.countByVisitDateBetween(from, to),
                byStatus,
                visitRepository.countByVisitDateBetweenAndType(from, to, Visit.VisitType.WALK_IN),
                visitRepository.countByVisitDateBetweenAndType(from, to, Visit.VisitType.APPOINTMENT),
                patientRepository.countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(periodFrom, periodTo),
                consultationRepository.countByVisitDateBetween(from, to),
                prescriptionRepository.countByVisitDateBetween(from, to),
                new Dtos.ReportIncomeDto(
                        paymentRepository.sumDueForDay(periodFrom, periodTo),
                        paymentRepository.sumPaidForDay(periodFrom, periodTo)),
                paymentRepository.sumDueAll() - paymentRepository.sumPaidAll(),
                noShowRate, eligible,
                days);
    }
}
