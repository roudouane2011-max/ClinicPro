package com.clinicpro;

import com.clinicpro.domain.Consultation;
import com.clinicpro.domain.Patient;
import com.clinicpro.domain.Payment;
import com.clinicpro.domain.Prescription;
import com.clinicpro.domain.Visit;
import com.clinicpro.repo.ConsultationRepository;
import com.clinicpro.repo.PatientRepository;
import com.clinicpro.repo.PaymentRepository;
import com.clinicpro.repo.PrescriptionRepository;
import com.clinicpro.repo.UserRepository;
import com.clinicpro.repo.VisitRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Item 7 — basic reports (spec §2 Core-7, acceptance 4): day/month activity,
 * income, and the no-show rate under its binding definition.
 *
 * FIXTURE APPROACH (declared): payments issued through the API are always
 * stamped server-today, so a multi-day income fixture cannot be built via
 * the API. The fixture is therefore written through the REPOSITORIES with
 * controlled created_at values (save → set createdAt → save again, because
 * @PrePersist stamps "now" on first insert), while users/logins and every
 * report call go through the real API. All expected numbers below are
 * hand-computed from the fixture table in {@link #setupAndFixture}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:sqlite:${java.io.tmpdir}/clinicpro-report-test.db",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "clinicpro.data-dir=${java.io.tmpdir}/clinicpro-report-test-data"
})
class ClinicProReportTest {

    @Autowired
    MockMvc mockMvc;
    @Autowired
    PatientRepository patientRepository;
    @Autowired
    VisitRepository visitRepository;
    @Autowired
    ConsultationRepository consultationRepository;
    @Autowired
    PrescriptionRepository prescriptionRepository;
    @Autowired
    PaymentRepository paymentRepository;
    @Autowired
    UserRepository userRepository;

    private final ObjectMapper mapper = new ObjectMapper();

    private static String doctorToken;
    private static String receptionToken;
    private static String assistantToken;

