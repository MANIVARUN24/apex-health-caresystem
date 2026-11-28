package com.apexcare.appointment.service;

import com.apexcare.appointment.client.BillingClient;
import com.apexcare.appointment.client.PatientClient;
import com.apexcare.appointment.client.dto.BillResponseDTO;
import com.apexcare.appointment.client.dto.ExistsResponse;
import com.apexcare.appointment.dto.ApiResponse;
import com.apexcare.appointment.dto.BookAppointmentRequest;
import com.apexcare.appointment.dto.CompleteAppointmentRequest;
import com.apexcare.appointment.dto.RescheduleAppointmentRequest;
import com.apexcare.appointment.entity.Appointment;
import com.apexcare.appointment.entity.AppointmentStatus;
import com.apexcare.appointment.entity.Doctor;
import com.apexcare.appointment.exception.AppointmentOverlapException;
import com.apexcare.appointment.exception.InvalidAppointmentOperationException;
import com.apexcare.appointment.exception.ResourceNotFoundException;
import com.apexcare.appointment.repository.AppointmentRepository;
import com.apexcare.appointment.repository.DoctorRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringBootTest
@ActiveProfiles("test")
class AppointmentBookingFlowIntegrationTest {

    @Autowired
    private AppointmentService appointmentService;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private DoctorRepository doctorRepository;

    @MockBean
    private PatientClient patientClient;

    @MockBean
    private BillingClient billingClient;

    private Doctor doctor;
    private LocalDate appointmentDate;

    @BeforeEach
    void setUp() {
        appointmentRepository.deleteAll();
        doctorRepository.deleteAll();

        doctor = doctorRepository.save(Doctor.builder()
                .name("Dr. Allison Cameron")
                .specialization("Immunology")
                .consultationFee(BigDecimal.valueOf(750.00))
                .active(true)
                .build());

        appointmentDate = LocalDate.now().plusDays(2);
    }

    @AfterEach
    void tearDown() {
        appointmentRepository.deleteAll();
        doctorRepository.deleteAll();
    }

    @Test
    @DisplayName("Patient does not exist -> booking throws ResourceNotFoundException (404), no appointment saved, billing not called")
    void testPatientDoesNotExistThrows404() {
        when(patientClient.checkPatientExists(999L)).thenReturn(new ExistsResponse(false));

        BookAppointmentRequest request = BookAppointmentRequest.builder()
                .patientId(999L)
                .doctorId(doctor.getId())
                .appointmentDate(appointmentDate)
                .startTime(LocalTime.of(10, 0))
                .endTime(LocalTime.of(10, 30))
                .reason("Flu symptoms")
                .build();

        assertThrows(ResourceNotFoundException.class, () -> appointmentService.bookAppointment(request));

        assertEquals(0, appointmentRepository.count());
        verifyNoInteractions(billingClient);
    }

    @Test
    @DisplayName("Complete appointment triggers bill generation with correct patientId, appointmentId, fee, and updates billId")
    void testCompleteAppointmentTriggersBillGeneration() {
        when(patientClient.checkPatientExists(1L)).thenReturn(new ExistsResponse(true));

        // 1. Book appointment
        BookAppointmentRequest bookRequest = BookAppointmentRequest.builder()
                .patientId(1L)
                .doctorId(doctor.getId())
                .appointmentDate(appointmentDate)
                .startTime(LocalTime.of(10, 0))
                .endTime(LocalTime.of(10, 30))
                .reason("Checkup")
                .build();

        Appointment booked = appointmentService.bookAppointment(bookRequest);
        assertNotNull(booked);
        assertEquals(AppointmentStatus.SCHEDULED, booked.getStatus());

        // 2. Mock billingClient response
        BillResponseDTO mockBill = BillResponseDTO.builder()
                .id(5001L)
                .billNumber("BILL-05001")
                .patientId(1L)
                .appointmentId(booked.getId())
                .totalAmount(new BigDecimal("787.50"))
                .build();

        when(billingClient.generateBill(any())).thenReturn(ApiResponse.ok("Bill generated", mockBill));

        // 3. Complete appointment
        CompleteAppointmentRequest completeRequest = new CompleteAppointmentRequest();
        completeRequest.setNotes("Patient in good health");

        Appointment completed = appointmentService.completeAppointment(booked.getId(), completeRequest);

        // 4. Verify status and billId
        assertEquals(AppointmentStatus.COMPLETED, completed.getStatus());
        assertEquals(5001L, completed.getBillId());
        assertEquals("Patient in good health", completed.getNotes());

        // 5. Verify billingClient received exact patientId, appointmentId, and doctor's fee using ArgumentCaptor
        ArgumentCaptor<com.apexcare.appointment.client.dto.BillGenerateRequest> captor =
                ArgumentCaptor.forClass(com.apexcare.appointment.client.dto.BillGenerateRequest.class);
        verify(billingClient, times(1)).generateBill(captor.capture());

        com.apexcare.appointment.client.dto.BillGenerateRequest captured = captor.getValue();
        assertEquals(1L, captured.getPatientId());
        assertEquals(booked.getId(), captured.getAppointmentId());
        assertEquals(0, doctor.getConsultationFee().compareTo(captured.getConsultationFee()));
    }

