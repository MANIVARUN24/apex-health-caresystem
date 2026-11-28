package com.apexcare.billing.service;

import com.apexcare.billing.client.PatientClient;
import com.apexcare.billing.client.dto.PatientDTO;
import com.apexcare.billing.dto.ApiResponse;
import com.apexcare.billing.dto.BillGenerateRequest;
import com.apexcare.billing.dto.PayBillRequest;
import com.apexcare.billing.entity.Bill;
import com.apexcare.billing.entity.BillStatus;
import com.apexcare.billing.entity.Payment;
import com.apexcare.billing.exception.DuplicateResourceException;
import com.apexcare.billing.exception.InvalidBillOperationException;
import com.apexcare.billing.exception.ResourceNotFoundException;
import com.apexcare.billing.repository.BillRepository;
import com.apexcare.billing.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BillingServiceUnitTest {

    @Mock
    private BillRepository billRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PatientClient patientClient;

    @InjectMocks
    private BillingService billingService;

    private Bill sampleBill;

    @BeforeEach
    void setUp() {
        sampleBill = Bill.builder()
                .id(1L)
                .billNumber("BILL-00001")
                .patientId(10L)
                .patientName("John Doe")
                .appointmentId(100L)
                .consultationFee(BigDecimal.valueOf(100.00))
                .subtotal(BigDecimal.valueOf(100.00))
                .discountAmount(BigDecimal.ZERO)
                .taxAmount(BigDecimal.ZERO)
                .totalAmount(BigDecimal.valueOf(100.00))
                .status(BillStatus.PENDING)
                .build();
    }

    @Test
    @DisplayName("generateBill throws DuplicateResourceException if bill already exists for appointment")
    void testGenerateBillDuplicateAppointment() {
        BillGenerateRequest req = BillGenerateRequest.builder()
                .appointmentId(100L)
                .patientId(10L)
                .consultationFee(BigDecimal.valueOf(100))
                .build();

        when(billRepository.existsByAppointmentId(100L)).thenReturn(true);

        assertThatThrownBy(() -> billingService.generateBill(req))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("A bill already exists for appointment ID: 100");
    }

    @Test
    @DisplayName("generateBill throws ResourceNotFoundException if patient not found via Feign client")
    void testGenerateBillPatientNotFound() {
        BillGenerateRequest req = BillGenerateRequest.builder()
                .appointmentId(101L)
                .patientId(999L)
                .consultationFee(BigDecimal.valueOf(100))
                .build();

        when(billRepository.existsByAppointmentId(101L)).thenReturn(false);
        when(patientClient.getPatientById(999L)).thenReturn(ApiResponse.<PatientDTO>builder().success(false).message("Not found").build());

        assertThatThrownBy(() -> billingService.generateBill(req))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Patient not found with id: 999");
    }

    @Test
    @DisplayName("getBillById throws ResourceNotFoundException when id missing")
    void testGetBillByIdNotFound() {
        when(billRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> billingService.getBillById(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Bill not found with id: 999");
    }

    @Test
    @DisplayName("payBill throws InvalidBillOperationException when bill is already PAID")
    void testPayBillAlreadyPaid() {
        sampleBill.setStatus(BillStatus.PAID);
        when(billRepository.findById(1L)).thenReturn(Optional.of(sampleBill));

        PayBillRequest req = PayBillRequest.builder()
                .amount(BigDecimal.valueOf(100.00))
                .paymentMode(com.apexcare.billing.entity.PaymentMode.CASH)
                .build();

        assertThatThrownBy(() -> billingService.payBill(1L, req))
                .isInstanceOf(InvalidBillOperationException.class)
                .hasMessageContaining("is already PAID");
    }

    @Test
    @DisplayName("payBill throws InvalidBillOperationException when amount does not match")
    void testPayBillAmountMismatch() {
        when(billRepository.findById(1L)).thenReturn(Optional.of(sampleBill));

        PayBillRequest req = PayBillRequest.builder()
                .amount(BigDecimal.valueOf(50.00))
                .paymentMode(com.apexcare.billing.entity.PaymentMode.CASH)
                .build();

        assertThatThrownBy(() -> billingService.payBill(1L, req))
                .isInstanceOf(InvalidBillOperationException.class)
                .hasMessageContaining("does not match required total amount");
    }

    @Test
    @DisplayName("payBill updates status to PAID and records Payment")
    void testPayBillSuccess() {
        when(billRepository.findById(1L)).thenReturn(Optional.of(sampleBill));
        when(billRepository.save(any(Bill.class))).thenAnswer(i -> i.getArgument(0));

        PayBillRequest req = PayBillRequest.builder()
                .amount(BigDecimal.valueOf(100.00))
                .paymentMode(com.apexcare.billing.entity.PaymentMode.CARD)
                .transactionRef("TXN-123456")
                .build();

        Bill paid = billingService.payBill(1L, req);
        assertThat(paid.getStatus()).isEqualTo(BillStatus.PAID);
        assertThat(paid.getPaidAt()).isNotNull();

        verify(paymentRepository, times(1)).save(any(Payment.class));
    }

    @Test
    @DisplayName("cancelBill throws InvalidBillOperationException when bill is not PENDING")
    void testCancelNonPendingBill() {
        sampleBill.setStatus(BillStatus.PAID);
        when(billRepository.findById(1L)).thenReturn(Optional.of(sampleBill));

        assertThatThrownBy(() -> billingService.cancelBill(1L))
                .isInstanceOf(InvalidBillOperationException.class)
                .hasMessageContaining("Only PENDING bills can be cancelled");
    }

    @Test
    @DisplayName("cancelBill successfully cancels PENDING bill")
    void testCancelPendingBill() {
        when(billRepository.findById(1L)).thenReturn(Optional.of(sampleBill));
        when(billRepository.save(any(Bill.class))).thenAnswer(i -> i.getArgument(0));

        Bill cancelled = billingService.cancelBill(1L);
        assertThat(cancelled.getStatus()).isEqualTo(BillStatus.CANCELLED);
    }
}
