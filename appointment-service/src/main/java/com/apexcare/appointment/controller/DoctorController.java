package com.apexcare.appointment.controller;

import com.apexcare.appointment.dto.ApiResponse;
import com.apexcare.appointment.dto.DoctorDTO;
import com.apexcare.appointment.dto.TimeSlotDTO;
import com.apexcare.appointment.entity.Doctor;
import com.apexcare.appointment.service.DoctorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/doctors")
@RequiredArgsConstructor
public class DoctorController {

    private final DoctorService doctorService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'DOCTOR', 'RECEPTIONIST', 'BILLING_STAFF')")
    public ResponseEntity<ApiResponse<List<Doctor>>> getAllDoctors() {
        return ResponseEntity.ok(ApiResponse.ok("Doctors retrieved successfully", doctorService.getAllDoctors()));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'DOCTOR', 'RECEPTIONIST', 'BILLING_STAFF')")
    public ResponseEntity<ApiResponse<Doctor>> getDoctorById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Doctor retrieved successfully", doctorService.getDoctorById(id)));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Doctor>> createDoctor(@Valid @RequestBody DoctorDTO dto) {
        Doctor created = doctorService.createDoctor(dto);
        return new ResponseEntity<>(ApiResponse.ok("Doctor created successfully", created), HttpStatus.CREATED);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Doctor>> updateDoctor(
            @PathVariable Long id, @Valid @RequestBody DoctorDTO dto) {
        Doctor updated = doctorService.updateDoctor(id, dto);
        return ResponseEntity.ok(ApiResponse.ok("Doctor updated successfully", updated));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteDoctor(@PathVariable Long id) {
        doctorService.deleteDoctor(id);
        return ResponseEntity.ok(ApiResponse.ok("Doctor deleted successfully", null));
    }

    @GetMapping("/{id}/availability")
    @PreAuthorize("hasAnyRole('ADMIN', 'DOCTOR', 'RECEPTIONIST', 'BILLING_STAFF')")
    public ResponseEntity<ApiResponse<List<TimeSlotDTO>>> getDoctorAvailability(
            @PathVariable Long id,
            @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        List<TimeSlotDTO> availability = doctorService.getDoctorAvailability(id, date);
        return ResponseEntity.ok(ApiResponse.ok("Doctor availability retrieved successfully", availability));
    }
}
