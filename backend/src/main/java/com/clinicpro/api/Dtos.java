package com.clinicpro.api;

import com.clinicpro.domain.AccessLog;
import com.clinicpro.domain.AppUser;
import com.clinicpro.domain.Attachment;
import com.clinicpro.domain.CashClosing;
import com.clinicpro.domain.Consultation;
import com.clinicpro.domain.ModuleLicence;
import com.clinicpro.domain.Patient;
import com.clinicpro.domain.Payment;
import com.clinicpro.domain.ToothState;
import com.clinicpro.domain.ToothStateHistory;
import com.clinicpro.domain.Visit;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public final class Dtos {

    private Dtos() {
    }

    public record SetupDoctorRequest(
            @NotBlank @Size(min = 3, max = 64) String username,
            @NotBlank @Size(min = 8, max = 128) String password,
            @NotBlank @Size(max = 128) String fullName,
            @Pattern(regexp = "ar|fr") String language) {
    }

    public record LoginRequest(
            @NotBlank String username,
            @NotBlank String password) {
    }

    public record CreateUserRequest(
            @NotBlank @Size(min = 3, max = 64) String username,
            @NotBlank @Size(min = 8, max = 128) String password,
            @NotBlank @Size(max = 128) String fullName,
            @NotBlank String role,
            @Pattern(regexp = "ar|fr") String language) {
    }

    public record UpdateUserRequest(Boolean active) {
    }

    public record ModuleFlagRequest(boolean enabled) {
    }

    public record UserDto(Long id, String username, String fullName, String role,
                          String language, boolean active, boolean mustChangePassword,
                          LocalDateTime createdAt) {
        public static UserDto from(AppUser u) {
            return new UserDto(u.getId(), u.getUsername(), u.getFullName(), u.getRole().name(),
                    u.getLanguage(), u.isActive(), u.isMustChangePassword(), u.getCreatedAt());
        }
    }

    public record LoginResponse(String token, UserDto user) {
    }

    /**
     * One staff user's explicit medical-access state (doctor-only admin view).
     * grantedAt / grantedByName describe the ACTIVE grant; lastRevokedAt and
     * revokeCount summarise the kept history. Doctors are never listed here.
     */
    public record MedicalAccessDto(Long userId, String username, String fullName, String role,
                                   boolean userActive, boolean granted, LocalDateTime grantedAt,
                                   String grantedByName, LocalDateTime lastRevokedAt,
                                   long revokeCount) {
    }

    /** The caller's own grant state (any authenticated user): drives the read-only staff UI. */
    public record MedicalAccessMeDto(boolean granted, LocalDateTime grantedAt, String grantedByName) {
    }

    public record AccessLogDto(Long id, Long userId, String usernameTried, String action,
                               String target, String ip, boolean success, LocalDateTime createdAt) {
        public static AccessLogDto from(AccessLog a) {
            return new AccessLogDto(a.getId(), a.getUserId(), a.getUsernameTried(), a.getAction(),
                    a.getTarget(), a.getIp(), a.isSuccess(), a.getCreatedAt());
        }
    }

    public record ModuleDto(String moduleCode, boolean enabled, String plan,
                            LocalDate expiresAt, String dcReference, LocalDateTime syncedAt) {
        public static ModuleDto from(ModuleLicence m) {
            return new ModuleDto(m.getModuleCode().name(), m.isEnabled(), m.getPlan(),
                    m.getExpiresAt(), m.getDcReference(), m.getSyncedAt());
        }
    }

    /* ---------- Patients (Item 2) ---------- */

    public record PatientRequest(
            @NotBlank @Size(max = 64) String lastName,
            @NotBlank @Size(max = 64) String firstName,
            LocalDate birthDate,
            @Pattern(regexp = "M|F") String sex,
            @NotBlank @Size(max = 32) String phone,
            @Size(max = 32) String phone2,
            @Size(max = 64) String wilaya,
            @Size(max = 64) String commune,
            @Size(max = 255) String address,
            @Pattern(regexp = "CNAS|CASNOS|NONE") String coverage,
            @Size(max = 64) String coverageNo,
            @Size(max = 8) String bloodGroup,
            String allergies,
            String chronicNotes,
            String secretNotes) {
    }

    /**
     * Public patient view for RECEPTION / ASSISTANT.
     * There is deliberately NO secretNotes component: the JSON key never exists
     * in responses to non-doctor roles (medical secrecy enforced in the core).
     */
    public record PatientPublicDto(Long id, Long fileNo, String lastName, String firstName,
                                   LocalDate birthDate, String sex, String phone, String phone2,
                                   String wilaya, String commune, String address, String coverage,
                                   String coverageNo, String bloodGroup, String allergies,
                                   String chronicNotes, LocalDateTime createdAt, LocalDateTime updatedAt) {
        public static PatientPublicDto from(Patient p) {
            return new PatientPublicDto(p.getId(), p.getFileNo(), p.getLastName(), p.getFirstName(),
                    p.getBirthDate(), p.getSex() != null ? p.getSex().name() : null,
                    p.getPhone(), p.getPhone2(), p.getWilaya(), p.getCommune(), p.getAddress(),
                    p.getCoverage() != null ? p.getCoverage().name() : null, p.getCoverageNo(),
                    p.getBloodGroup(), p.getAllergies(), p.getChronicNotes(),
                    p.getCreatedAt(), p.getUpdatedAt());
        }
    }

    /* ---------- Visits: agenda + waiting queue, single flow (Item 3) ---------- */

    public record BookAppointmentRequest(
            @NotNull Long patientId,
            @NotNull LocalDate date,
            LocalTime time,
            @Size(max = 255) String reason) {
    }

    public record WalkInRequest(
            @NotNull Long patientId,
            @Size(max = 255) String reason) {
    }

    public record VisitStatusRequest(
            @NotBlank String status) {
    }

    /**
     * One row of the day flow. Patient data is limited to public desk fields
     * (file number, name, phone) — medical content never travels with a visit.
     */
    public record VisitDto(Long id, Long patientId, Long fileNo, String patientName,
                           String phone, LocalDate visitDate, LocalTime appointmentTime,
                           LocalTime arrivalTime, String type, String status, Integer queueNo,
                           String reason, Integer feeDzd, String bookingSource,
                           LocalDateTime createdAt, LocalDateTime updatedAt) {
        public static VisitDto from(Visit v) {
            Patient p = v.getPatient();
            return new VisitDto(v.getId(), p.getId(), p.getFileNo(),
                    p.getLastName() + " " + p.getFirstName(), p.getPhone(),
                    v.getVisitDate(), v.getAppointmentTime(), v.getArrivalTime(),
                    v.getType() != null ? v.getType().name() : null,
                    v.getStatus() != null ? v.getStatus().name() : null,
                    v.getQueueNo(), v.getReason(), v.getFeeDzd(),
                    // Rows from before Item C1 have no source stored: they were desk bookings.
                    v.getBookingSource() != null ? v.getBookingSource().name() : "DESK",
                    v.getCreatedAt(), v.getUpdatedAt());
        }
    }

    /* ---------- Booking & Comms: public booking page (Phase 3, Item C1) ---------- */

    /** The doctor's public booking link, as shown in the settings area. url is null until a slug exists. */
    public record BookingLinkDto(String slug, String url) {
    }

    /** One day of the public bookable window (today .. today+14). */
    public record PublicDayDto(String date, boolean open) {
    }

    /**
     * Everything the public page may know about the clinic: its own display
     * identity from clinic_settings and the bookable window. Deliberately NO
     * patient data of any kind.
     */
    public record PublicClinicInfoDto(String clinicName, String doctorName, String specialty,
                                      String address, String phone, String hours, boolean hasLogo,
                                      java.util.List<PublicDayDto> days) {
    }

    /**
     * A public booking submission. date/time/birthDate travel as STRINGS so
     * the API answers with its own error codes (INVALID_DATE / INVALID_TIME /
     * INVALID_BIRTHDATE) instead of a Jackson parse failure. `website` is the
     * honeypot: a field no human ever fills.
     */
    public record PublicBookingRequest(String fullName, String phone, String birthDate,
                                       String date, String time, String reason, String website) {
    }

    /** What the patient is shown after booking: their reference and slot. Nothing else. */
    public record PublicBookingResponse(String bookingRef, String date, String time) {
    }

    /* ---------- Consultations + attachments + patient history (Item 4) ---------- */

    public record ConsultationRequest(
            @Size(max = 4000) String complaint,
            @Size(max = 4000) String examination,
            @Size(max = 4000) String diagnosis,
            @Size(max = 4000) String plan,
            @Size(max = 32) String temperature,
            @Size(max = 32) String bloodPressure,
            @Size(max = 32) String pulse,
            @Size(max = 32) String weight,
            @Size(max = 32) String height) {
    }

    /** The consultation sheet — DOCTOR only, never serialised for other roles. */
    public record ConsultationDto(Long id, Long visitId, Long patientId,
                                  String complaint, String examination, String diagnosis, String plan,
                                  String temperature, String bloodPressure, String pulse,
                                  String weight, String height, Long doctorId,
                                  LocalDateTime createdAt, LocalDateTime updatedAt) {
        public static ConsultationDto from(Consultation c) {
            return new ConsultationDto(c.getId(), c.getVisit().getId(), c.getPatient().getId(),
                    c.getComplaint(), c.getExamination(), c.getDiagnosis(), c.getPlan(),
                    c.getTemperature(), c.getBloodPressure(), c.getPulse(), c.getWeight(),
                    c.getHeight(), c.getDoctorId(), c.getCreatedAt(), c.getUpdatedAt());
        }
    }

    /**
     * One row of a patient's visit history for NON-doctor roles: visit metadata
     * plus the hasConsultation flag only. There is deliberately NO diagnosis
     * component — medical content never travels to non-doctor roles.
     */
    public record PatientVisitHistoryDto(Long visitId, LocalDate visitDate, LocalTime appointmentTime,
                                         LocalTime arrivalTime, String type, String status,
                                         Integer queueNo, String reason, Integer feeDzd,
                                         boolean hasConsultation) {
        public static PatientVisitHistoryDto from(Visit v, boolean hasConsultation) {
            return new PatientVisitHistoryDto(v.getId(), v.getVisitDate(), v.getAppointmentTime(),
                    v.getArrivalTime(),
                    v.getType() != null ? v.getType().name() : null,
                    v.getStatus() != null ? v.getStatus().name() : null,
                    v.getQueueNo(), v.getReason(), v.getFeeDzd(), hasConsultation);
        }
    }

    /** Doctor variant of the history row — the only one that carries the diagnosis line. */
    public record PatientVisitHistoryDoctorDto(Long visitId, LocalDate visitDate, LocalTime appointmentTime,
                                               LocalTime arrivalTime, String type, String status,
                                               Integer queueNo, String reason, Integer feeDzd,
                                               boolean hasConsultation, String diagnosis) {
        public static PatientVisitHistoryDoctorDto from(Visit v, boolean hasConsultation, String diagnosis) {
            return new PatientVisitHistoryDoctorDto(v.getId(), v.getVisitDate(), v.getAppointmentTime(),
                    v.getArrivalTime(),
                    v.getType() != null ? v.getType().name() : null,
                    v.getStatus() != null ? v.getStatus().name() : null,
                    v.getQueueNo(), v.getReason(), v.getFeeDzd(), hasConsultation, diagnosis);
        }
    }

    /** Attachment metadata (never content) — listable by any authenticated role. */
    public record AttachmentDto(Long id, Long patientId, Long visitId, String fileName,
                                String mime, long sizeBytes, Long uploadedBy,
                                LocalDateTime createdAt) {
        public static AttachmentDto from(Attachment a) {
            return new AttachmentDto(a.getId(), a.getPatient().getId(),
                    a.getVisit() != null ? a.getVisit().getId() : null,
                    a.getFileName(), a.getMime(), a.getSizeBytes(), a.getUploadedBy(),
                    a.getCreatedAt());
        }
    }

    /* ---------- Drugs + prescriptions (Item 5) ---------- */

    public record DrugRequest(
            @NotBlank @Size(max = 128) String dci,
            @NotBlank @Size(max = 128) String brandName,
            @NotBlank @Size(max = 64) String form,
            @NotBlank @Size(max = 64) String dosage,
            @Size(max = 512) String defaultInstructions,
            Boolean active) {
    }

    public record DrugDto(Long id, String dci, String brandName, String form, String dosage,
                          String defaultInstructions, boolean active,
                          LocalDateTime createdAt, LocalDateTime updatedAt) {
        public static DrugDto from(com.clinicpro.domain.DrugCatalog d) {
            return new DrugDto(d.getId(), d.getDci(), d.getBrandName(), d.getForm(),
                    d.getDosage(), d.getDefaultInstructions(), d.isActive(),
                    d.getCreatedAt(), d.getUpdatedAt());
        }
    }

    /**
     * One prescription line as requested by the doctor: EITHER drugId (a
     * catalog pick — identity is snapshotted server-side) OR freeText (the
     * drug name typed by hand). Exactly one of the two must be present.
     */
    public record PrescriptionItemRequest(
            Long drugId,
            @Size(max = 255) String freeText,
            @Size(max = 64) String dosage,
            @Size(max = 128) String frequency,
            @Size(max = 64) String duration,
            @Size(max = 64) String quantity,
            @Size(max = 512) String instructions) {
    }

    public record CreatePrescriptionRequest(
            @NotNull @Size(min = 1, max = 50) java.util.List<@jakarta.validation.Valid PrescriptionItemRequest> items) {
    }

    public record DuplicatePrescriptionRequest(
            @NotNull Long consultationId) {
    }

    /** One prescription line as stored — snapshot text only, never live catalog data. */
    public record PrescriptionItemDto(Long id, Long drugId, boolean freeText,
                                      String dci, String brandName, String form,
                                      String dosage, String frequency, String duration,
                                      String quantity, String instructions) {
        public static PrescriptionItemDto from(com.clinicpro.domain.PrescriptionItem i) {
            return new PrescriptionItemDto(i.getId(), i.getDrugId(), i.isFreeText(),
                    i.getDciSnapshot(), i.getBrandSnapshot(), i.getFormSnapshot(),
                    i.getDosage(), i.getFrequency(), i.getDuration(), i.getQuantity(),
                    i.getInstructions());
        }
    }

    public record PrescriptionDto(Long id, Long consultationId, Long patientId, Long doctorId,
                                  int printedCount, LocalDateTime createdAt,
                                  java.util.List<PrescriptionItemDto> items) {
    }

    /** History row: the prescription plus its visit context and line count. */
    public record PrescriptionHistoryDto(Long id, Long consultationId, Long visitId,
                                         LocalDate visitDate, Long patientId, Long doctorId,
                                         int printedCount, LocalDateTime createdAt, int itemCount,
                                         java.util.List<PrescriptionItemDto> items) {
    }

    /* ---------- Clinic settings (Item 5 write path over Item 1 keys) ---------- */

    public record ClinicSettingsDto(String clinicName, String doctorName, String specialty,
                                    String phone, String address, String defaultFeeDzd,
                                    String prescriptionHeader, String prescriptionFooter,
                                    String clinicHours, String prescriptionTemplate,
                                    String clinicLogo) {
    }

    /** All fields optional: only the ones sent (non-null) are updated. */
    public record ClinicSettingsRequest(
            @Size(max = 512) String clinicName,
            @Size(max = 512) String doctorName,
            @Size(max = 512) String specialty,
            @Size(max = 512) String phone,
            @Size(max = 512) String address,
            @Size(max = 512) String defaultFeeDzd,
            @Size(max = 512) String prescriptionHeader,
            @Size(max = 512) String prescriptionFooter,
            @Size(max = 512) String clinicHours,
            @Size(max = 16) String prescriptionTemplate) {
    }

    /* ---------- Cash register: payments + daily closing (Item 6) ---------- */

    public record PaymentRequest(
            @NotNull Long patientId,
            Long visitId,
            @NotNull @jakarta.validation.constraints.Min(0) Integer amountDue,
            @NotNull @jakarta.validation.constraints.Min(0) Integer amountPaid,
            Boolean freeControle,
            /** Item D2 (additive, optional): attribute this receipt to a billed treatment stage. */
            Long treatmentStageId) {
    }

    /**
     * One issued receipt. Amounts are integer DZD. balanceAfter is the
     * patient's computed balance immediately after this receipt (SUM over his
     * receipts up to and including this one) — never a stored field.
     */
    public record PaymentDto(Long id, int receiptNo, int receiptYear,
                             Long patientId, Long fileNo, String patientName,
                             Long visitId, LocalDate visitDate,
                             int amountDue, int amountPaid, String method,
                             boolean freeControle, Long receivedBy, String receivedByName,
                             long balanceAfter, LocalDateTime createdAt,
                             /** Item D2 (additive): the treatment stage this receipt belongs to, if any. */
                             Long treatmentStageId) {
        public static PaymentDto from(Payment p, String receivedByName, long balanceAfter) {
            Patient patient = p.getPatient();
            Visit visit = p.getVisit();
            return new PaymentDto(p.getId(), p.getReceiptNo(), p.getReceiptYear(),
                    patient.getId(), patient.getFileNo(),
                    patient.getLastName() + " " + patient.getFirstName(),
                    visit != null ? visit.getId() : null,
                    visit != null ? visit.getVisitDate() : null,
                    p.getAmountDue(), p.getAmountPaid(),
                    p.getMethod() != null ? p.getMethod().name() : null,
                    p.isFreeControle(), p.getReceivedBy(), receivedByName,
                    balanceAfter, p.getCreatedAt(),
                    // getId() on the lazy proxy is safe without initialization.
                    p.getTreatmentStage() != null ? p.getTreatmentStage().getId() : null);
        }
    }

    /** A patient's computed balance: SUM(due) - SUM(paid) over all his receipts. */
    public record PatientBalanceDto(Long patientId, long totalDue, long totalPaid, long balance) {
    }

    public record CloseDayRequest(
            @NotNull LocalDate date,
            @NotNull @jakarta.validation.constraints.Min(0) Integer countedPaid) {
    }

    public record CashClosingDto(Long id, LocalDate closingDate, Long closedBy, String closedByName,
                                 int receiptsCount, int totalDue, int totalPaid, int countedPaid,
                                 int difference, LocalDateTime createdAt) {
        public static CashClosingDto from(CashClosing c, String closedByName) {
            return new CashClosingDto(c.getId(), c.getClosingDate(), c.getClosedBy(), closedByName,
                    c.getReceiptsCount(), c.getTotalDue(), c.getTotalPaid(), c.getCountedPaid(),
                    c.getDifference(), c.getCreatedAt());
        }
    }

    /** Live summary of one business day; `closing` is present only once the day is closed. */
    public record CashDayDto(LocalDate date, long receiptsCount, long totalDue, long totalPaid,
                             boolean closed, CashClosingDto closing) {
    }

    /* ---------- Basic reports (Item 7, spec §2 Core-7) ---------- */

    /** Visit counts per status over the period — all six statuses, zero-filled. */
    public record VisitStatusCountsDto(long booked, long waiting, long inConsult,
                                       long done, long noShow, long cancelled) {
    }

    /** Income over the period: what was charged vs what was actually taken in (integer DZD). */
    public record ReportIncomeDto(long totalDue, long totalPaid) {
    }

    /** One day of the month breakdown — only days with any visit or payment appear. */
    public record ReportDayDto(LocalDate date, long visitsTotal, long doneCount,
                               long noShowCount, long paidTotal) {
    }

    /**
     * Report summary for one day or one month.
     * - income is period-bound (payments issued inside the period).
     * - outstandingTotal is NOT period-bound: it is the CURRENT all-time sum of
     *   patient balances (SUM due − SUM paid over every payment ever issued).
     * - noShowRate follows the binding Item 7 definition (see ReportService):
     *   NO_SHOW appointments ÷ eligible appointments × 100, one decimal.
     *   noShowEligible exposes the denominator so the rate is auditable.
     * - days is empty in day mode; in month mode it holds the per-day breakdown.
     */
    public record ReportSummaryDto(String mode, LocalDate from, LocalDate to,
                                   long visitsTotal, VisitStatusCountsDto visitsByStatus,
                                   long walkIns, long appointments,
                                   long newPatients, long consultationsCount, long prescriptionsCount,
                                   ReportIncomeDto income, long outstandingTotal,
                                   double noShowRate, long noShowEligible,
                                   java.util.List<ReportDayDto> days) {
    }

    /* ---------- Backups (Item 8: local + encrypted export/import) ---------- */

    /**
     * One backup_log row for the backups screen. fileExists is false for
     * EXPORT rows (no server copy is ever kept), for IMPORT rows (the staged
     * tree is not a downloadable file), and for local rows whose file was
     * removed by retention pruning — the UI labels those «محذوفة (تقليم)».
     */
    public record BackupLogDto(Long id, String kind, String filePath, boolean encrypted,
                               long sizeBytes, Long createdBy, LocalDateTime createdAt,
                               boolean fileExists) {
        public static BackupLogDto from(com.clinicpro.domain.BackupLog b, boolean fileExists) {
            return new BackupLogDto(b.getId(), b.getKind().name(), b.getFilePath(), b.isEncrypted(),
                    b.getSizeBytes(), b.getCreatedBy(), b.getCreatedAt(), fileExists);
        }
    }

    /** The backups list plus the staged-restore flag the pending banner needs. */
    public record BackupListDto(boolean pendingRestore, java.util.List<BackupLogDto> backups) {
    }

    /** Export request: the doctor-chosen password (min 8 enforced in the service). */
    public record ExportBackupRequest(
            @NotBlank String password) {
    }

    /** Import answer: the archive was staged; the swap needs an app restart. */
    public record ImportStageDto(boolean staged, boolean restartRequired) {
    }

    /* ---------- Dental module (Phase 2, Item D1: FDI chart) ---------- */

    public record DentalProfileRequest(
            @NotBlank String dentition) {
    }

    public record ToothStateRequest(
            @NotBlank String condition,
            @Size(max = 255) String note) {
    }

    public record ToothStateDto(int toothFdi, String condition, String note,
                                Long updatedBy, LocalDateTime updatedAt) {
        public static ToothStateDto from(ToothState s) {
            return new ToothStateDto(s.getToothFdi(), s.getCondition().name(), s.getNote(),
                    s.getUpdatedBy(), s.getUpdatedAt());
        }
    }

    /** The chart read: the profile's dentition + current states of ITS FDI set only. */
    public record DentalChartDto(Long patientId, String dentition,
                                 java.util.List<ToothStateDto> states) {
    }

    public record DentalProfileDto(Long patientId, String dentition) {
    }

    /** One history row; newCondition == null means the state was CLEARED. */
    public record ToothHistoryDto(Long id, int toothFdi, String oldCondition, String newCondition,
                                  String note, Long changedBy, String changedByName,
                                  LocalDateTime createdAt) {
        public static ToothHistoryDto from(ToothStateHistory h, String changedByName) {
            return new ToothHistoryDto(h.getId(), h.getToothFdi(),
                    h.getOldCondition() != null ? h.getOldCondition().name() : null,
                    h.getNewCondition() != null ? h.getNewCondition().name() : null,
                    h.getNote(), h.getChangedBy(), changedByName, h.getCreatedAt());
        }
    }

    /* ---------- Dental module (Phase 2, Item D2: treatment plans) ---------- */

    public record TreatmentPlanRequest(
            @NotBlank @Size(max = 255) String title,
            Integer toothFdi) {
    }

    public record TreatmentStageRequest(
            @NotBlank @Size(max = 255) String title,
            @NotNull @jakarta.validation.constraints.Min(0) Integer priceDzd) {
    }

    /**
     * One stage with its DERIVED money view: collectedDzd is the sum of the
     * attributed receipts' amount_paid, paymentState is UNBILLED / UNPAID /
     * PARTIAL / PAID (never stored — see DentalPlanService).
     */
    public record TreatmentStageDto(Long id, Long planId, int seq, String title, int priceDzd,
                                    String status, String paymentState, long collectedDzd,
                                    long remainingDzd, LocalDateTime createdAt,
                                    LocalDateTime updatedAt) {
    }

    /** A plan with its stages and DERIVED totals (integer DZD, computed per read). */
    public record TreatmentPlanDto(Long id, Long patientId, String title, Integer toothFdi,
                                   String status, Long createdBy,
                                   long totalPrice, long billedTotal, long collectedTotal,
                                   long remainingOnPlan,
                                   java.util.List<TreatmentStageDto> stages,
                                   LocalDateTime createdAt, LocalDateTime updatedAt) {
    }

    /** What billing a stage returns: the due receipt the till just issued. */
    public record StageBillResultDto(Long stageId, Long paymentId, int receiptNo, int receiptYear,
                                     int amountDue, int amountPaid) {
    }

    /* ---------- Dental module (Phase 2, Item D3: laboratory works) ---------- */

    /**
     * Registering a send to the lab. sentDate defaults to today when absent;
     * a received date can NEVER be set at creation (receiving is its own
     * action). planId/stageId are optional context links.
     */
    public record LabWorkRequest(
            @NotNull Long patientId,
            @NotBlank @Size(max = 255) String labName,
            @NotBlank @Size(max = 255) String workDescription,
            Integer toothFdi,
            Long planId,
            Long stageId,
            LocalDate sentDate,
            LocalDate expectedDate,
            @Size(max = 1000) String notes) {
    }

    /** Editing a still-SENT work (links and patient are immutable). */
    public record LabWorkUpdateRequest(
            @NotBlank @Size(max = 255) String labName,
            @NotBlank @Size(max = 255) String workDescription,
            Integer toothFdi,
            LocalDate sentDate,
            LocalDate expectedDate,
            @Size(max = 1000) String notes) {
    }

    /** Receiving a work back; the date defaults to today when absent. */
    public record LabWorkReceiveRequest(LocalDate receivedDate) {
    }

    /**
     * One lab work with its DERIVED status: SENT / RECEIVED, plus the
     * OVERDUE flag (SENT and the expected date has passed) — never stored.
     */
    public record LabWorkDto(Long id, Long patientId, String patientName,
                             Long planId, Long stageId,
                             String labName, String workDescription, Integer toothFdi,
                             LocalDate sentDate, LocalDate expectedDate, LocalDate receivedDate,
                             String status, boolean overdue, String notes, Long createdBy,
                             LocalDateTime createdAt, LocalDateTime updatedAt) {
    }

    /* ---------- Dental module (Phase 2, Item D4: before/after case photos) ---------- */

    /**
     * One plan photo's metadata: the Phase-1 attachment metadata shape plus
     * the plan link and the BEFORE/AFTER kind. Metadata only — the image
     * bytes are clinical content and move through the doctor-only download.
     */
    public record PlanPhotoDto(Long id, Long planId, Long patientId, String kind,
                               String fileName, String mime, long sizeBytes,
                               Long uploadedBy, LocalDateTime createdAt) {
        public static PlanPhotoDto from(Attachment a) {
            return new PlanPhotoDto(a.getId(),
                    a.getPlan() != null ? a.getPlan().getId() : null,
                    a.getPatient().getId(),
                    a.getPhotoKind() != null ? a.getPhotoKind().name() : null,
                    a.getFileName(), a.getMime(), a.getSizeBytes(), a.getUploadedBy(),
                    a.getCreatedAt());
        }
    }

    /* ---------- Booking & Comms module (Phase 3, Item C2: messaging core) ---------- */

    /**
     * The comms settings as the doctor may see them: secrets are NEVER the
     * value — only {set, last4} — so this DTO can be rendered and logged
     * safely. last4 is null while the secret is unset.
     */
    public record CommsSettingsDto(boolean waEnabled, String waPhoneNumberId,
                                   boolean waAccessTokenSet, String waAccessTokenLast4,
                                   String waTemplateConfirmation, String waTemplateReminder,
                                   String waTemplateDelay, String waTemplateLang,
                                   boolean smsEnabled, String smsApiUrl,
                                   boolean smsApiKeySet, String smsApiKeyLast4,
                                   String smsSenderId) {
    }

    /**
     * Partial update: a null field is left untouched. For the two secrets,
     * an EMPTY string also means «keep the existing value» and the literal
     * «__CLEAR__» wipes it; any other value replaces it.
     */
    public record CommsSettingsRequest(Boolean waEnabled, String waPhoneNumberId,
                                       String waAccessToken,
                                       String waTemplateConfirmation, String waTemplateReminder,
                                       String waTemplateDelay, String waTemplateLang,
                                       Boolean smsEnabled, String smsApiUrl,
                                       String smsApiKey, String smsSenderId) {
    }

    /** A manual test send from the settings screen (kind TEST). */
    public record CommsTestRequest(String channel, String phone) {
    }

    /** Item C3: the delay-notice blast from the agenda screen (minutes 5..240). */
    public record DelayNotifyRequest(Integer minutes) {
    }

    /** Item C3: per-visit outcome counts of one delay blast (targeted = sent + failed). */
    public record DelayNotifyResultDto(int targeted, int sent, int failed, int skipped) {
    }

    /** One message_log row; patientName is null for unlinked (test) rows. */
    public record MessageLogDto(Long id, Long patientId, String patientName, Long visitId,
                                String channel, String kind, String templateName,
                                String recipientPhone, String paramsSummary, String status,
                                String providerMessageId, String errorSummary,
                                Long createdBy, LocalDateTime createdAt, LocalDateTime sentAt) {
        public static MessageLogDto from(com.clinicpro.domain.MessageLog m) {
            return new MessageLogDto(m.getId(),
                    m.getPatient() != null ? m.getPatient().getId() : null,
                    m.getPatient() != null
                            ? m.getPatient().getLastName() + " " + m.getPatient().getFirstName() : null,
                    m.getVisit() != null ? m.getVisit().getId() : null,
                    m.getChannel().name(), m.getKind().name(), m.getTemplateName(),
                    m.getRecipientPhone(), m.getParamsSummary(), m.getStatus().name(),
                    m.getProviderMessageId(), m.getErrorSummary(), m.getCreatedBy(),
                    m.getCreatedAt(), m.getSentAt());
        }
    }

    /* ---------- Specialty sheets (Phase 4, Item S1: definitions + editor) ---------- */

    /** One SELECT choice: the stored value plus its Arabic / French labels. */
    public record SheetOption(String value, String ar, String fr) {
    }

    /** One field definition inside a specialty sheet. options is null unless type = SELECT. */
    public record SheetFieldDto(Long id, Long sheetId, String key, String labelAr, String labelFr,
                                String type, java.util.List<SheetOption> options, String unit,
                                boolean required, int sort) {
    }

    /** One sheet definition with its fields in display order. */
    public record SpecialtySheetDto(Long id, String code, String nameAr, String nameFr,
                                    boolean active, boolean builtin, int sort, int fieldCount,
                                    java.util.List<SheetFieldDto> fields) {
    }

    public record SheetCreateRequest(
            @NotBlank @Size(max = 128) String nameAr,
            @NotBlank @Size(max = 128) String nameFr) {
    }

    /** Rename + activation toggle. active may be null (leave unchanged). */
    public record SheetUpdateRequest(
            @NotBlank @Size(max = 128) String nameAr,
            @NotBlank @Size(max = 128) String nameFr,
            Boolean active) {
    }

    public record SheetFieldCreateRequest(
            @NotBlank @Size(max = 64) String key,
            @NotBlank @Size(max = 128) String labelAr,
            @NotBlank @Size(max = 128) String labelFr,
            @NotBlank String type,
            java.util.List<SheetOption> options,
            @Size(max = 16) String unit,
            Boolean required) {
    }

    /** key is accepted only to refuse a change with FIELD_KEY_IMMUTABLE; it never moves. */
    public record SheetFieldUpdateRequest(
            @Size(max = 64) String key,
            @NotBlank @Size(max = 128) String labelAr,
            @NotBlank @Size(max = 128) String labelFr,
            @NotBlank String type,
            java.util.List<SheetOption> options,
            @Size(max = 16) String unit,
            Boolean required,
            Integer sort) {
    }

    /** The sheet's COMPLETE field-id list in the new display order. */
    public record SheetReorderRequest(
            @NotNull java.util.List<Long> fieldIds) {
    }

    /* ---------- Specialty sheets (Phase 4, Item S2: filling + history) ---------- */

    /**
     * Fill a sheet against a consultation. values maps field key → raw JSON
     * value (string for TEXT/NUMBER/DATE/TEXTAREA/SELECT, boolean or
     * "true"/"false" for CHECKBOX; numbers are also accepted for NUMBER).
     * A null values map means "all blank" (valid only when nothing is
     * required). The service validates and snapshots; see
     * ConsultationSheetService.
     */
    public record SheetFillRequest(
            @NotNull Long sheetId,
            java.util.Map<String, Object> values) {
    }

    /** Full replace of a filled entry's values — validated against the entry's OWN snapshot. */
    public record SheetFillUpdateRequest(
            java.util.Map<String, Object> values) {
    }

    /**
     * One filled value as rendered in the consultation panel and the patient
     * history. Everything is the fill-time snapshot: labels, type, unit,
     * required, sort and the SELECT option list come from the value row,
     * never from the (possibly since-edited) definition. value is the raw
     * stored text; valueLabelAr/Fr carry the chosen option's labels for
     * SELECT fields.
     */
    public record ConsultationSheetValueDto(String key, String labelAr, String labelFr,
                                            String type, String unit, boolean required, int sort,
                                            String value, String valueLabelAr, String valueLabelFr,
                                            java.util.List<SheetOption> options) {
    }

    /** One filled sheet entry on a consultation, with its snapshot values in display order. */
    public record ConsultationSheetDto(Long id, Long consultationId, Long sheetId,
                                       String sheetCode, String sheetNameAr, String sheetNameFr,
                                       java.util.List<ConsultationSheetValueDto> values,
                                       LocalDateTime createdAt, LocalDateTime updatedAt) {
    }

    /** Full patient view — DOCTOR only. The only DTO that carries secretNotes. */
    public record PatientFullDto(Long id, Long fileNo, String lastName, String firstName,
                                 LocalDate birthDate, String sex, String phone, String phone2,
                                 String wilaya, String commune, String address, String coverage,
                                 String coverageNo, String bloodGroup, String allergies,
                                 String chronicNotes, String secretNotes,
                                 LocalDateTime createdAt, LocalDateTime updatedAt) {
        public static PatientFullDto from(Patient p) {
            return new PatientFullDto(p.getId(), p.getFileNo(), p.getLastName(), p.getFirstName(),
                    p.getBirthDate(), p.getSex() != null ? p.getSex().name() : null,
                    p.getPhone(), p.getPhone2(), p.getWilaya(), p.getCommune(), p.getAddress(),
                    p.getCoverage() != null ? p.getCoverage().name() : null, p.getCoverageNo(),
                    p.getBloodGroup(), p.getAllergies(), p.getChronicNotes(), p.getSecretNotes(),
                    p.getCreatedAt(), p.getUpdatedAt());
        }
    }
}
