package com.apexcare.appointment.controller;

import com.apexcare.appointment.dto.*;
import com.apexcare.appointment.entity.Appointment;
import com.apexcare.appointment.entity.Notification;
import com.apexcare.appointment.entity.Prescription;
import com.apexcare.appointment.service.AppointmentService;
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
@RequestMapping("/api/appointments")
@RequiredArgsConstructor
public class AppointmentController {

    private final AppointmentService appointmentService;

    @PostMapping({"", "/book"})
    @PreAuthorize("hasAnyRole('DOCTOR', 'RECEPTIONIST', 'ADMIN')")
    public ResponseEntity<ApiResponse<Appointment>> bookAppointment(
            @Valid @RequestBody BookAppointmentRequest request) {
        Appointment booked = appointmentService.bookAppointment(request);
        return new ResponseEntity<>(ApiResponse.ok("Appointment booked successfully", booked), HttpStatus.CREATED);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'DOCTOR', 'RECEPTIONIST', 'BILLING_STAFF')")
    public ResponseEntity<ApiResponse<Appointment>> getAppointmentById(@PathVariable Long id) {
        Appointment appointment = appointmentService.getAppointmentById(id);
        return ResponseEntity.ok(ApiResponse.ok("Appointment retrieved successfully", appointment));
    }

    @GetMapping("/patient/{patientId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'DOCTOR', 'RECEPTIONIST', 'BILLING_STAFF')")
    public ResponseEntity<ApiResponse<List<Appointment>>> getAppointmentsByPatient(@PathVariable Long patientId) {
        List<Appointment> appointments = appointmentService.getAppointmentsByPatientId(patientId);
        return ResponseEntity.ok(ApiResponse.ok("Patient appointments retrieved successfully", appointments));
    }

    @GetMapping("/doctor/{doctorId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'DOCTOR', 'RECEPTIONIST', 'BILLING_STAFF')")
    public ResponseEntity<ApiResponse<List<Appointment>>> getAppointmentsByDoctor(
            @PathVariable Long doctorId,
            @RequestParam(value = "date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        List<Appointment> appointments = appointmentService.getAppointmentsByDoctorId(doctorId, date);
        return ResponseEntity.ok(ApiResponse.ok("Doctor appointments retrieved successfully", appointments));
    }

    @PutMapping("/{id}/reschedule")
    @PreAuthorize("hasAnyRole('DOCTOR', 'RECEPTIONIST', 'ADMIN')")
    public ResponseEntity<ApiResponse<Appointment>> rescheduleAppointment(
            @PathVariable Long id,
            @Valid @RequestBody RescheduleAppointmentRequest request) {
        Appointment rescheduled = appointmentService.rescheduleAppointment(id, request);
        return ResponseEntity.ok(ApiResponse.ok("Appointment rescheduled successfully", rescheduled));
    }

    @PutMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('DOCTOR', 'RECEPTIONIST', 'ADMIN')")
    public ResponseEntity<ApiResponse<Appointment>> cancelAppointment(@PathVariable Long id) {
        Appointment cancelled = appointmentService.cancelAppointment(id);
        return ResponseEntity.ok(ApiResponse.ok("Appointment cancelled successfully", cancelled));
    }

    @PutMapping("/{id}/complete")
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<Appointment>> completeAppointment(
            @PathVariable Long id,
            @RequestBody(required = false) CompleteAppointmentRequest request) {
        Appointment completed = appointmentService.completeAppointment(id, request);
        return ResponseEntity.ok(ApiResponse.ok("Appointment marked as completed", completed));
    }

    // ==========================================
    // NEW FEATURE 1: Digital Prescription Management
    // ==========================================
    @PostMapping("/{id}/prescriptions")
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<Prescription>> addPrescription(
            @PathVariable Long id,
            @Valid @RequestBody PrescriptionRequest request) {
        Prescription prescription = appointmentService.addPrescription(id, request);
        return new ResponseEntity<>(ApiResponse.ok("Prescription added to digital medical record successfully", prescription), HttpStatus.CREATED);
    }

    @GetMapping("/{id}/prescriptions")
    @PreAuthorize("hasAnyRole('ADMIN', 'DOCTOR', 'RECEPTIONIST', 'BILLING_STAFF')")
    public ResponseEntity<ApiResponse<List<Prescription>>> getPrescriptionsByAppointment(@PathVariable Long id) {
        List<Prescription> prescriptions = appointmentService.getPrescriptionsByAppointment(id);
        return ResponseEntity.ok(ApiResponse.ok("Appointment prescriptions retrieved successfully", prescriptions));
    }

    @GetMapping("/patient/{patientId}/prescriptions")
    @PreAuthorize("hasAnyRole('ADMIN', 'DOCTOR', 'RECEPTIONIST', 'BILLING_STAFF')")
    public ResponseEntity<ApiResponse<List<Prescription>>> getPrescriptionsByPatient(@PathVariable Long patientId) {
        List<Prescription> prescriptions = appointmentService.getPrescriptionsByPatient(patientId);
        return ResponseEntity.ok(ApiResponse.ok("Patient digital prescription history retrieved successfully", prescriptions));
    }

    // ==========================================
    // NEW FEATURE 2: Smart Notification System
    // ==========================================
    @GetMapping("/notifications/patient/{patientId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'DOCTOR', 'RECEPTIONIST', 'BILLING_STAFF')")
    public ResponseEntity<ApiResponse<List<Notification>>> getNotificationsByPatient(@PathVariable Long patientId) {
        List<Notification> notifications = appointmentService.getNotificationsByPatient(patientId);
        return ResponseEntity.ok(ApiResponse.ok("Patient smart notifications retrieved successfully", notifications));
    }

    @GetMapping("/{id}/notifications")
    @PreAuthorize("hasAnyRole('ADMIN', 'DOCTOR', 'RECEPTIONIST', 'BILLING_STAFF')")
    public ResponseEntity<ApiResponse<List<Notification>>> getNotificationsByAppointment(@PathVariable Long id) {
        List<Notification> notifications = appointmentService.getNotificationsByAppointment(id);
        return ResponseEntity.ok(ApiResponse.ok("Appointment reminders retrieved successfully", notifications));
    }
}