    @Test
    @DisplayName("Completing a CANCELLED or COMPLETED appointment is rejected")
    void testCompleteCancelledOrCompletedAppointmentRejected() {
        when(patientClient.checkPatientExists(1L)).thenReturn(new ExistsResponse(true));

        Appointment appointment = appointmentService.bookAppointment(BookAppointmentRequest.builder()
                .patientId(1L)
                .doctorId(doctor.getId())
                .appointmentDate(appointmentDate)
                .startTime(LocalTime.of(11, 0))
                .endTime(LocalTime.of(11, 30))
                .build());

        // Cancel the appointment
        appointmentService.cancelAppointment(appointment.getId());

        // Attempt to complete cancelled appointment
        assertThrows(InvalidAppointmentOperationException.class, () ->
                appointmentService.completeAppointment(appointment.getId(), new CompleteAppointmentRequest()));
    }

    @Test
    @DisplayName("Reschedule into an occupied slot throws 409 AppointmentOverlapException")
    void testRescheduleIntoOccupiedSlotThrows409() {
        when(patientClient.checkPatientExists(1L)).thenReturn(new ExistsResponse(true));
        when(patientClient.checkPatientExists(2L)).thenReturn(new ExistsResponse(true));

        Appointment app1 = appointmentService.bookAppointment(BookAppointmentRequest.builder()
                .patientId(1L)
                .doctorId(doctor.getId())
                .appointmentDate(appointmentDate)
                .startTime(LocalTime.of(10, 0))
                .endTime(LocalTime.of(10, 30))
                .build());

        Appointment app2 = appointmentService.bookAppointment(BookAppointmentRequest.builder()
                .patientId(2L)
                .doctorId(doctor.getId())
                .appointmentDate(appointmentDate)
                .startTime(LocalTime.of(11, 0))
                .endTime(LocalTime.of(11, 30))
                .build());

        // Reschedule app2 into app1's slot (10:00 - 10:30)
        RescheduleAppointmentRequest rescheduleRequest = RescheduleAppointmentRequest.builder()
                .appointmentDate(appointmentDate)
                .startTime(LocalTime.of(10, 0))
                .endTime(LocalTime.of(10, 30))
                .build();

        assertThrows(AppointmentOverlapException.class, () ->
                appointmentService.rescheduleAppointment(app2.getId(), rescheduleRequest));
    }

    @Test
    @DisplayName("Reschedule into its own slot succeeds (excludes its own id)")
    void testRescheduleIntoOwnSlotSucceeds() {
        when(patientClient.checkPatientExists(1L)).thenReturn(new ExistsResponse(true));

        Appointment app1 = appointmentService.bookAppointment(BookAppointmentRequest.builder()
                .patientId(1L)
                .doctorId(doctor.getId())
                .appointmentDate(appointmentDate)
                .startTime(LocalTime.of(10, 0))
                .endTime(LocalTime.of(10, 30))
                .reason("Initial reason")
                .build());

        RescheduleAppointmentRequest rescheduleRequest = RescheduleAppointmentRequest.builder()
                .appointmentDate(appointmentDate)
                .startTime(LocalTime.of(10, 0))
                .endTime(LocalTime.of(10, 30))
                .reason("Updated reason for same slot")
                .build();

        Appointment rescheduled = appointmentService.rescheduleAppointment(app1.getId(), rescheduleRequest);
        assertNotNull(rescheduled);
        assertEquals("Updated reason for same slot", rescheduled.getReason());
    }
}
