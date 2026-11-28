package com.apexcare.billing.controller;

import com.apexcare.billing.dto.BillGenerateRequest;
import com.apexcare.billing.dto.PayBillRequest;
import com.apexcare.billing.entity.Bill;
import com.apexcare.billing.entity.BillStatus;
import com.apexcare.billing.entity.PaymentMode;
import com.apexcare.billing.security.JwtAuthenticationFilter;
import com.apexcare.billing.security.JwtUtil;
import com.apexcare.billing.security.SecurityConfig;
import com.apexcare.billing.service.BillingService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BillingController.class)
@Import({SecurityConfig.class, JwtUtil.class, JwtAuthenticationFilter.class})
@ActiveProfiles("test")
class BillingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtUtil jwtUtil;

    @MockBean
    private BillingService billingService;

    private String adminToken;
    private String receptionistToken;
    private String billingStaffToken;

    @BeforeEach
    void setUp() {
        adminToken = jwtUtil.generateToken("adminUser", "ADMIN");
        receptionistToken = jwtUtil.generateToken("recUser", "RECEPTIONIST");
        billingStaffToken = jwtUtil.generateToken("billUser", "BILLING_STAFF");
    }

    @Test
    @DisplayName("Without JWT token returns 401 Unauthorized")
    void testMissingTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/bills/1"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("RECEPTIONIST paying a bill returns 403 Forbidden (requires BILLING_STAFF or ADMIN)")
    void testReceptionistPayingBillReturns403() throws Exception {
        PayBillRequest payRequest = PayBillRequest.builder()
                .amount(new BigDecimal("500.00"))
                .paymentMode(PaymentMode.CARD)
                .transactionRef("TXN-12345")
                .build();

        mockMvc.perform(post("/api/bills/1/pay")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + receptionistToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payRequest)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Validation error on generating bill returns 400 Bad Request")
    void testGenerateBillValidationReturns400() throws Exception {
        BillGenerateRequest invalid = BillGenerateRequest.builder()
                .patientId(null) // null patientId
                .build();

        mockMvc.perform(post("/api/bills/generate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + receptionistToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("BILLING_STAFF paying bill successfully returns 200 OK")
    void testBillingStaffPayingBillSuccess() throws Exception {
        PayBillRequest payRequest = PayBillRequest.builder()
                .amount(new BigDecimal("525.00"))
                .paymentMode(PaymentMode.CASH)
                .build();

        Bill paidBill = Bill.builder()
                .id(1L)
                .billNumber("BILL-00001")
                .status(BillStatus.PAID)
                .totalAmount(new BigDecimal("525.00"))
                .build();

        when(billingService.payBill(eq(1L), any(PayBillRequest.class))).thenReturn(paidBill);

        mockMvc.perform(post("/api/bills/1/pay")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + billingStaffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("PAID"));
    }
}
