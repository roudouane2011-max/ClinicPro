package com.clinicpro;

import com.clinicpro.repo.AccessLogRepository;
import com.clinicpro.repo.CashClosingRepository;
import com.clinicpro.repo.PaymentRepository;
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

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Item 6 — cash register: partial payments / installments / computed
 * balances, numbered receipts, free contrôle, and the daily closing that is
 * REFUSED on any difference. The heart of the suite is acceptance 2: a
 * partial payment shows as an outstanding balance, and the closing totals
 * match the sum of the receipts EXACTLY (integer dinars).
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:sqlite:${java.io.tmpdir}/clinicpro-cash-test.db",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "clinicpro.data-dir=${java.io.tmpdir}/clinicpro-cash-test-data"
})
class ClinicProCashTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    PaymentRepository paymentRepository;

    @Autowired
    CashClosingRepository closingRepository;

    @Autowired
    AccessLogRepository accessLogRepository;

    private final ObjectMapper mapper = new ObjectMapper();

    private static String doctorToken;
    private static String receptionToken;
    private static String assistantToken;
    private static long patientId;
    private static long visitId;
    private static long payment1Id;
    private static long payment2Id;

    private static final String TODAY = LocalDate.now().toString();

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

    private String payJson(Long visit, int due, int paid, boolean free) {
        return "{\"patientId\":" + patientId
                + (visit != null ? ",\"visitId\":" + visit : "")
                + ",\"amountDue\":" + due + ",\"amountPaid\":" + paid
                + ",\"freeControle\":" + free + "}";
    }

    @Test
    @Order(1)
    void setupUsers() throws Exception {
        mockMvc.perform(post("/api/setup/first-doctor")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dr.cash\",\"password\":\"DoctorPass1\",\"fullName\":\"Dr Cash\",\"language\":\"ar\"}"))
                .andExpect(status().isCreated());
        doctorToken = login("dr.cash", "DoctorPass1");
        createUser("rec.cash", "ReceptionPass1", "RECEPTION");
        createUser("asst.cash", "AssistantPass1", "ASSISTANT");
        receptionToken = login("rec.cash", "ReceptionPass1");
        assistantToken = login("asst.cash", "AssistantPass1");
    }

    @Test
    @Order(2)
    void unauthenticatedRequestsGet401() throws Exception {
        mockMvc.perform(post("/api/payments").contentType(MediaType.APPLICATION_JSON)
                        .content(payJson(null, 100, 100, false)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/payments")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/patients/1/balance")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/patients/1/payments")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/payments/1/receipt")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/cash/day")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/cash/close").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\":\"" + TODAY + "\",\"countedPaid\":0}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Order(3)
    void patientAndWalkInVisit() throws Exception {
        MvcResult created = mockMvc.perform(post("/api/patients")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lastName\":\"CashPatient\",\"firstName\":\"Test\",\"sex\":\"F\","
                                + "\"birthDate\":\"1992-07-01\",\"phone\":\"0633333333\",\"coverage\":\"NONE\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        patientId = mapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        MvcResult walk = mockMvc.perform(post("/api/visits/walk-in")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":" + patientId + ",\"reason\":\"Fievre\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        visitId = mapper.readTree(walk.getResponse().getContentAsString()).get("id").asLong();

        // A fresh patient owes nothing: the balance is computed, and it is zero.
        mockMvc.perform(get("/api/patients/" + patientId + "/balance")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalDue").value(0))
                .andExpect(jsonPath("$.totalPaid").value(0))
                .andExpect(jsonPath("$.balance").value(0));
    }

    @Test
    @Order(4)
    void assistantCannotTakeMoney() throws Exception {
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + assistantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payJson(null, 100, 100, false)))
                .andExpect(status().isForbidden());
        assertEquals(0, paymentRepository.count());
    }

    @Test
    @Order(5)
    void partialPaymentLeavesOutstandingBalance() throws Exception {
        // Acceptance 2 core: fee 2000, pays 800 -> 1200 still owed.
        MvcResult r1 = mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payJson(visitId, 2000, 800, false)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.receiptNo").value(1))
                .andExpect(jsonPath("$.receiptYear").value(LocalDate.now().getYear()))
                .andExpect(jsonPath("$.amountDue").value(2000))
                .andExpect(jsonPath("$.amountPaid").value(800))
                .andExpect(jsonPath("$.method").value("CASH"))
                .andExpect(jsonPath("$.visitId").value((int) visitId))
                .andExpect(jsonPath("$.balanceAfter").value(1200))
                .andReturn();
        payment1Id = mapper.readTree(r1.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/patients/" + patientId + "/balance")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalDue").value(2000))
                .andExpect(jsonPath("$.totalPaid").value(800))
                .andExpect(jsonPath("$.balance").value(1200));

        // Second installment, no visit, no new fee: settles the old balance.
        MvcResult r2 = mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payJson(null, 0, 1200, false)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.receiptNo").value(2))
                .andExpect(jsonPath("$.balanceAfter").value(0))
                .andReturn();
        payment2Id = mapper.readTree(r2.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/patients/" + patientId + "/balance")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalDue").value(2000))
                .andExpect(jsonPath("$.totalPaid").value(2000))
                .andExpect(jsonPath("$.balance").value(0));
    }

    @Test
    @Order(6)
    void overpaymentIsRefused() throws Exception {
        // Balance is 0: even 1 DA with no new fee overpays.
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payJson(null, 0, 1, false)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("OVERPAYMENT"));
        // A new fee of 500 makes at most 500 payable.
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payJson(null, 500, 501, false)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("OVERPAYMENT"))
                .andExpect(jsonPath("$.maxPayable").value(500));
        // Negative amounts are refused by validation.
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payJson(null, -5, 0, false)))
                .andExpect(status().isBadRequest());
        // An unknown visit cannot be attached to a receipt.
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payJson(999999L, 100, 100, false)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_VISIT"));
        assertEquals(2, paymentRepository.count());
    }

    @Test
    @Order(7)
    void freeControleCarriesNoFee() throws Exception {
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payJson(null, 100, 0, true)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("FREE_CONTROLE_DUE"));

        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payJson(visitId, 0, 0, true)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.receiptNo").value(3))
                .andExpect(jsonPath("$.freeControle").value(true))
                .andExpect(jsonPath("$.balanceAfter").value(0));

        // Balance untouched by the free contrôle.
        mockMvc.perform(get("/api/patients/" + patientId + "/balance")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalDue").value(2000))
                .andExpect(jsonPath("$.totalPaid").value(2000))
                .andExpect(jsonPath("$.balance").value(0));
    }

    @Test
    @Order(8)
    void dayListHistoryAndReceiptPrint() throws Exception {
        // Day list: 3 receipts, sequential numbers 1,2,3 (unique within the year).
        mockMvc.perform(get("/api/payments?date=" + TODAY)
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].receiptNo").value(1))
                .andExpect(jsonPath("$[1].receiptNo").value(2))
                .andExpect(jsonPath("$[2].receiptNo").value(3))
                .andExpect(jsonPath("$[0].balanceAfter").value(1200))
                .andExpect(jsonPath("$[1].balanceAfter").value(0));

        // Patient history carries the same as-of balances.
        mockMvc.perform(get("/api/patients/" + patientId + "/payments")
                        .header("Authorization", "Bearer " + assistantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value((int) payment1Id))
                .andExpect(jsonPath("$[1].id").value((int) payment2Id));

        // Receipt #1: bilingual, numbered, and the RESTE line is the balance
        // AS OF receipt 1 (1200), not the patient's current balance (0).
        MvcResult receipt1 = mockMvc.perform(get("/api/payments/" + payment1Id + "/receipt")
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andReturn();
        String html1 = receipt1.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(html1.contains("وصل دفع"), "Arabic receipt title missing");
        assertTrue(html1.contains("Reçu de paiement"), "French receipt title missing");
        int resteIdx = html1.indexOf("row reste");
        assertTrue(resteIdx > 0, "reste row missing");
        assertTrue(html1.substring(resteIdx, resteIdx + 300).contains(">1200"),
                "receipt 1 must show balance-after = 1200");
        String todayFr = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        assertTrue(html1.contains(todayFr), "visit/receipt date missing");

        // Receipt #2: reste is 0 after the settling installment.
        MvcResult receipt2 = mockMvc.perform(get("/api/payments/" + payment2Id + "/receipt")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn();
        String html2 = receipt2.getResponse().getContentAsString(StandardCharsets.UTF_8);
        int resteIdx2 = html2.indexOf("row reste");
        assertTrue(resteIdx2 > 0);
        assertTrue(html2.substring(resteIdx2, resteIdx2 + 300).contains(">0 دج"),
                "receipt 2 must show balance-after = 0");

        assertTrue(accessLogRepository.countByActionAndSuccess("PAYMENT_CREATE", true) >= 3);
        assertTrue(accessLogRepository.countByActionAndSuccess("RECEIPT_PRINT", true) >= 2);
    }

    @Test
    @Order(9)
    void closingRefusesAnyDifferenceThenLocksTheDay() throws Exception {
        // Live day summary before closing: exact integer totals of the 3 receipts.
        mockMvc.perform(get("/api/cash/day?date=" + TODAY)
                        .header("Authorization", "Bearer " + receptionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.receiptsCount").value(3))
                .andExpect(jsonPath("$.totalDue").value(2000))
                .andExpect(jsonPath("$.totalPaid").value(2000))
                .andExpect(jsonPath("$.closed").value(false));

        // The desk may take money but may NOT close the day.
        mockMvc.perform(post("/api/cash/close")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\":\"" + TODAY + "\",\"countedPaid\":2000}"))
                .andExpect(status().isForbidden());

        // Doctor counts 1900 but the receipts total 2000 -> REFUSED, the
        // difference is reported and NO closing row is stored.
        mockMvc.perform(post("/api/cash/close")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\":\"" + TODAY + "\",\"countedPaid\":1900}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("CLOSING_DIFFERENCE"))
                .andExpect(jsonPath("$.difference").value(-100))
                .andExpect(jsonPath("$.totalPaid").value(2000));
        assertEquals(0, closingRepository.count());

        // Exact count -> the closing is created with difference 0.
        mockMvc.perform(post("/api/cash/close")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\":\"" + TODAY + "\",\"countedPaid\":2000}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.closingDate").value(TODAY))
                .andExpect(jsonPath("$.receiptsCount").value(3))
                .andExpect(jsonPath("$.totalDue").value(2000))
                .andExpect(jsonPath("$.totalPaid").value(2000))
                .andExpect(jsonPath("$.countedPaid").value(2000))
                .andExpect(jsonPath("$.difference").value(0));
        assertEquals(1, closingRepository.count());

        // A second closing for the same date conflicts.
        mockMvc.perform(post("/api/cash/close")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\":\"" + TODAY + "\",\"countedPaid\":2000}"))
                .andExpect(status().isConflict());

        // The closed day is locked: no further payment today.
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + receptionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payJson(null, 0, 0, true)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("DAY_CLOSED"));

        // Day summary now reports the stored closing.
        mockMvc.perform(get("/api/cash/day?date=" + TODAY)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.closed").value(true))
                .andExpect(jsonPath("$.closing.difference").value(0))
                .andExpect(jsonPath("$.closing.totalPaid").value(2000));

        // Both closing outcomes are in the audit trail.
        assertTrue(accessLogRepository.countByActionAndSuccess("CASH_CLOSE", true) >= 1);
        assertTrue(accessLogRepository.countByActionAndSuccess("CASH_CLOSE", false) >= 1);
    }
}
