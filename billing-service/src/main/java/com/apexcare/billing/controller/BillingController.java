package com.apexcare.billing.controller;

import com.apexcare.billing.dto.ApiResponse;
import com.apexcare.billing.dto.BillGenerateRequest;
import com.apexcare.billing.dto.PayBillRequest;
import com.apexcare.billing.entity.Bill;
import com.apexcare.billing.service.BillingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/bills")
@RequiredArgsConstructor
public class BillingController {

    private final BillingService billingService;

    @PostMapping("/generate")
    @PreAuthorize("hasAnyRole('RECEPTIONIST', 'DOCTOR', 'BILLING_STAFF', 'ADMIN')")
    public ResponseEntity<ApiResponse<Bill>> generateBill(
            @Valid @RequestBody BillGenerateRequest request) {
        Bill created = billingService.generateBill(request);
        return new ResponseEntity<>(ApiResponse.ok("Bill generated successfully", created), HttpStatus.CREATED);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'DOCTOR', 'RECEPTIONIST', 'BILLING_STAFF')")
    public ResponseEntity<ApiResponse<Bill>> getBillById(@PathVariable Long id) {
        Bill bill = billingService.getBillById(id);
        return ResponseEntity.ok(ApiResponse.ok("Bill retrieved successfully", bill));
    }

    @GetMapping("/patient/{patientId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'DOCTOR', 'RECEPTIONIST', 'BILLING_STAFF')")
    public ResponseEntity<ApiResponse<List<Bill>>> getBillsByPatient(@PathVariable Long patientId) {
        List<Bill> bills = billingService.getBillsByPatientId(patientId);
        return ResponseEntity.ok(ApiResponse.ok("Patient bills retrieved successfully", bills));
    }

    @GetMapping("/appointment/{appointmentId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'DOCTOR', 'RECEPTIONIST', 'BILLING_STAFF')")
    public ResponseEntity<ApiResponse<Bill>> getBillByAppointment(@PathVariable Long appointmentId) {
        Bill bill = billingService.getBillByAppointmentId(appointmentId);
        return ResponseEntity.ok(ApiResponse.ok("Appointment bill retrieved successfully", bill));
    }

    @PostMapping("/{id}/pay")
    @PreAuthorize("hasAnyRole('BILLING_STAFF', 'ADMIN')")
    public ResponseEntity<ApiResponse<Bill>> payBill(
            @PathVariable Long id,
            @Valid @RequestBody PayBillRequest request) {
        Bill paid = billingService.payBill(id, request);
        return ResponseEntity.ok(ApiResponse.ok("Bill payment processed successfully", paid));
    }

    @PutMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('BILLING_STAFF', 'ADMIN')")
    public ResponseEntity<ApiResponse<Bill>> cancelBill(@PathVariable Long id) {
        Bill cancelled = billingService.cancelBill(id);
        return ResponseEntity.ok(ApiResponse.ok("Bill cancelled successfully", cancelled));
    }
}
