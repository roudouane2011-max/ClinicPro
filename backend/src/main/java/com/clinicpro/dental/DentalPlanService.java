package com.clinicpro.dental;

import com.clinicpro.cash.CashRegisterService;
import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.Patient;
import com.clinicpro.domain.Payment;
import com.clinicpro.domain.TreatmentPlan;
import com.clinicpro.domain.TreatmentStage;
import com.clinicpro.repo.PaymentRepository;
import com.clinicpro.repo.TreatmentPlanRepository;
import com.clinicpro.repo.TreatmentStageRepository;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Treatment-plan business rules (Phase 2, Item D2, spec §2 Dental).
 *
 * Money model (binding): a plan's stages carry PRICES, not money. Money only
 * exists as `payments` rows: billing a DONE stage issues ONE due row through
 * CashRegisterService (amount_due = price, amount_paid = 0, stage linked),
 * and installments are ordinary receipts the desk attributes to the stage.
 * Therefore:
 *  - a stage's PAYMENT STATE is DERIVED, never stored:
 *    UNBILLED (work status != BILLED), UNPAID (billed, collected 0),
 *    PARTIAL (0 < collected < price), PAID (collected >= price — a 0-price
 *    stage is PAID the moment it is billed);
 *  - plan totals are derived the same way, and the patient's global balance
 *    (Phase 1) needs no change at all: due rows flow into it naturally.
 *
 * Lifecycle guards: a BILLED stage is locked (no title/price edit, no
 * delete); only a PLANNED stage may be deleted; a plan completes only when
 * EVERY stage is BILLED; cancelling is always allowed and never touches
 * money already billed — its stages can no longer be billed, but attributed
 * payments to its billed stages remain possible (enforced in the till).
 */
@Service
public class DentalPlanService {

    private final TreatmentPlanRepository planRepository;
    private final TreatmentStageRepository stageRepository;
    private final PaymentRepository paymentRepository;
    private final CashRegisterService cashService;

    public DentalPlanService(TreatmentPlanRepository planRepository,
                             TreatmentStageRepository stageRepository,
                             PaymentRepository paymentRepository,
                             CashRegisterService cashService) {
        this.planRepository = planRepository;
        this.stageRepository = stageRepository;
        this.paymentRepository = paymentRepository;
        this.cashService = cashService;
    }

    /* ---------- lookups (404s) ---------- */

    public TreatmentPlan planOrThrow(Long planId) {
        return planRepository.findByIdFull(planId)
                .orElseThrow(() -> new DentalException(404, "PLAN_NOT_FOUND"));
    }

    public TreatmentStage stageOrThrow(Long stageId) {
        return stageRepository.findByIdFull(stageId)
                .orElseThrow(() -> new DentalException(404, "STAGE_NOT_FOUND"));
    }

    public List<TreatmentStage> stagesOf(Long planId) {
        return stageRepository.findByPlanIdOrderBySeqAscIdAsc(planId);
    }

    public List<TreatmentPlan> plansOfPatient(Long patientId) {
        return planRepository.findByPatientIdOrderByIdAsc(patientId);
    }

    /* ---------- derived money ---------- */

    /** What the desk actually collected for this stage (its due row pays 0). */
    public long collectedOf(Long stageId) {
        return paymentRepository.sumPaidByTreatmentStage(stageId);
    }

    /** Derived payment state of a stage — see the class comment. */
    public String paymentStateOf(TreatmentStage stage) {
        if (stage.getStatus() != TreatmentStage.StageStatus.BILLED) {
            return "UNBILLED";
        }
        long collected = collectedOf(stage.getId());
        if (collected >= stage.getPriceDzd()) {
            return "PAID";
        }
        return collected == 0 ? "UNPAID" : "PARTIAL";
    }

    /** {totalPrice, billedTotal, collectedTotal, remainingOnPlan} — all derived. */
    public long[] totalsOf(List<TreatmentStage> stages) {
        long total = 0, billed = 0, collected = 0;
        for (TreatmentStage stage : stages) {
            total += stage.getPriceDzd();
            if (stage.getStatus() == TreatmentStage.StageStatus.BILLED) {
                billed += stage.getPriceDzd();
                collected += collectedOf(stage.getId());
            }
        }
        return new long[]{total, billed, collected, billed - collected};
    }

    /* ---------- plans ---------- */

    public TreatmentPlan createPlan(AppUser actor, Patient patient, String title, Integer toothFdi) {
        TreatmentPlan plan = new TreatmentPlan();
        plan.setPatient(patient);
        plan.setTitle(title.trim());
        plan.setToothFdi(toothFdi);
        plan.setStatus(TreatmentPlan.PlanStatus.ACTIVE);
        plan.setCreatedBy(actor != null ? actor.getId() : null);
        return planRepository.save(plan);
    }

