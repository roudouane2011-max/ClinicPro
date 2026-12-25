package com.clinicpro;

import com.clinicpro.domain.ModuleLicence;
import com.clinicpro.repo.AccessLogRepository;
import com.clinicpro.repo.ModuleLicenceRepository;
import com.clinicpro.repo.PaymentRepository;
import com.clinicpro.repo.TreatmentPlanRepository;
import com.clinicpro.repo.TreatmentStageRepository;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 2, Item D2 — treatment plans: stages with prices, billing through
 * the till (a due receipt), installments attributed to stages, derived
 * payment states and plan totals, and the Phase-1 money rules (global
 * overpayment cap, DAY_CLOSED, immutable receipts) proven UNCHANGED with
 * plan dues flowing through them. Isolated test DB.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:sqlite:${java.io.tmpdir}/clinicpro-dentalplans-test.db",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "clinicpro.data-dir=${java.io.tmpdir}/clinicpro-dentalplans-test-data"
})
class ClinicProDentalPlansTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ModuleLicenceRepository licenceRepository;

    @Autowired
    TreatmentPlanRepository planRepository;

    @Autowired
    TreatmentStageRepository stageRepository;

    @Autowired
    PaymentRepository paymentRepository;

    @Autowired
    AccessLogRepository accessLogRepository;

    private final ObjectMapper mapper = new ObjectMapper();

    private static String doctorToken;
    private static String receptionToken;
    private static String assistantToken;
    private static long patientId;
    private static long patient2Id;
    private static long planId;
    private static long stage1Id;
    private static long stage2Id;
    private static long plan2Id;
    private static long plan3Id;
    private static long stageAId;
    private static long stageBId;

    private void setDentalEnabled(boolean enabled) {
        ModuleLicence licence = licenceRepository
                .findByModuleCode(ModuleLicence.ModuleCode.DENTAL).orElseThrow();
        licence.setEnabled(enabled);
        licenceRepository.save(licence);
    }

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
                                + "\",\"fullName\":\"" + username + "\",\"role\":\"" + role + "\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
    }

    private long createPatient(String token, String lastName) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/patients")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lastName\":\"" + lastName + "\",\"firstName\":\"Test\",\"sex\":\"M\","
                                + "\"phone\":\"0655555555\",\"coverage\":\"CNAS\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private String attributedPay(long patient, long stage, int paid) {
        return "{\"patientId\":" + patient + ",\"treatmentStageId\":" + stage
                + ",\"amountDue\":0,\"amountPaid\":" + paid + ",\"freeControle\":false}";
    }

    @Test
    @Order(1)
    void setupUsersAndPatients() throws Exception {
        mockMvc.perform(post("/api/setup/first-doctor")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dr.plan\",\"password\":\"DoctorPass1\",\"fullName\":\"Dr Plan\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
        doctorToken = login("dr.plan", "DoctorPass1");
        createUser("rec.plan", "ReceptionPass1", "RECEPTION");
        createUser("ast.plan", "AssistantPass1", "ASSISTANT");
        receptionToken = login("rec.plan", "ReceptionPass1");
        assistantToken = login("ast.plan", "AssistantPass1");
        patientId = createPatient(receptionToken, "PlanPatient");
        patient2Id = createPatient(receptionToken, "OtherPatient");
        assertFalse(licenceRepository.findByModuleCode(ModuleLicence.ModuleCode.DENTAL)
                .orElseThrow().isEnabled());
    }

    @Test
    @Order(2)
    void moduleDisabledBlocksPlans() throws Exception {
        mockMvc.perform(post("/api/dental/patients/" + patientId + "/plans")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Plan X\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
        mockMvc.perform(get("/api/dental/patients/" + patientId + "/plans")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
        assertEquals(0, planRepository.count());
    }

    @Test
    @Order(3)
    void roleGatesOnReadsAndWrites() throws Exception {
        setDentalEnabled(true);
        // Assistant: no reads, no writes
        mockMvc.perform(get("/api/dental/patients/" + patientId + "/plans")
                        .header("Authorization", "Bearer " + assistantToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("DOCTOR_OR_RECEPTION_ONLY"));
        mockMvc.perform(post("/api/dental/patients/" + patientId + "/plans")
                        .header("Authorization", "Bearer " + assistantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Plan X\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("DOCTOR_ONLY"));
        // Reception: reads OK (empty), writes refused
        mockMvc.perform(get("/api/dental/patients/" + patientId + "/plans")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(post("/api/dental/patients/" + patientId + "/plans")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Plan X\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("DOCTOR_ONLY"));
        // Unknown patient / plan / stage -> 404
        mockMvc.perform(get("/api/dental/patients/999999/plans")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/dental/plans/999999")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("PLAN_NOT_FOUND"));
        mockMvc.perform(post("/api/dental/stages/999999/bill")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("STAGE_NOT_FOUND"));
    }

    @Test
    @Order(4)
    void planAndStageCrud() throws Exception {
        MvcResult created = mockMvc.perform(post("/api/dental/patients/" + patientId + "/plans")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Plan complet\",\"toothFdi\":26}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.toothFdi").value(26))
                .andExpect(jsonPath("$.totalPrice").value(0))
                .andExpect(jsonPath("$.stages.length()").value(0))
                .andReturn();
        planId = mapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        // A tooth number that exists in neither dentition is refused
        mockMvc.perform(post("/api/dental/patients/" + patientId + "/plans")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Bad tooth\",\"toothFdi\":99}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_TOOTH"));

        MvcResult s1 = mockMvc.perform(post("/api/dental/plans/" + planId + "/stages")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Nettoyage\",\"priceDzd\":3000}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.seq").value(1))
                .andExpect(jsonPath("$.status").value("PLANNED"))
                .andExpect(jsonPath("$.paymentState").value("UNBILLED"))
                .andExpect(jsonPath("$.collectedDzd").value(0))
                .andReturn();
        stage1Id = mapper.readTree(s1.getResponse().getContentAsString()).get("id").asLong();

        MvcResult s2 = mockMvc.perform(post("/api/dental/plans/" + planId + "/stages")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Obturation\",\"priceDzd\":5000}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.seq").value(2))
                .andReturn();
        stage2Id = mapper.readTree(s2.getResponse().getContentAsString()).get("id").asLong();

        // Plan edit (title + clear the tooth) and a stage edit while unbilled
        mockMvc.perform(put("/api/dental/plans/" + planId)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Plan complet v2\",\"toothFdi\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Plan complet v2"));
        mockMvc.perform(put("/api/dental/stages/" + stage2Id)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Obturation composite\",\"priceDzd\":5000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Obturation composite"));

        // Derived totals before any billing
        mockMvc.perform(get("/api/dental/plans/" + planId)
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPrice").value(8000))
                .andExpect(jsonPath("$.billedTotal").value(0))
                .andExpect(jsonPath("$.collectedTotal").value(0))
                .andExpect(jsonPath("$.remainingOnPlan").value(0))
                .andExpect(jsonPath("$.stages.length()").value(2));
        mockMvc.perform(get("/api/dental/patients/" + patientId + "/plans")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    @Order(5)
    void billingFlowIssuesDueReceipt() throws Exception {
        // A PLANNED stage cannot be billed
        mockMvc.perform(post("/api/dental/stages/" + stage1Id + "/bill")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("STAGE_NOT_DONE"));
        // Reception cannot bill (doctor-only write)
        mockMvc.perform(post("/api/dental/stages/" + stage1Id + "/done")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/dental/stages/" + stage1Id + "/done")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"))
                .andExpect(jsonPath("$.paymentState").value("UNBILLED"));
        mockMvc.perform(post("/api/dental/stages/" + stage1Id + "/done")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("STAGE_ALREADY_DONE"));

        // Billing issues receipt #1: due 3000, paid 0, stage linked
        mockMvc.perform(post("/api/dental/stages/" + stage1Id + "/bill")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.stageId").value((int) stage1Id))
                .andExpect(jsonPath("$.receiptNo").value(1))
                .andExpect(jsonPath("$.amountDue").value(3000))
                .andExpect(jsonPath("$.amountPaid").value(0));
        mockMvc.perform(post("/api/dental/stages/" + stage1Id + "/bill")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("ALREADY_BILLED"));

        // The due row flows into the Phase-1 patient balance unchanged
        mockMvc.perform(get("/api/patients/" + patientId + "/balance")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalDue").value(3000))
                .andExpect(jsonPath("$.totalPaid").value(0))
                .andExpect(jsonPath("$.balance").value(3000));
        // ... and the patient history shows it carrying the stage id
        mockMvc.perform(get("/api/patients/" + patientId + "/payments")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].treatmentStageId").value((int) stage1Id))
                .andExpect(jsonPath("$[0].amountDue").value(3000));

        // A billed stage is locked: no edit, no delete
        mockMvc.perform(put("/api/dental/stages/" + stage1Id)
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Nettoyage\",\"priceDzd\":3500}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("STAGE_LOCKED"));
        mockMvc.perform(delete("/api/dental/stages/" + stage1Id)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("STAGE_LOCKED"));

        // Stage view: BILLED + UNPAID, nothing collected yet
        mockMvc.perform(get("/api/dental/plans/" + planId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.billedTotal").value(3000))
                .andExpect(jsonPath("$.remainingOnPlan").value(3000))
                .andExpect(jsonPath("$.stages[0].paymentState").value("UNPAID"))
                .andExpect(jsonPath("$.stages[0].remainingDzd").value(3000));
    }

    @Test
    @Order(6)
    void attributedInstallmentsSettleTheStage() throws Exception {
        // Partial installment attributed to the stage
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(attributedPay(patientId, stage1Id, 1000)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.receiptNo").value(2))
                .andExpect(jsonPath("$.treatmentStageId").value((int) stage1Id));
        mockMvc.perform(get("/api/dental/plans/" + planId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stages[0].paymentState").value("PARTIAL"))
                .andExpect(jsonPath("$.stages[0].collectedDzd").value(1000))
                .andExpect(jsonPath("$.stages[0].remainingDzd").value(2000))
                .andExpect(jsonPath("$.collectedTotal").value(1000))
                .andExpect(jsonPath("$.remainingOnPlan").value(2000));

        // The rest settles it
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(attributedPay(patientId, stage1Id, 2000)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.receiptNo").value(3));
        mockMvc.perform(get("/api/dental/plans/" + planId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stages[0].paymentState").value("PAID"))
                .andExpect(jsonPath("$.stages[0].collectedDzd").value(3000))
                .andExpect(jsonPath("$.remainingOnPlan").value(0));
        mockMvc.perform(get("/api/patients/" + patientId + "/balance")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(0));

        // The Phase-1 global overpayment cap still holds (balance is 0)
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":" + patientId
                                + ",\"amountDue\":0,\"amountPaid\":1,\"freeControle\":false}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("OVERPAYMENT"));
        // Attribution validation: unbilled stage / other patient / unknown stage
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(attributedPay(patientId, stage2Id, 100)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("STAGE_NOT_BILLABLE"));
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(attributedPay(patient2Id, stage1Id, 100)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("PATIENT_MISMATCH"));
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(attributedPay(patientId, 999999L, 100)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("STAGE_NOT_FOUND"));
        // The assistant still cannot take money at all
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + assistantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(attributedPay(patientId, stage1Id, 100)))
                .andExpect(status().isForbidden());
        assertEquals(3, paymentRepository.count());
    }

    @Test
    @Order(7)
    void deleteRulesAndPlanCompletion() throws Exception {
        // A DONE stage cannot be deleted
        mockMvc.perform(post("/api/dental/stages/" + stage2Id + "/done")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/dental/stages/" + stage2Id)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("STAGE_NOT_PLANNED"));
        // Bill it (receipt #4), then the plan can complete: every stage billed
        mockMvc.perform(post("/api/dental/stages/" + stage2Id + "/bill")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.receiptNo").value(4))
                .andExpect(jsonPath("$.amountDue").value(5000));
        mockMvc.perform(post("/api/dental/plans/" + planId + "/complete")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.totalPrice").value(8000))
                .andExpect(jsonPath("$.billedTotal").value(8000))
                .andExpect(jsonPath("$.collectedTotal").value(3000))
                .andExpect(jsonPath("$.remainingOnPlan").value(5000));
        // A completed plan takes no new stages
        mockMvc.perform(post("/api/dental/plans/" + planId + "/stages")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Extra\",\"priceDzd\":100}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("PLAN_NOT_ACTIVE"));
        // The stage-2 due is owed on the patient balance
        mockMvc.perform(get("/api/patients/" + patientId + "/balance")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalDue").value(8000))
                .andExpect(jsonPath("$.totalPaid").value(3000))
                .andExpect(jsonPath("$.balance").value(5000));
        // Audit trail of the plan family
        assertTrue(accessLogRepository.countByActionAndSuccess("PLAN_CREATE", true) >= 1);
        assertTrue(accessLogRepository.countByActionAndSuccess("PLAN_STAGE_DONE", true) >= 2);
        assertTrue(accessLogRepository.countByActionAndSuccess("PLAN_STAGE_BILL", true) >= 2);
    }

    @Test
    @Order(8)
    void completeNeedsAllStagesBilledAndZeroPriceStageIsPaidAtOnce() throws Exception {
        MvcResult created = mockMvc.perform(post("/api/dental/patients/" + patientId + "/plans")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Plan deux\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        plan2Id = mapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        MvcResult s3 = mockMvc.perform(post("/api/dental/plans/" + plan2Id + "/stages")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Extraction\",\"priceDzd\":2000}"))
                .andExpect(status().isCreated())
                .andReturn();
        long stage3Id = mapper.readTree(s3.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/dental/plans/" + plan2Id + "/complete")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("PLAN_HAS_UNBILLED_STAGES"));

        // A 0-price stage: billed -> PAID immediately (collected 0 >= price 0)
        MvcResult sz = mockMvc.perform(post("/api/dental/plans/" + plan2Id + "/stages")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Controle\",\"priceDzd\":0}"))
                .andExpect(status().isCreated())
                .andReturn();
        long stageZId = mapper.readTree(sz.getResponse().getContentAsString()).get("id").asLong();
        mockMvc.perform(post("/api/dental/stages/" + stageZId + "/done")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/dental/stages/" + stageZId + "/bill")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.receiptNo").value(5))
                .andExpect(jsonPath("$.amountDue").value(0));
        mockMvc.perform(get("/api/dental/plans/" + plan2Id)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stages[1].paymentState").value("PAID"));

        // Deleting the PLANNED stage is allowed; then completion succeeds
        mockMvc.perform(delete("/api/dental/stages/" + stage3Id)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(true));
        assertEquals(1, stageRepository.findByPlanIdOrderBySeqAscIdAsc(plan2Id).size());
        mockMvc.perform(post("/api/dental/plans/" + plan2Id + "/complete")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    @Order(9)
    void cancelKeepsDuesAndBlocksFurtherBilling() throws Exception {
        MvcResult created = mockMvc.perform(post("/api/dental/patients/" + patientId + "/plans")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Plan trois\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        plan3Id = mapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        MvcResult sa = mockMvc.perform(post("/api/dental/plans/" + plan3Id + "/stages")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Couronne\",\"priceDzd\":7000}"))
                .andExpect(status().isCreated())
                .andReturn();
        stageAId = mapper.readTree(sa.getResponse().getContentAsString()).get("id").asLong();
        MvcResult sb = mockMvc.perform(post("/api/dental/plans/" + plan3Id + "/stages")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Bridge\",\"priceDzd\":9000}"))
                .andExpect(status().isCreated())
                .andReturn();
        stageBId = mapper.readTree(sb.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/dental/stages/" + stageAId + "/done")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/dental/stages/" + stageAId + "/bill")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.receiptNo").value(6))
                .andExpect(jsonPath("$.amountDue").value(7000));
        mockMvc.perform(post("/api/dental/stages/" + stageBId + "/done")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk());

        // Balance before cancel: 5000 (plan 1) + 7000 (stage A) = 12000 owed
        mockMvc.perform(get("/api/patients/" + patientId + "/balance")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(12000));

        mockMvc.perform(post("/api/dental/plans/" + plan3Id + "/cancel")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        // The billed due SURVIVES the cancellation — money owed is owed
        mockMvc.perform(get("/api/patients/" + patientId + "/balance")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(12000));
        // No further billing or stages on a cancelled plan
        mockMvc.perform(post("/api/dental/stages/" + stageBId + "/bill")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("PLAN_CANCELLED"));
        mockMvc.perform(post("/api/dental/plans/" + plan3Id + "/stages")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Extra\",\"priceDzd\":100}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("PLAN_CANCELLED"));
        // But the desk can still collect the cancelled plan's billed stage
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(attributedPay(patientId, stageAId, 7000)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.receiptNo").value(7));
        mockMvc.perform(get("/api/dental/plans/" + plan3Id)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stages[0].paymentState").value("PAID"))
                .andExpect(jsonPath("$.collectedTotal").value(7000));
        mockMvc.perform(get("/api/patients/" + patientId + "/balance")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalDue").value(15000))
                .andExpect(jsonPath("$.totalPaid").value(10000))
                .andExpect(jsonPath("$.balance").value(5000));
    }

    @Test
    @Order(10)
    void closedDayBlocksBilling() throws Exception {
        MvcResult created = mockMvc.perform(post("/api/dental/patients/" + patientId + "/plans")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Plan quatre\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long plan4Id = mapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();
        MvcResult s4 = mockMvc.perform(post("/api/dental/plans/" + plan4Id + "/stages")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Detartrage\",\"priceDzd\":1500}"))
                .andExpect(status().isCreated())
                .andReturn();
        long stage4Id = mapper.readTree(s4.getResponse().getContentAsString()).get("id").asLong();
        mockMvc.perform(post("/api/dental/stages/" + stage4Id + "/done")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk());

        // Close today exactly: 7 receipts, total paid 10000 (doctor-only action)
        String today = LocalDate.now().toString();
        mockMvc.perform(post("/api/cash/close")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\":\"" + today + "\",\"countedPaid\":10000}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.receiptsCount").value(7))
                .andExpect(jsonPath("$.totalDue").value(15000))
                .andExpect(jsonPath("$.totalPaid").value(10000));

        // Billing is a till issuance: the closed day locks it like any payment
        mockMvc.perform(post("/api/dental/stages/" + stage4Id + "/bill")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("DAY_CLOSED"));
        assertEquals(7, paymentRepository.count());

        // Module off again -> reads blocked even for the doctor; data intact after
        setDentalEnabled(false);
        mockMvc.perform(get("/api/dental/plans/" + planId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MODULE_DISABLED"));
        setDentalEnabled(true);
        mockMvc.perform(get("/api/dental/plans/" + planId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPrice").value(8000));
    }
}
