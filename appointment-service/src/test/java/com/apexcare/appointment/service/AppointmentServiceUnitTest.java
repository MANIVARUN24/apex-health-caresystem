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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AppointmentServiceUnitTest {

    @Mock
    private AppointmentRepository appointmentRepository;

    @Mock
    private DoctorRepository doctorRepository;

    @Mock
    private PatientClient patientClient;

    @Mock
    private BillingClient billingClient;

    @InjectMocks
    private AppointmentService appointmentService;

    private Doctor sampleDoctor;
    private Appointment sampleAppointment;

    @BeforeEach
    void setUp() {
        sampleDoctor = Doctor.builder()
                .id(1L)
                .name("Dr. Smith")
                .specialization("General")
                .consultationFee(BigDecimal.valueOf(150.00))
                .active(true)
                .build();

        sampleAppointment = Appointment.builder()
                .id(100L)
                .patientId(1L)
                .doctorId(1L)
                .appointmentDate(LocalDate.now().plusDays(2))
                .startTime(LocalTime.of(10, 0))
                .endTime(LocalTime.of(10, 30))
                .status(AppointmentStatus.SCHEDULED)
                .build();
    }

    @Test
    @DisplayName("bookAppointment throws ResourceNotFoundException if patient does not exist")
    void testBookAppointmentPatientNotFound() {
        BookAppointmentRequest req = BookAppointmentRequest.builder()
                .patientId(999L)
                .doctorId(1L)
                .appointmentDate(LocalDate.now().plusDays(1))
                .startTime(LocalTime.of(10, 0))
                .endTime(LocalTime.of(10, 30))
                .build();

        when(patientClient.checkPatientExists(999L)).thenReturn(new ExistsResponse(false));

        assertThatThrownBy(() -> appointmentService.bookAppointment(req))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Patient not found with id: 999");
    }

    @Test
    @DisplayName("bookAppointment throws ResourceNotFoundException if doctor does not exist")
    void testBookAppointmentDoctorNotFound() {
        BookAppointmentRequest req = BookAppointmentRequest.builder()
                .patientId(1L)
                .doctorId(999L)
                .appointmentDate(LocalDate.now().plusDays(1))
                .startTime(LocalTime.of(10, 0))
                .endTime(LocalTime.of(10, 30))
                .build();

        when(patientClient.checkPatientExists(1L)).thenReturn(new ExistsResponse(true));
        when(doctorRepository.findByIdForUpdate(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> appointmentService.bookAppointment(req))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Doctor not found with id: 999");
    }

    @Test
    @DisplayName("bookAppointment throws AppointmentOverlapException when slot is already booked")
    void testBookAppointmentOverlapping() {
        BookAppointmentRequest req = BookAppointmentRequest.builder()
                .patientId(1L)
                .doctorId(1L)
                .appointmentDate(LocalDate.now().plusDays(1))
                .startTime(LocalTime.of(10, 0))
                .endTime(LocalTime.of(10, 30))
                .build();

        when(patientClient.checkPatientExists(anyLong())).thenReturn(new ExistsResponse(true));
        when(doctorRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(sampleDoctor));
        when(appointmentRepository.countOverlappingAppointments(eq(1L), any(), any(), any(), isNull()))
                .thenReturn(1L);

        assertThatThrownBy(() -> appointmentService.bookAppointment(req))
                .isInstanceOf(AppointmentOverlapException.class)
                .hasMessageContaining("already has an overlapping appointment");
    }

    @Test
    @DisplayName("rescheduleAppointment throws InvalidAppointmentOperationException if not in SCHEDULED status")
    void testRescheduleNonScheduledAppointment() {
        sampleAppointment.setStatus(AppointmentStatus.COMPLETED);
        when(appointmentRepository.findById(100L)).thenReturn(Optional.of(sampleAppointment));

        RescheduleAppointmentRequest req = RescheduleAppointmentRequest.builder()
                .appointmentDate(LocalDate.now().plusDays(3))
                .startTime(LocalTime.of(11, 0))
                .endTime(LocalTime.of(11, 30))
                .build();

        assertThatThrownBy(() -> appointmentService.rescheduleAppointment(100L, req))
                .isInstanceOf(InvalidAppointmentOperationException.class)
                .hasMessageContaining("Only SCHEDULED appointments can be rescheduled");
    }

    @Test
    @DisplayName("cancelAppointment marks appointment CANCELLED")
    void testCancelAppointmentSuccess() {
        when(appointmentRepository.findById(100L)).thenReturn(Optional.of(sampleAppointment));
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(i -> i.getArgument(0));

        Appointment cancelled = appointmentService.cancelAppointment(100L);
        assertThat(cancelled.getStatus()).isEqualTo(AppointmentStatus.CANCELLED);
    }

    @Test
    @DisplayName("cancelAppointment throws InvalidAppointmentOperationException when already cancelled")
    void testCancelAlreadyCancelledAppointment() {
        sampleAppointment.setStatus(AppointmentStatus.CANCELLED);
        when(appointmentRepository.findById(100L)).thenReturn(Optional.of(sampleAppointment));

        assertThatThrownBy(() -> appointmentService.cancelAppointment(100L))
                .isInstanceOf(InvalidAppointmentOperationException.class)
                .hasMessageContaining("already cancelled");
    }

    @Test
    @DisplayName("completeAppointment throws InvalidAppointmentOperationException when not SCHEDULED")
    void testCompleteNonScheduledAppointment() {
        sampleAppointment.setStatus(AppointmentStatus.CANCELLED);
        when(appointmentRepository.findById(100L)).thenReturn(Optional.of(sampleAppointment));

        CompleteAppointmentRequest req = CompleteAppointmentRequest.builder().notes("Done").build();
        assertThatThrownBy(() -> appointmentService.completeAppointment(100L, req))
                .isInstanceOf(InvalidAppointmentOperationException.class)
                .hasMessageContaining("Only SCHEDULED appointments can be marked as COMPLETED");
    }

    @Test
    @DisplayName("getAppointmentsByDoctorId filters by date when provided")
    void testGetAppointmentsByDoctorWithDate() {
        LocalDate date = LocalDate.now().plusDays(2);
        when(appointmentRepository.findByDoctorIdAndAppointmentDate(1L, date))
                .thenReturn(List.of(sampleAppointment));

        List<Appointment> list = appointmentService.getAppointmentsByDoctorId(1L, date);
        assertThat(list).hasSize(1);
    }
}
