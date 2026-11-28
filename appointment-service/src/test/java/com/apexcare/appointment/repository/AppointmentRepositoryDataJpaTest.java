package com.apexcare.appointment.repository;

import com.apexcare.appointment.entity.Appointment;
import com.apexcare.appointment.entity.AppointmentStatus;
import com.apexcare.appointment.entity.Doctor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class AppointmentRepositoryDataJpaTest {

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private DoctorRepository doctorRepository;

    private Doctor savedDoctor;
    private LocalDate targetDate;

    @BeforeEach
    void setUp() {
        appointmentRepository.deleteAll();
        doctorRepository.deleteAll();

        Doctor doctor = Doctor.builder()
                .name("Dr. Gregory House")
                .specialization("Diagnostics")
                .consultationFee(BigDecimal.valueOf(1000.00))
                .active(true)
                .build();
        savedDoctor = doctorRepository.save(doctor);
        targetDate = LocalDate.now().plusDays(3);
    }

    @Test
    @DisplayName("Overlapping query: counts SCHEDULED overlapping appointment")
    void testCountOverlappingAppointmentsWithScheduled() {
        Appointment existing = Appointment.builder()
                .doctorId(savedDoctor.getId())
                .patientId(1L)
                .appointmentDate(targetDate)
                .startTime(LocalTime.of(10, 0))
                .endTime(LocalTime.of(10, 30))
                .status(AppointmentStatus.SCHEDULED)
                .build();
        appointmentRepository.save(existing);

        // Overlapping slot: 10:15 - 10:45
        long overlapCount = appointmentRepository.countOverlappingAppointments(
                savedDoctor.getId(),
                targetDate,
                LocalTime.of(10, 15),
                LocalTime.of(10, 45),
                null
        );
        assertEquals(1, overlapCount);

        // Non-overlapping slot (touching boundary): 10:30 - 11:00
        long adjacentCount = appointmentRepository.countOverlappingAppointments(
                savedDoctor.getId(),
                targetDate,
                LocalTime.of(10, 30),
                LocalTime.of(11, 0),
                null
        );
        assertEquals(0, adjacentCount);
    }

    @Test
    @DisplayName("Overlapping query: CANCELLED overlapping appointment is NOT counted")
    void testCancelledAppointmentDoesNotBlockBooking() {
        Appointment cancelled = Appointment.builder()
                .doctorId(savedDoctor.getId())
                .patientId(1L)
                .appointmentDate(targetDate)
                .startTime(LocalTime.of(10, 0))
                .endTime(LocalTime.of(10, 30))
                .status(AppointmentStatus.CANCELLED)
                .build();
        appointmentRepository.save(cancelled);

        // Same slot: 10:00 - 10:30
        long overlapCount = appointmentRepository.countOverlappingAppointments(
                savedDoctor.getId(),
                targetDate,
                LocalTime.of(10, 0),
                LocalTime.of(10, 30),
                null
        );
        assertEquals(0, overlapCount, "Cancelled appointment must not count as overlap");
    }

    @Test
    @DisplayName("Overlapping query: excludes own id when rescheduling into own slot")
    void testExcludeIdForReschedulingOwnSlot() {
        Appointment existing = Appointment.builder()
                .doctorId(savedDoctor.getId())
                .patientId(1L)
                .appointmentDate(targetDate)
                .startTime(LocalTime.of(10, 0))
                .endTime(LocalTime.of(10, 30))
                .status(AppointmentStatus.SCHEDULED)
                .build();
        Appointment saved = appointmentRepository.save(existing);

        // Checking same slot but passing excludeId = saved.getId()
        long overlapCount = appointmentRepository.countOverlappingAppointments(
                savedDoctor.getId(),
                targetDate,
                LocalTime.of(10, 0),
                LocalTime.of(10, 30),
                saved.getId()
        );
        assertEquals(0, overlapCount, "Excluding own ID allows rescheduling into same or modified slot");
    }

    @Test
    @DisplayName("DoctorRepository findByIdForUpdate acquires lock and returns doctor")
    void testFindByIdForUpdate() {
        Optional<Doctor> found = doctorRepository.findByIdForUpdate(savedDoctor.getId());
        assertTrue(found.isPresent());
        assertEquals(savedDoctor.getName(), found.get().getName());
    }
}
