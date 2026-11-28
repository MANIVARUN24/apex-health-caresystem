package com.apexcare.appointment.service;

import com.apexcare.appointment.dto.DoctorDTO;
import com.apexcare.appointment.dto.TimeSlotDTO;
import com.apexcare.appointment.entity.Appointment;
import com.apexcare.appointment.entity.AppointmentStatus;
import com.apexcare.appointment.entity.Doctor;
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
class DoctorServiceUnitTest {

    @Mock
    private DoctorRepository doctorRepository;

    @Mock
    private AppointmentRepository appointmentRepository;

    @InjectMocks
    private DoctorService doctorService;

    private Doctor sampleDoctor;

    @BeforeEach
    void setUp() {
        sampleDoctor = Doctor.builder()
                .id(1L)
                .name("Dr. House")
                .specialization("Diagnostics")
                .consultationFee(BigDecimal.valueOf(250.00))
                .active(true)
                .build();
    }

    @Test
    @DisplayName("getAllDoctors returns repository findAll list")
    void testGetAllDoctors() {
        when(doctorRepository.findAll()).thenReturn(List.of(sampleDoctor));
        List<Doctor> result = doctorService.getAllDoctors();
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Dr. House");
    }

    @Test
    @DisplayName("getDoctorById returns doctor when found")
    void testGetDoctorByIdFound() {
        when(doctorRepository.findById(1L)).thenReturn(Optional.of(sampleDoctor));
        Doctor doctor = doctorService.getDoctorById(1L);
        assertThat(doctor).isNotNull();
        assertThat(doctor.getId()).isEqualTo(1L);
    }

    @Test
    @DisplayName("getDoctorById throws ResourceNotFoundException when missing")
    void testGetDoctorByIdNotFound() {
        when(doctorRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> doctorService.getDoctorById(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Doctor not found with id: 999");
    }

    @Test
    @DisplayName("createDoctor trims and saves doctor entity")
    void testCreateDoctor() {
        DoctorDTO dto = DoctorDTO.builder()
                .name("  Dr. Strange  ")
                .specialization("  Surgeon  ")
                .consultationFee(BigDecimal.valueOf(300))
                .active(true)
                .build();

        when(doctorRepository.save(any(Doctor.class))).thenAnswer(inv -> {
            Doctor d = inv.getArgument(0);
            d.setId(2L);
            return d;
        });

        Doctor created = doctorService.createDoctor(dto);
        assertThat(created.getId()).isEqualTo(2L);
        assertThat(created.getName()).isEqualTo("Dr. Strange");
        assertThat(created.getSpecialization()).isEqualTo("Surgeon");
    }

    @Test
    @DisplayName("updateDoctor updates properties and saves")
    void testUpdateDoctor() {
        when(doctorRepository.findById(1L)).thenReturn(Optional.of(sampleDoctor));
        when(doctorRepository.save(any(Doctor.class))).thenAnswer(inv -> inv.getArgument(0));

        DoctorDTO dto = DoctorDTO.builder()
                .name("Dr. Greg House")
                .specialization("Infectious Diseases")
                .consultationFee(BigDecimal.valueOf(275))
                .active(true)
                .build();

        Doctor updated = doctorService.updateDoctor(1L, dto);
        assertThat(updated.getName()).isEqualTo("Dr. Greg House");
        assertThat(updated.getSpecialization()).isEqualTo("Infectious Diseases");
        assertThat(updated.getConsultationFee()).isEqualTo(BigDecimal.valueOf(275));
    }

    @Test
    @DisplayName("deleteDoctor removes doctor from repository")
    void testDeleteDoctor() {
        when(doctorRepository.findById(1L)).thenReturn(Optional.of(sampleDoctor));
        doNothing().when(doctorRepository).delete(sampleDoctor);

        doctorService.deleteDoctor(1L);
        verify(doctorRepository, times(1)).delete(sampleDoctor);
    }

    @Test
    @DisplayName("getDoctorAvailability returns empty when doctor is inactive")
    void testGetDoctorAvailabilityInactive() {
        sampleDoctor.setActive(false);
        when(doctorRepository.findById(1L)).thenReturn(Optional.of(sampleDoctor));

        List<TimeSlotDTO> slots = doctorService.getDoctorAvailability(1L, LocalDate.now().plusDays(1));
        assertThat(slots).isEmpty();
    }

    @Test
    @DisplayName("getDoctorAvailability filters out scheduled appointments")
    void testGetDoctorAvailabilityWithBookedSlot() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        when(doctorRepository.findById(1L)).thenReturn(Optional.of(sampleDoctor));

        Appointment booked = Appointment.builder()
                .id(10L)
                .doctorId(1L)
                .appointmentDate(tomorrow)
                .startTime(LocalTime.of(9, 0))
                .endTime(LocalTime.of(9, 30))
                .status(AppointmentStatus.SCHEDULED)
                .build();

        when(appointmentRepository.findByDoctorIdAndAppointmentDate(1L, tomorrow))
                .thenReturn(List.of(booked));

        List<TimeSlotDTO> slots = doctorService.getDoctorAvailability(1L, tomorrow);
        assertThat(slots).isNotEmpty();
        // The 09:00 - 09:30 slot must not be in the available slots
        assertThat(slots.stream().anyMatch(s -> s.getStartTime().equals(LocalTime.of(9, 0)))).isFalse();
        // The 09:30 - 10:00 slot must be available
        assertThat(slots.stream().anyMatch(s -> s.getStartTime().equals(LocalTime.of(9, 30)))).isTrue();
    }
}
