package com.clinicpro.cash;

import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.CashClosing;
import com.clinicpro.domain.Patient;
import com.clinicpro.domain.Payment;
import com.clinicpro.domain.TreatmentStage;
import com.clinicpro.domain.Visit;
import com.clinicpro.repo.CashClosingRepository;
import com.clinicpro.repo.PatientRepository;
import com.clinicpro.repo.PaymentRepository;
import com.clinicpro.repo.TreatmentStageRepository;
import com.clinicpro.repo.VisitRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * The till's business rules (Item 6). All money is INTEGER dinars.
 *
 * Why a synchronized service and not a transactional controller: audit rows
 * are written through AuditService in REQUIRES_NEW transactions, and on
 * single-file SQLite a controller-level transaction holding its connection
 * while the audit opens a second one deadlocks into SQLITE_BUSY (Items 1–4
 * lesson). Controllers here stay non-transactional; THIS service is the
 * serialisation point — {@link #createPayment} is synchronized so the
 * receipt-number read (max of the year) and the insert can never interleave
 * with another issuance.
 *
 * Rules enforced here (architecture §2 + Item 6 brief):
 *  - a free contrôle carries amount_due = 0 (a fee on a free follow-up is a
 *    contradiction);
 *  - OVERPAYMENT cap: amount_paid may never exceed what the patient owes in
 *    total = prior outstanding balance (SUM due - SUM paid over ALL his
 *    receipts) + this receipt's amount_due. Paying old debt together with
 *    today's fee is legitimate; handing back change is not modelled;
 *  - a closed day is locked: no payment may be issued for a closed date
 *    (payments are always issued for server-today);
 *  - the closing is created ONLY when counted cash == the day's receipts
 *    total EXACTLY; any difference rejects the closing and stores nothing.
 */
@Service
public class CashRegisterService {

    private final PaymentRepository paymentRepository;
    private final CashClosingRepository closingRepository;
    private final PatientRepository patientRepository;
    private final VisitRepository visitRepository;
    private final TreatmentStageRepository treatmentStageRepository;

    public CashRegisterService(PaymentRepository paymentRepository,
                               CashClosingRepository closingRepository,
                               PatientRepository patientRepository,
                               VisitRepository visitRepository,
                               TreatmentStageRepository treatmentStageRepository) {
        this.paymentRepository = paymentRepository;
        this.closingRepository = closingRepository;
        this.patientRepository = patientRepository;
        this.visitRepository = visitRepository;
        this.treatmentStageRepository = treatmentStageRepository;
    }

    /** {totalDue, totalPaid, balance} for one patient — computed, never stored. */
    public long[] balanceOf(Long patientId) {
        long due = paymentRepository.sumDueByPatient(patientId);
        long paid = paymentRepository.sumPaidByPatient(patientId);
        return new long[]{due, paid, due - paid};
    }

    /** The patient's balance immediately AFTER the given receipt was issued. */
    public long balanceAfter(Payment payment) {
        long due = paymentRepository.sumDueByPatientUpTo(payment.getPatient().getId(), payment.getId());
        long paid = paymentRepository.sumPaidByPatientUpTo(payment.getPatient().getId(), payment.getId());
        return due - paid;
    }

    /** {receiptsCount, totalDue, totalPaid} of one business day — exact integer sums. */
    public long[] dayTotals(LocalDate date) {
        LocalDateTime from = date.atStartOfDay();
        LocalDateTime to = date.plusDays(1).atStartOfDay();
        return new long[]{
                paymentRepository.countForDay(from, to),
                paymentRepository.sumDueForDay(from, to),
                paymentRepository.sumPaidForDay(from, to)};
    }

    private static long num(Object value) {
        return value instanceof Number n ? n.longValue() : 0L;
    }

    /**
     * Issues a receipt. Synchronized: the per-year receipt number is
     * max(existing numbers of the year) + 1, read and written atomically
     * with the insert inside this method.
     */
    public synchronized Payment createPayment(AppUser actor, Long patientId, Long visitId,
                                              int amountDue, int amountPaid, boolean freeControle) {
        return createPayment(actor, patientId, visitId, null, amountDue, amountPaid, freeControle);
    }

    /**
     * Item D2 overload: a payment may be ATTRIBUTED to a billed treatment
     * stage (an installment on a plan). The attribution is validated here —
     * the stage must exist (400 STAGE_NOT_FOUND), belong to this patient
     * (400 PATIENT_MISMATCH) and be BILLED (400 STAGE_NOT_BILLABLE) — and is
     * otherwise an ordinary receipt: the global overpayment cap, the
     * closed-day lock and the receipt numbering are unchanged, and a billed
     * stage of a CANCELLED plan still accepts money (the debt is owed).
     */
    public synchronized Payment createPayment(AppUser actor, Long patientId, Long visitId,
                                              Long treatmentStageId,
                                              int amountDue, int amountPaid, boolean freeControle) {
        Patient patient = patientRepository.findByIdAndDeletedAtIsNull(patientId)
                .orElseThrow(() -> new CashException(404, "PATIENT_NOT_FOUND"));

        Visit visit = null;
        if (visitId != null) {
            visit = visitRepository.findByIdWithPatient(visitId)
                    .orElseThrow(() -> new CashException(400, "INVALID_VISIT"));
            if (!visit.getPatient().getId().equals(patient.getId())) {
                throw new CashException(400, "INVALID_VISIT");
            }
        }

        TreatmentStage stage = null;
        if (treatmentStageId != null) {
            stage = treatmentStageRepository.findByIdFull(treatmentStageId)
                    .orElseThrow(() -> new CashException(400, "STAGE_NOT_FOUND"));
            if (!stage.getPlan().getPatient().getId().equals(patient.getId())) {
                throw new CashException(400, "PATIENT_MISMATCH");
            }
            if (stage.getStatus() != TreatmentStage.StageStatus.BILLED) {
                throw new CashException(400, "STAGE_NOT_BILLABLE");
            }
        }

        LocalDate today = LocalDate.now();
        if (closingRepository.existsByClosingDate(today)) {
            throw new CashException(400, "DAY_CLOSED").with("date", today.toString());
        }

        if (amountDue < 0 || amountPaid < 0) {
            throw new CashException(400, "INVALID_AMOUNT");
        }
        if (freeControle && amountDue != 0) {
            throw new CashException(400, "FREE_CONTROLE_DUE")
                    .with("amountDue", amountDue);
        }
        // Overpayment cap: never collect more than the patient owes in total.
        long priorBalance = balanceOf(patient.getId())[2];
        long totalOwed = priorBalance + amountDue;
        if (amountPaid > totalOwed) {
            throw new CashException(400, "OVERPAYMENT")
                    .with("balanceBefore", priorBalance)
                    .with("amountDue", amountDue)
                    .with("amountPaid", amountPaid)
                    .with("maxPayable", totalOwed);
        }

        return issue(actor, patient, visit, stage, amountDue, amountPaid, freeControle);
    }

    /**
     * Item D2: billing a treatment stage issues its DUE row through the till
     * itself — an ordinary receipt with amount_paid = 0 and the stage linked.
     * Internal only (never reachable from the public payment endpoint): the
     * caller (DentalPlanService) has already proven the stage is DONE and
     * unbilled. The closed-day lock applies exactly as for any receipt.
     * The stage must arrive with plan + patient fetched (findByIdFull).
     */
    public synchronized Payment createStageDue(AppUser actor, TreatmentStage stage) {
        LocalDate today = LocalDate.now();
        if (closingRepository.existsByClosingDate(today)) {
            throw new CashException(400, "DAY_CLOSED").with("date", today.toString());
        }
        return issue(actor, stage.getPlan().getPatient(), null, stage,
                stage.getPriceDzd(), 0, false);
    }

    /** Numbering + insert, shared by every receipt issuance path. */
    private Payment issue(AppUser actor, Patient patient, Visit visit, TreatmentStage stage,
                          int amountDue, int amountPaid, boolean freeControle) {
        int year = LocalDate.now().getYear();
        Payment payment = new Payment();
        payment.setReceiptYear(year);
        payment.setReceiptNo(paymentRepository.findMaxReceiptNo(year) + 1);
        payment.setPatient(patient);
        payment.setVisit(visit);
        payment.setTreatmentStage(stage);
        payment.setAmountDue(amountDue);
        payment.setAmountPaid(amountPaid);
        payment.setMethod(Payment.PaymentMethod.CASH);
        payment.setFreeControle(freeControle);
        payment.setReceivedBy(actor != null ? actor.getId() : null);
        return paymentRepository.save(payment);
    }

    /**
     * Closes one business day. The closing row is created ONLY when the
     * counted cash equals the day's receipts total exactly; a difference
     * rejects the closing (400, difference reported, NOTHING stored).
     */
    public CashClosing closeDay(AppUser actor, LocalDate date, int countedPaid) {
        if (closingRepository.existsByClosingDate(date)) {
            throw new CashException(409, "ALREADY_CLOSED").with("date", date.toString());
        }
        long[] totals = dayTotals(date);
        long difference = (long) countedPaid - totals[2];
        if (difference != 0) {
            throw new CashException(400, "CLOSING_DIFFERENCE")
                    .with("date", date.toString())
                    .with("totalPaid", totals[2])
                    .with("countedPaid", countedPaid)
                    .with("difference", difference);
        }
        CashClosing closing = new CashClosing();
        closing.setClosingDate(date);
        closing.setClosedBy(actor != null ? actor.getId() : null);
        closing.setReceiptsCount((int) totals[0]);
        closing.setTotalDue((int) totals[1]);
        closing.setTotalPaid((int) totals[2]);
        closing.setCountedPaid(countedPaid);
        closing.setDifference(0);
        return closingRepository.save(closing);
    }
}
