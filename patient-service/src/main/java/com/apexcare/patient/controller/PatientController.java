package com.apexcare.patient.controller;

import com.apexcare.patient.dto.*;
import com.apexcare.patient.entity.Patient;
import com.apexcare.patient.service.PatientService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/patients")
@RequiredArgsConstructor
public class PatientController {

    private final PatientService patientService;

    @PostMapping
    @PreAuthorize("hasAnyRole('RECEPTIONIST', 'ADMIN')")
    public ResponseEntity<ApiResponse<Patient>> createPatient(
            @Valid @RequestBody PatientCreateRequest request) {
        Patient created = patientService.createPatient(request);
        return new ResponseEntity<>(ApiResponse.ok("Patient record created successfully", created), HttpStatus.CREATED);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'DOCTOR', 'RECEPTIONIST', 'BILLING_STAFF')")
    public ResponseEntity<ApiResponse<Patient>> getPatientById(@PathVariable Long id) {
        Patient patient = patientService.getPatientById(id);
        return ResponseEntity.ok(ApiResponse.ok("Patient record retrieved successfully", patient));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'DOCTOR', 'RECEPTIONIST', 'BILLING_STAFF')")
    public ResponseEntity<ApiResponse<Page<Patient>>> getPatients(
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            @RequestParam(value = "sortBy", defaultValue = "id") String sortBy,
            @RequestParam(value = "sortDir", defaultValue = "asc") String sortDir) {

        Sort sort = sortDir.equalsIgnoreCase("desc") ? Sort.by(sortBy).descending() : Sort.by(sortBy).ascending();
        Pageable pageable = PageRequest.of(page, size, sort);
        Page<Patient> patients = patientService.searchPatients(search, pageable);

        return ResponseEntity.ok(ApiResponse.ok("Patients retrieved successfully", patients));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('RECEPTIONIST', 'ADMIN')")
    public ResponseEntity<ApiResponse<Patient>> updatePatient(
            @PathVariable Long id,
            @Valid @RequestBody PatientUpdateRequest request) {
        Patient updated = patientService.updatePatient(id, request);
        return ResponseEntity.ok(ApiResponse.ok("Patient record updated successfully", updated));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deletePatient(@PathVariable Long id) {
        patientService.deletePatient(id);
        return ResponseEntity.ok(ApiResponse.ok("Patient record deleted successfully", null));
    }

    @GetMapping("/{id}/exists")
    @PreAuthorize("hasAnyRole('ADMIN', 'DOCTOR', 'RECEPTIONIST', 'BILLING_STAFF')")
    public ResponseEntity<ExistsResponse> checkPatientExists(@PathVariable Long id) {
        boolean exists = patientService.existsById(id);
        return ResponseEntity.ok(new ExistsResponse(exists));
    }

    @PatchMapping("/{id}/medical-history")
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<Patient>> patchMedicalHistory(
            @PathVariable Long id,
            @Valid @RequestBody MedicalHistoryUpdateRequest request) {
        Patient updated = patientService.patchMedicalHistory(id, request);
        return ResponseEntity.ok(ApiResponse.ok("Medical history updated successfully", updated));
    }
}
