package com.clinicpro.dental;

import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.LabWork;
import com.clinicpro.domain.Patient;
import com.clinicpro.domain.TreatmentPlan;
import com.clinicpro.domain.TreatmentStage;
import com.clinicpro.repo.LabWorkRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

/**
 * Dental laboratory tracking rules (Phase 2, Item D3, spec §2
 * «متابعة أعمال المخبر (إرسال/استلام)»).
 *
 * The status of a work is DERIVED, never stored:
 *  - SENT     — received_date is null (the piece is still at the lab);
 *  - RECEIVED — received_date is set;
 *  - OVERDUE  — derived on top of SENT: expected_date is set and in the past.
 *
 * A RECEIVED work is history: edits and deletes are refused (LAB_LOCKED) —
 * the only correction path for a still-SENT row is edit, and for a mistaken
 * SENT row the doctor may delete it. Dates must stay coherent: the expected
 * date never precedes the sent date, and a work cannot be received before
 * it was sent (INVALID_DATES).
 */
@Service
public class DentalLabService {

    private final LabWorkRepository labWorkRepository;

    public DentalLabService(LabWorkRepository labWorkRepository) {
        this.labWorkRepository = labWorkRepository;
    }

    /* ---------- lookups ---------- */

    public LabWork workOrThrow(Long workId) {
        return labWorkRepository.findByIdFull(workId)
                .orElseThrow(() -> new DentalException(404, "LAB_WORK_NOT_FOUND"));
    }

    public List<LabWork> allWorks() {
        return labWorkRepository.findAllFull();
    }

    public List<LabWork> worksOfPatient(Long patientId) {
        return labWorkRepository.findByPatientIdFull(patientId);
    }

    /* ---------- derived status ---------- */

    public String statusOf(LabWork work) {
        return work.getReceivedDate() != null ? "RECEIVED" : "SENT";
    }

    public boolean overdueOf(LabWork work) {
        return work.getReceivedDate() == null
                && work.getExpectedDate() != null
                && work.getExpectedDate().isBefore(LocalDate.now());
    }

    /* ---------- writes ---------- */

    /**
     * Registers a send. {@code plan} / {@code stage} arrive already validated
     * by the controller (ownership vs the patient); when only a stage is
     * given the plan is the stage's plan.
     */
    public LabWork create(AppUser actor, Patient patient, TreatmentPlan plan, TreatmentStage stage,
                          String labName, String workDescription, Integer toothFdi,
                          LocalDate sentDate, LocalDate expectedDate, String notes) {
        LocalDate sent = sentDate != null ? sentDate : LocalDate.now();
        requireCoherentDates(sent, expectedDate, null);
        LabWork work = new LabWork();
        work.setPatient(patient);
        work.setStage(stage);
        work.setPlan(plan != null ? plan : (stage != null ? stage.getPlan() : null));
        work.setLabName(labName.trim());
        work.setWorkDescription(workDescription.trim());
        work.setToothFdi(toothFdi);
        work.setSentDate(sent);
        work.setExpectedDate(expectedDate);
        work.setNotes(blankToNull(notes));
        work.setCreatedBy(actor != null ? actor.getId() : null);
        return labWorkRepository.save(work);
    }

    /** Edits a still-SENT work; a received one is locked history. */
    public LabWork update(LabWork work, String labName, String workDescription, Integer toothFdi,
                          LocalDate sentDate, LocalDate expectedDate, String notes) {
        requireSent(work);
        LocalDate sent = sentDate != null ? sentDate : work.getSentDate();
        requireCoherentDates(sent, expectedDate, null);
        work.setLabName(labName.trim());
        work.setWorkDescription(workDescription.trim());
        work.setToothFdi(toothFdi);
        work.setSentDate(sent);
        work.setExpectedDate(expectedDate);
        work.setNotes(blankToNull(notes));
        return labWorkRepository.save(work);
    }

    /** Marks the work received back from the lab (date defaults upstream). */
    public LabWork receive(LabWork work, LocalDate receivedDate) {
        if (work.getReceivedDate() != null) {
            throw new DentalException(409, "ALREADY_RECEIVED");
        }
        requireCoherentDates(work.getSentDate(), work.getExpectedDate(), receivedDate);
        work.setReceivedDate(receivedDate);
        return labWorkRepository.save(work);
    }

    /** Mistake correction: only a still-SENT work may be deleted. */
    public void delete(LabWork work) {
        requireSent(work);
        labWorkRepository.delete(work);
    }

    /* ---------- guards ---------- */

    private void requireSent(LabWork work) {
        if (work.getReceivedDate() != null) {
            throw new DentalException(400, "LAB_LOCKED");
        }
    }

    private void requireCoherentDates(LocalDate sent, LocalDate expected, LocalDate received) {
        if (expected != null && sent != null && expected.isBefore(sent)) {
            throw new DentalException(400, "INVALID_DATES");
        }
        if (received != null && sent != null && received.isBefore(sent)) {
            throw new DentalException(400, "INVALID_DATES");
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
