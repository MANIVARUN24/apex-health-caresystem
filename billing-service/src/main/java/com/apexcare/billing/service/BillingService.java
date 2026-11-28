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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class BillingService {

    private final BillRepository billRepository;
    private final PaymentRepository paymentRepository;
    private final PatientClient patientClient;

    @Transactional
    public Bill generateBill(BillGenerateRequest request) {
        if (billRepository.existsByAppointmentId(request.getAppointmentId())) {
            throw new DuplicateResourceException(
                    "A bill already exists for appointment ID: " + request.getAppointmentId()
            );
        }

        // Inter-service call to patient-service: verify patient and fetch patient name
        ApiResponse<PatientDTO> patientResponse = patientClient.getPatientById(request.getPatientId());
        if (patientResponse == null || patientResponse.getData() == null) {
            throw new ResourceNotFoundException("Patient not found with id: " + request.getPatientId());
        }

        PatientDTO patient = patientResponse.getData();
        String patientName = request.getPatientName() != null && !request.getPatientName().isBlank()
                ? request.getPatientName().trim()
                : patient.getFullName();

        String billNumber = generateBillNumber();

        BillingCalculator.CalculationResult calc = BillingCalculator.calculate(
                request.getConsultationFee(),
                request.getMedicineCharges(),
                request.getLabCharges(),
                request.getDiscountPercent(),
                request.getTaxPercent()
        );

        Bill bill = Bill.builder()
                .billNumber(billNumber)
                .patientId(request.getPatientId())
                .patientName(patientName)
                .appointmentId(request.getAppointmentId())
                .consultationFee(calc.getConsultationFee())
                .medicineCharges(calc.getMedicineCharges())
                .labCharges(calc.getLabCharges())
                .discountPercent(calc.getDiscountPercent())
                .taxPercent(calc.getTaxPercent())
                .subtotal(calc.getSubtotal())
                .discountAmount(calc.getDiscountAmount())
                .taxAmount(calc.getTaxAmount())
                .totalAmount(calc.getTotalAmount())
                .status(BillStatus.PENDING)
                .build();

        Bill saved = billRepository.save(bill);
        log.info("Generated bill {} for patient '{}' (id={}) for appointment {}",
                saved.getBillNumber(), saved.getPatientName(), saved.getPatientId(), saved.getAppointmentId());
        return saved;
    }

    @Transactional(readOnly = true)
    public Bill getBillById(Long id) {
        return billRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Bill not found with id: " + id));
    }

    @Transactional(readOnly = true)
    public List<Bill> getBillsByPatientId(Long patientId) {
        return billRepository.findByPatientId(patientId);
    }

    @Transactional(readOnly = true)
    public Bill getBillByAppointmentId(Long appointmentId) {
        return billRepository.findByAppointmentId(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Bill not found for appointment id: " + appointmentId));
    }

    @Transactional
    public Bill payBill(Long id, PayBillRequest request) {
        Bill bill = getBillById(id);

        if (bill.getStatus() == BillStatus.PAID) {
            throw new InvalidBillOperationException(
                    "Bill " + bill.getBillNumber() + " is already PAID on: " + bill.getPaidAt()
            );
        }

        if (bill.getStatus() == BillStatus.CANCELLED) {
            throw new InvalidBillOperationException(
                    "Cannot process payment for CANCELLED bill " + bill.getBillNumber()
            );
        }

        if (request.getAmount().setScale(2, RoundingMode.HALF_UP)
                .compareTo(bill.getTotalAmount().setScale(2, RoundingMode.HALF_UP)) != 0) {
            throw new InvalidBillOperationException(
                    "Payment amount " + request.getAmount() + " does not match required total amount " + bill.getTotalAmount()
            );
        }

        LocalDateTime now = LocalDateTime.now();
        bill.setStatus(BillStatus.PAID);
        bill.setPaidAt(now);

        String txnRef = (request.getTransactionRef() != null && !request.getTransactionRef().isBlank())
                ? request.getTransactionRef().trim()
                : "TXN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        Payment payment = Payment.builder()
                .billId(bill.getId())
                .amount(request.getAmount().setScale(2, RoundingMode.HALF_UP))
                .paymentMode(request.getPaymentMode())
                .transactionRef(txnRef)
                .paidAt(now)
                .build();

        paymentRepository.save(payment);
        return billRepository.save(bill);
    }

    @Transactional
    public Bill cancelBill(Long id) {
        Bill bill = getBillById(id);

        if (bill.getStatus() != BillStatus.PENDING) {
            throw new InvalidBillOperationException(
                    "Only PENDING bills can be cancelled. Current status is: " + bill.getStatus()
            );
        }

        bill.setStatus(BillStatus.CANCELLED);
        return billRepository.save(bill);
    }

    private synchronized String generateBillNumber() {
        return billRepository.findTopByOrderByIdDesc()
                .map(b -> String.format("BILL-%05d", b.getId() + 1))
                .orElse("BILL-00001");
    }
}