    private static final YearMonth MONTH = YearMonth.now();
    private static final YearMonth PREV_MONTH = MONTH.minusMonths(1);
    private static final LocalDate DAY_A = MONTH.atDay(3);
    private static final LocalDate DAY_B = MONTH.atDay(4);
    private static final LocalDate DAY_C = PREV_MONTH.atDay(10);
    private static final LocalDate EMPTY_DAY = MONTH.plusMonths(2).atDay(15);

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private void createUser(String username, String password, String role) throws Exception {
        mockMvc.perform(post("/api/admin/users")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password
                                + "\",\"fullName\":\"" + username + "\",\"role\":\"" + role
                                + "\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
    }

    /* ---------- fixture builders (repository-level, controlled timestamps) ---------- */

    private Patient mkPatient(long fileNo, String lastName, LocalDateTime createdAt) {
        Patient p = new Patient();
        p.setFileNo(fileNo);
        p.setLastName(lastName);
        p.setFirstName("Fixture");
        p.setSex(Patient.Sex.M);
        p.setPhone("060000000" + fileNo % 10);
        p.setCoverage(Patient.Coverage.NONE);
        p = patientRepository.save(p);
        p.setCreatedAt(createdAt); // @PrePersist stamped "now"; restamp, then merge
        return patientRepository.save(p);
    }

    private Visit mkVisit(Patient patient, LocalDate date, Visit.VisitType type, Visit.VisitStatus status) {
        Visit v = new Visit();
        v.setPatient(patient);
        v.setVisitDate(date);
        v.setType(type);
        v.setStatus(status);
        v.setReason("fixture");
        return visitRepository.save(v);
    }

    private Consultation mkConsultation(Visit visit, Long doctorId) {
        Consultation c = new Consultation();
        c.setVisit(visit);
        c.setPatient(visit.getPatient());
        c.setDoctorId(doctorId);
        c.setComplaint("fixture");
        return consultationRepository.save(c);
    }

    private void mkPrescription(Consultation consultation, Long doctorId) {
        Prescription rx = new Prescription();
        rx.setConsultation(consultation);
        rx.setPatient(consultation.getPatient());
        rx.setDoctorId(doctorId);
        prescriptionRepository.save(rx);
    }

    private void mkPayment(Patient patient, LocalDateTime at, int due, int paid, int receiptNo, Long doctorId) {
        Payment p = new Payment();
        p.setReceiptNo(receiptNo);
        p.setReceiptYear(at.getYear());
        p.setPatient(patient);
        p.setAmountDue(due);
        p.setAmountPaid(paid);
        p.setMethod(Payment.PaymentMethod.CASH);
        p.setFreeControle(false);
        p.setReceivedBy(doctorId);
        p = paymentRepository.save(p);
        p.setCreatedAt(at); // @PrePersist stamped "now"; restamp, then merge
        paymentRepository.save(p);
    }

    /**
     * Fixture (all expected report numbers are computed from this table):
     *
     * Patients: pOld created DAY_C · pNewA created DAY_A · pNewB created DAY_B.
     *
     * DAY_A (month M): APPT DONE, APPT DONE, APPT NO_SHOW, APPT WAITING,
     *   APPT CANCELLED, APPT BOOKED, WALK_IN DONE, WALK_IN WAITING
     *   → total 8 · BOOKED 1 WAITING 2 IN_CONSULT 0 DONE 3 NO_SHOW 1 CANCELLED 1
     *   → walkIns 2, appointments 6, newPatients 1
     *   → eligible = DONE+DONE+NO_SHOW+WAITING = 4 → rate 1/4 = 25.0
     *   → consultations 2, prescriptions 1
     *   → payments: due 2000/paid 2000 + due 1500/paid 500 → due 3500, paid 2500
     * DAY_B (month M): APPT DONE, WALK_IN DONE, APPT NO_SHOW
     *   → total 3 · DONE 2 NO_SHOW 1 · walkIns 1, appointments 2, newPatients 1
     *   → eligible 2 → rate 50.0 · consultations 1, prescriptions 0
     *   → payments: due 1000/paid 1000
     * DAY_C (month M-1): APPT DONE, APPT NO_SHOW
     *   → total 2 · DONE 1 NO_SHOW 1 · newPatients 1 (pOld) · eligible 2 → 50.0
     *   → payments: due 3000/paid 1000
     * MONTH M: total 11 · DONE 5 NO_SHOW 2 · walkIns 3, appointments 8,
     *   newPatients 2, consultations 3, prescriptions 1, income due 4500 paid 3500,
     *   eligible 6 → rate 33.3 · days[] = [A, B]
     * ALL-TIME outstanding: due 7500 − paid 4500 = 3000 (partial A2 1000 + partial C1 2000).
     */
    @Test
    @Order(1)
    void setupAndFixture() throws Exception {
        mockMvc.perform(post("/api/setup/first-doctor")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"report.doctor\",\"password\":\"ReportDoc123\","
                                + "\"fullName\":\"Report Doctor\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
        doctorToken = login("report.doctor", "ReportDoc123");
        createUser("report.reception", "ReportRec123", "RECEPTION");
        createUser("report.assistant", "ReportAsst123", "ASSISTANT");
        receptionToken = login("report.reception", "ReportRec123");
        assistantToken = login("report.assistant", "ReportAsst123");
        Long doctorId = userRepository.findByUsername("report.doctor").orElseThrow().getId();

        Patient pOld = mkPatient(9001L, "Oldtimer", DAY_C.atTime(9, 0));
        Patient pNewA = mkPatient(9002L, "Newalpha", DAY_A.atTime(9, 0));
        Patient pNewB = mkPatient(9003L, "Newbeta", DAY_B.atTime(9, 0));

        // DAY_A
        Visit a1 = mkVisit(pOld, DAY_A, Visit.VisitType.APPOINTMENT, Visit.VisitStatus.DONE);
        mkVisit(pNewA, DAY_A, Visit.VisitType.APPOINTMENT, Visit.VisitStatus.DONE);
        mkVisit(pOld, DAY_A, Visit.VisitType.APPOINTMENT, Visit.VisitStatus.NO_SHOW);
        mkVisit(pNewA, DAY_A, Visit.VisitType.APPOINTMENT, Visit.VisitStatus.WAITING);
        mkVisit(pOld, DAY_A, Visit.VisitType.APPOINTMENT, Visit.VisitStatus.CANCELLED);
        mkVisit(pNewA, DAY_A, Visit.VisitType.APPOINTMENT, Visit.VisitStatus.BOOKED);
        Visit a7 = mkVisit(pNewA, DAY_A, Visit.VisitType.WALK_IN, Visit.VisitStatus.DONE);
        mkVisit(pOld, DAY_A, Visit.VisitType.WALK_IN, Visit.VisitStatus.WAITING);
        Consultation a1Sheet = mkConsultation(a1, doctorId);
        mkConsultation(a7, doctorId);
        mkPrescription(a1Sheet, doctorId);
        mkPayment(pOld, DAY_A.atTime(11, 0), 2000, 2000, 1, doctorId);
        mkPayment(pNewA, DAY_A.atTime(12, 0), 1500, 500, 2, doctorId);

        // DAY_B
        Visit b1 = mkVisit(pNewB, DAY_B, Visit.VisitType.APPOINTMENT, Visit.VisitStatus.DONE);
        mkVisit(pOld, DAY_B, Visit.VisitType.WALK_IN, Visit.VisitStatus.DONE);
        mkVisit(pNewB, DAY_B, Visit.VisitType.APPOINTMENT, Visit.VisitStatus.NO_SHOW);
        mkConsultation(b1, doctorId);
        mkPayment(pNewB, DAY_B.atTime(11, 0), 1000, 1000, 3, doctorId);

        // DAY_C (previous month)
        mkVisit(pOld, DAY_C, Visit.VisitType.APPOINTMENT, Visit.VisitStatus.DONE);
        mkVisit(pOld, DAY_C, Visit.VisitType.APPOINTMENT, Visit.VisitStatus.NO_SHOW);
        mkPayment(pOld, DAY_C.atTime(11, 0), 3000, 1000, 4, doctorId);
    }

    @Test
    @Order(2)
    void dayReportDayA_exactNumbers() throws Exception {
        mockMvc.perform(get("/api/reports/summary").param("date", DAY_A.toString())
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("day"))
                .andExpect(jsonPath("$.visitsTotal").value(8))
                .andExpect(jsonPath("$.visitsByStatus.booked").value(1))
                .andExpect(jsonPath("$.visitsByStatus.waiting").value(2))
                .andExpect(jsonPath("$.visitsByStatus.inConsult").value(0))
                .andExpect(jsonPath("$.visitsByStatus.done").value(3))
                .andExpect(jsonPath("$.visitsByStatus.noShow").value(1))
                .andExpect(jsonPath("$.visitsByStatus.cancelled").value(1))
                .andExpect(jsonPath("$.walkIns").value(2))
                .andExpect(jsonPath("$.appointments").value(6))
                .andExpect(jsonPath("$.newPatients").value(1))
                .andExpect(jsonPath("$.consultationsCount").value(2))
                .andExpect(jsonPath("$.prescriptionsCount").value(1))
                .andExpect(jsonPath("$.income.totalDue").value(3500))
                .andExpect(jsonPath("$.income.totalPaid").value(2500))
                .andExpect(jsonPath("$.outstandingTotal").value(3000))
                // 1 NO_SHOW of 4 eligible (CANCELLED + BOOKED excluded — proven by the fixture)
                .andExpect(jsonPath("$.noShowEligible").value(4))
                .andExpect(jsonPath("$.noShowRate").value(25.0))
                .andExpect(jsonPath("$.days").isEmpty());
    }

    @Test
    @Order(3)
    void dayReportDayB_exactNumbers() throws Exception {
        mockMvc.perform(get("/api/reports/summary").param("date", DAY_B.toString())
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visitsTotal").value(3))
                .andExpect(jsonPath("$.visitsByStatus.done").value(2))
                .andExpect(jsonPath("$.visitsByStatus.noShow").value(1))
                .andExpect(jsonPath("$.walkIns").value(1))
                .andExpect(jsonPath("$.appointments").value(2))
                .andExpect(jsonPath("$.newPatients").value(1))
                .andExpect(jsonPath("$.consultationsCount").value(1))
                .andExpect(jsonPath("$.prescriptionsCount").value(0))
                .andExpect(jsonPath("$.income.totalDue").value(1000))
                .andExpect(jsonPath("$.income.totalPaid").value(1000))
                .andExpect(jsonPath("$.noShowEligible").value(2))
                .andExpect(jsonPath("$.noShowRate").value(50.0));
    }

    @Test
    @Order(4)
    void monthReport_aggregatesAndDayBreakdown() throws Exception {
        mockMvc.perform(get("/api/reports/summary").param("month", MONTH.toString())
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("month"))
                .andExpect(jsonPath("$.from").value(MONTH.atDay(1).toString()))
                .andExpect(jsonPath("$.to").value(MONTH.atEndOfMonth().toString()))
                .andExpect(jsonPath("$.visitsTotal").value(11))
                .andExpect(jsonPath("$.visitsByStatus.booked").value(1))
                .andExpect(jsonPath("$.visitsByStatus.waiting").value(2))
                .andExpect(jsonPath("$.visitsByStatus.done").value(5))
                .andExpect(jsonPath("$.visitsByStatus.noShow").value(2))
                .andExpect(jsonPath("$.visitsByStatus.cancelled").value(1))
                .andExpect(jsonPath("$.walkIns").value(3))
                .andExpect(jsonPath("$.appointments").value(8))
                .andExpect(jsonPath("$.newPatients").value(2))
                .andExpect(jsonPath("$.consultationsCount").value(3))
                .andExpect(jsonPath("$.prescriptionsCount").value(1))
                .andExpect(jsonPath("$.income.totalDue").value(4500))
                .andExpect(jsonPath("$.income.totalPaid").value(3500))
                .andExpect(jsonPath("$.outstandingTotal").value(3000))
                .andExpect(jsonPath("$.noShowEligible").value(6))
                .andExpect(jsonPath("$.noShowRate").value(33.3))
                .andExpect(jsonPath("$.days.length()").value(2))
                .andExpect(jsonPath("$.days[0].date").value(DAY_A.toString()))
                .andExpect(jsonPath("$.days[0].visitsTotal").value(8))
                .andExpect(jsonPath("$.days[0].doneCount").value(3))
                .andExpect(jsonPath("$.days[0].noShowCount").value(1))
                .andExpect(jsonPath("$.days[0].paidTotal").value(2500))
                .andExpect(jsonPath("$.days[1].date").value(DAY_B.toString()))
                .andExpect(jsonPath("$.days[1].visitsTotal").value(3))
                .andExpect(jsonPath("$.days[1].doneCount").value(2))
                .andExpect(jsonPath("$.days[1].noShowCount").value(1))
                .andExpect(jsonPath("$.days[1].paidTotal").value(1000));
    }

    @Test
    @Order(5)
    void monthEqualsSumOfItsDays() throws Exception {
        // Month figures must equal the sum of the two day reports (A + B) —
        // and must NOT leak the previous month's day C.
        String monthBody = mockMvc.perform(get("/api/reports/summary").param("month", MONTH.toString())
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String aBody = mockMvc.perform(get("/api/reports/summary").param("date", DAY_A.toString())
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String bBody = mockMvc.perform(get("/api/reports/summary").param("date", DAY_B.toString())
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var m = mapper.readTree(monthBody);
        var a = mapper.readTree(aBody);
        var b = mapper.readTree(bBody);
        org.junit.jupiter.api.Assertions.assertEquals(
                a.get("visitsTotal").asLong() + b.get("visitsTotal").asLong(), m.get("visitsTotal").asLong());
        org.junit.jupiter.api.Assertions.assertEquals(
                a.get("income").get("totalPaid").asLong() + b.get("income").get("totalPaid").asLong(),
                m.get("income").get("totalPaid").asLong());
        org.junit.jupiter.api.Assertions.assertEquals(
                a.get("visitsByStatus").get("done").asLong() + b.get("visitsByStatus").get("done").asLong(),
                m.get("visitsByStatus").get("done").asLong());
        org.junit.jupiter.api.Assertions.assertEquals(11, m.get("visitsTotal").asLong(),
                "previous-month visits must be excluded");
    }

    @Test
    @Order(6)
    void previousMonthReport_onlyItsOwnData() throws Exception {
        mockMvc.perform(get("/api/reports/summary").param("month", PREV_MONTH.toString())
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visitsTotal").value(2))
                .andExpect(jsonPath("$.visitsByStatus.done").value(1))
                .andExpect(jsonPath("$.visitsByStatus.noShow").value(1))
                .andExpect(jsonPath("$.newPatients").value(1))
                .andExpect(jsonPath("$.income.totalDue").value(3000))
                .andExpect(jsonPath("$.income.totalPaid").value(1000))
                .andExpect(jsonPath("$.noShowRate").value(50.0))
                .andExpect(jsonPath("$.days.length()").value(1))
                .andExpect(jsonPath("$.days[0].date").value(DAY_C.toString()))
                .andExpect(jsonPath("$.days[0].paidTotal").value(1000));
        // Day C on its own
        mockMvc.perform(get("/api/reports/summary").param("date", DAY_C.toString())
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visitsTotal").value(2))
                .andExpect(jsonPath("$.income.totalDue").value(3000));
    }

    @Test
    @Order(7)
    void emptyDay_allZeros() throws Exception {
        mockMvc.perform(get("/api/reports/summary").param("date", EMPTY_DAY.toString())
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visitsTotal").value(0))
                .andExpect(jsonPath("$.newPatients").value(0))
                .andExpect(jsonPath("$.income.totalDue").value(0))
                .andExpect(jsonPath("$.income.totalPaid").value(0))
                .andExpect(jsonPath("$.noShowEligible").value(0))
                .andExpect(jsonPath("$.noShowRate").value(0.0))
                // outstanding is all-time: still 3000 even on an empty day
                .andExpect(jsonPath("$.outstandingTotal").value(3000));
    }

    @Test
    @Order(8)
    void receptionAllowed_assistantForbidden_anonymousUnauthorized() throws Exception {
        mockMvc.perform(get("/api/reports/summary").param("date", DAY_A.toString())
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visitsTotal").value(8))
                .andExpect(jsonPath("$.income.totalPaid").value(2500));
        mockMvc.perform(get("/api/reports/summary").param("date", DAY_A.toString())
                        .header("Authorization", "Bearer " + assistantToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/reports/summary").param("month", MONTH.toString())
                        .header("Authorization", "Bearer " + assistantToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/reports/summary").param("date", DAY_A.toString()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Order(9)
    void badMonth_rejected() throws Exception {
        mockMvc.perform(get("/api/reports/summary").param("month", "2026-13")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isBadRequest());
    }
}