    public TreatmentPlan updatePlan(TreatmentPlan plan, String title, Integer toothFdi) {
        requireActive(plan);
        plan.setTitle(title.trim());
        plan.setToothFdi(toothFdi);
        return planRepository.save(plan);
    }

    public TreatmentPlan completePlan(TreatmentPlan plan) {
        requireActive(plan);
        long unbilled = stageRepository.countByPlanIdAndStatusNot(
                plan.getId(), TreatmentStage.StageStatus.BILLED);
        if (unbilled > 0) {
            throw new DentalException(400, "PLAN_HAS_UNBILLED_STAGES").with("unbilled", unbilled);
        }
        plan.setStatus(TreatmentPlan.PlanStatus.COMPLETED);
        return planRepository.save(plan);
    }

    public TreatmentPlan cancelPlan(TreatmentPlan plan) {
        requireActive(plan);
        plan.setStatus(TreatmentPlan.PlanStatus.CANCELLED);
        return planRepository.save(plan);
    }

    /* ---------- stages ---------- */

    public TreatmentStage addStage(TreatmentPlan plan, String title, int priceDzd) {
        requireActive(plan);
        if (priceDzd < 0) {
            throw new DentalException(400, "INVALID_AMOUNT");
        }
        TreatmentStage stage = new TreatmentStage();
        stage.setPlan(plan);
        stage.setSeq(stageRepository.findMaxSeq(plan.getId()) + 1);
        stage.setTitle(title.trim());
        stage.setPriceDzd(priceDzd);
        stage.setStatus(TreatmentStage.StageStatus.PLANNED);
        return stageRepository.save(stage);
    }

    public TreatmentStage updateStage(TreatmentStage stage, String title, int priceDzd) {
        requireActive(stage.getPlan());
        if (stage.getStatus() == TreatmentStage.StageStatus.BILLED) {
            throw new DentalException(400, "STAGE_LOCKED");
        }
        if (priceDzd < 0) {
            throw new DentalException(400, "INVALID_AMOUNT");
        }
        stage.setTitle(title.trim());
        stage.setPriceDzd(priceDzd);
        return stageRepository.save(stage);
    }

    public void deleteStage(TreatmentStage stage) {
        requireActive(stage.getPlan());
        if (stage.getStatus() == TreatmentStage.StageStatus.BILLED) {
            throw new DentalException(400, "STAGE_LOCKED");
        }
        if (stage.getStatus() != TreatmentStage.StageStatus.PLANNED) {
            throw new DentalException(400, "STAGE_NOT_PLANNED");
        }
        stageRepository.delete(stage);
    }

    public TreatmentStage markDone(TreatmentStage stage) {
        requireActive(stage.getPlan());
        if (stage.getStatus() == TreatmentStage.StageStatus.BILLED) {
            throw new DentalException(400, "STAGE_LOCKED");
        }
        if (stage.getStatus() == TreatmentStage.StageStatus.DONE) {
            throw new DentalException(400, "STAGE_ALREADY_DONE");
        }
        stage.setStatus(TreatmentStage.StageStatus.DONE);
        return stageRepository.save(stage);
    }

    /**
     * Bills a DONE stage: issues the due row through the till (which applies
     * the DAY_CLOSED lock and the receipt numbering), then flips the stage
     * to BILLED. The stage must arrive with plan + patient fetched.
     */
    public synchronized Payment billStage(AppUser actor, TreatmentStage stage) {
        requireActive(stage.getPlan());
        if (stage.getStatus() == TreatmentStage.StageStatus.BILLED) {
            throw new DentalException(409, "ALREADY_BILLED");
        }
        if (stage.getStatus() != TreatmentStage.StageStatus.DONE) {
            throw new DentalException(400, "STAGE_NOT_DONE");
        }
        Payment due = cashService.createStageDue(actor, stage);
        stage.setStatus(TreatmentStage.StageStatus.BILLED);
        stageRepository.save(stage);
        return due;
    }

    /* ---------- guards ---------- */

    private void requireActive(TreatmentPlan plan) {
        if (plan.getStatus() == TreatmentPlan.PlanStatus.CANCELLED) {
            throw new DentalException(400, "PLAN_CANCELLED");
        }
        if (plan.getStatus() == TreatmentPlan.PlanStatus.COMPLETED) {
            throw new DentalException(400, "PLAN_NOT_ACTIVE");
        }
    }
}
