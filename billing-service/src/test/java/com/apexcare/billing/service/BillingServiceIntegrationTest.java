package com.apexcare.billing.service;

import com.apexcare.billing.client.PatientClient;
import com.apexcare.billing.client.dto.PatientDTO;
import com.apexcare.billing.dto.ApiResponse;
import com.apexcare.billing.dto.BillGenerateRequest;
import com.apexcare.billing.dto.PayBillRequest;
import com.apexcare.billing.entity.Bill;
import com.apexcare.billing.entity.BillStatus;
import com.apexcare.billing.entity.PaymentMode;
import com.apexcare.billing.exception.DuplicateResourceException;
import com.apexcare.billing.exception.InvalidBillOperationException;
import com.apexcare.billing.exception.ResourceNotFoundException;
import com.apexcare.billing.exception.ServiceUnavailableException;
import com.apexcare.billing.repository.BillRepository;
import com.apexcare.billing.repository.PaymentRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("test")
class BillingServiceIntegrationTest {

    @Autowired
    private BillingService billingService;

    @Autowired
    private BillRepository billRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @MockBean
    private PatientClient patientClient;

    @BeforeEach
    void setUp() {
        paymentRepository.deleteAll();
        billRepository.deleteAll();
    }

    @AfterEach
    void tearDown() {
        paymentRepository.deleteAll();
        billRepository.deleteAll();
    }

    @Test
    @DisplayName("Second bill for the same appointmentId throws 409 DuplicateResourceException")
    void testSecondBillForSameAppointmentThrowsDuplicateException() {
        PatientDTO patientDTO = PatientDTO.builder().id(1L).firstName("Alice").lastName("Smith").build();
        when(patientClient.getPatientById(1L)).thenReturn(ApiResponse.ok("Patient found", patientDTO));

        BillGenerateRequest request = BillGenerateRequest.builder()
                .patientId(1L)
                .appointmentId(100L)
                .consultationFee(BigDecimal.valueOf(500))
                .build();

        Bill bill1 = billingService.generateBill(request);
        assertNotNull(bill1);

        // Second bill generation for same appointmentId 100
        assertThrows(DuplicateResourceException.class, () -> billingService.generateBill(request));
    }

    @Test
    @DisplayName("Patient service client mocked to return 404 (null response) -> bill generation throws ResourceNotFoundException (404)")
    void testPatientNotFoundThrows404() {
        when(patientClient.getPatientById(999L)).thenThrow(new ResourceNotFoundException("Patient not found with id: 999"));

        BillGenerateRequest request = BillGenerateRequest.builder()
                .patientId(999L)
                .appointmentId(200L)
                .consultationFee(BigDecimal.valueOf(500))
                .build();

        assertThrows(ResourceNotFoundException.class, () -> billingService.generateBill(request));
    }

    @Test
    @DisplayName("Patient client failure throws ServiceUnavailableException (503 fallback)")
    void testPatientClientFailureThrows503() {
        when(patientClient.getPatientById(1L)).thenThrow(new ServiceUnavailableException("Patient Service is currently unavailable. Please try again later."));

        BillGenerateRequest request = BillGenerateRequest.builder()
                .patientId(1L)
                .appointmentId(300L)
                .consultationFee(BigDecimal.valueOf(500))
                .build();

        assertThrows(ServiceUnavailableException.class, () -> billingService.generateBill(request));
    }

    @Test
    @DisplayName("Paying wrong amount throws InvalidBillOperationException")
    void testPayWrongAmountThrowsException() {
        PatientDTO patientDTO = PatientDTO.builder().id(1L).firstName("Alice").lastName("Smith").build();
        when(patientClient.getPatientById(1L)).thenReturn(ApiResponse.ok("Patient found", patientDTO));

        Bill bill = billingService.generateBill(BillGenerateRequest.builder()
                .patientId(1L)
                .appointmentId(400L)
                .consultationFee(BigDecimal.valueOf(500.00))
                .taxPercent(BigDecimal.valueOf(5.00))
                .build());

        // Required total is 525.00, user attempts to pay 400.00
        PayBillRequest wrongAmountRequest = PayBillRequest.builder()
                .amount(BigDecimal.valueOf(400.00))
                .paymentMode(PaymentMode.CASH)
                .build();

        assertThrows(InvalidBillOperationException.class, () ->
                billingService.payBill(bill.getId(), wrongAmountRequest));
    }

    @Test
    @DisplayName("Paying an already PAID bill throws InvalidBillOperationException")
    void testPayAlreadyPaidBillThrowsException() {
        PatientDTO patientDTO = PatientDTO.builder().id(1L).firstName("Alice").lastName("Smith").build();
        when(patientClient.getPatientById(1L)).thenReturn(ApiResponse.ok("Patient found", patientDTO));

        Bill bill = billingService.generateBill(BillGenerateRequest.builder()
                .patientId(1L)
                .appointmentId(500L)
                .consultationFee(BigDecimal.valueOf(500.00))
                .taxPercent(BigDecimal.valueOf(5.00))
                .build());

        PayBillRequest correctPayRequest = PayBillRequest.builder()
                .amount(bill.getTotalAmount())
                .paymentMode(PaymentMode.UPI)
                .build();

        Bill paidBill = billingService.payBill(bill.getId(), correctPayRequest);
        assertEquals(BillStatus.PAID, paidBill.getStatus());

        // Pay again
        assertThrows(InvalidBillOperationException.class, () ->
                billingService.payBill(bill.getId(), correctPayRequest));
    }

    @Test
    @DisplayName("Cancelling a PAID bill throws InvalidBillOperationException")
    void testCancelPaidBillThrowsException() {
        PatientDTO patientDTO = PatientDTO.builder().id(1L).firstName("Alice").lastName("Smith").build();
        when(patientClient.getPatientById(1L)).thenReturn(ApiResponse.ok("Patient found", patientDTO));

        Bill bill = billingService.generateBill(BillGenerateRequest.builder()
                .patientId(1L)
                .appointmentId(600L)
                .consultationFee(BigDecimal.valueOf(500.00))
                .taxPercent(BigDecimal.valueOf(5.00))
                .build());

        PayBillRequest payRequest = PayBillRequest.builder()
                .amount(bill.getTotalAmount())
                .paymentMode(PaymentMode.CARD)
                .build();

        billingService.payBill(bill.getId(), payRequest);

        // Cancel already paid bill
        assertThrows(InvalidBillOperationException.class, () ->
                billingService.cancelBill(bill.getId()));
    }
}
