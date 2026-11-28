package com.apexcare.appointment.util;

import com.apexcare.appointment.entity.Doctor;
import com.apexcare.appointment.exception.InvalidAppointmentOperationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;

class AppointmentValidatorOverlapTest {

    @Test
    @DisplayName("Touching boundaries: 10:00-10:30 and 10:30-11:00 must NOT overlap (allowed)")
    void testTouchingBoundariesAllowed() {
        LocalTime start1 = LocalTime.of(10, 0);
        LocalTime end1 = LocalTime.of(10, 30);
        LocalTime start2 = LocalTime.of(10, 30);
        LocalTime end2 = LocalTime.of(11, 0);

        boolean overlaps = AppointmentValidator.isTimeOverlapping(start1, end1, start2, end2);
        assertFalse(overlaps, "Adjacent time slots touching at boundary must not overlap");

        boolean reverseOverlaps = AppointmentValidator.isTimeOverlapping(start2, end2, start1, end1);
        assertFalse(reverseOverlaps, "Reverse adjacent time slots touching at boundary must not overlap");
    }

    @Test
    @DisplayName("Partial overlap: starts before, ends inside (10:00-10:45 overlaps 10:30-11:00)")
    void testPartialOverlapStartsBefore() {
        LocalTime start1 = LocalTime.of(10, 0);
        LocalTime end1 = LocalTime.of(10, 45);
        LocalTime start2 = LocalTime.of(10, 30);
        LocalTime end2 = LocalTime.of(11, 0);

        assertTrue(AppointmentValidator.isTimeOverlapping(start1, end1, start2, end2));
        assertTrue(AppointmentValidator.isTimeOverlapping(start2, end2, start1, end1));
    }

    @Test
    @DisplayName("Partial overlap: starts inside, ends after (10:15-10:45 overlaps 10:00-10:30)")
    void testPartialOverlapStartsInside() {
        LocalTime start1 = LocalTime.of(10, 15);
        LocalTime end1 = LocalTime.of(10, 45);
        LocalTime start2 = LocalTime.of(10, 0);
        LocalTime end2 = LocalTime.of(10, 30);

        assertTrue(AppointmentValidator.isTimeOverlapping(start1, end1, start2, end2));
        assertTrue(AppointmentValidator.isTimeOverlapping(start2, end2, start1, end1));
    }

    @Test
    @DisplayName("Full containment: new appointment is completely inside existing (10:15-10:45 inside 10:00-11:00)")
    void testFullContainmentInside() {
        LocalTime start1 = LocalTime.of(10, 15);
        LocalTime end1 = LocalTime.of(10, 45);
        LocalTime start2 = LocalTime.of(10, 0);
        LocalTime end2 = LocalTime.of(11, 0);

        assertTrue(AppointmentValidator.isTimeOverlapping(start1, end1, start2, end2));
    }

    @Test
    @DisplayName("Full containment: new appointment completely covers existing (09:30-11:30 covers 10:00-11:00)")
    void testFullContainmentCovers() {
        LocalTime start1 = LocalTime.of(9, 30);
        LocalTime end1 = LocalTime.of(11, 30);
        LocalTime start2 = LocalTime.of(10, 0);
        LocalTime end2 = LocalTime.of(11, 0);

        assertTrue(AppointmentValidator.isTimeOverlapping(start1, end1, start2, end2));
    }

    @Test
    @DisplayName("Exact match: identical start and end times (10:00-10:30 and 10:00-10:30)")
    void testExactMatch() {
        LocalTime start1 = LocalTime.of(10, 0);
        LocalTime end1 = LocalTime.of(10, 30);
        LocalTime start2 = LocalTime.of(10, 0);
        LocalTime end2 = LocalTime.of(10, 30);

        assertTrue(AppointmentValidator.isTimeOverlapping(start1, end1, start2, end2));
    }

    @Test
    @DisplayName("Schedule validation rules: past date rejected")
    void testPastDateRejected() {
        Doctor doctor = Doctor.builder().id(1L).name("Dr. Smith").active(true).consultationFee(BigDecimal.valueOf(500)).build();
        LocalDate pastDate = LocalDate.now().minusDays(1);

        assertThrows(InvalidAppointmentOperationException.class, () ->
                AppointmentValidator.validateAppointmentSchedule(pastDate, LocalTime.of(10, 0), LocalTime.of(10, 30), doctor));
    }

    @Test
    @DisplayName("Schedule validation rules: outside 09:00-17:00 rejected")
    void testOutsideClinicHoursRejected() {
        Doctor doctor = Doctor.builder().id(1L).name("Dr. Smith").active(true).consultationFee(BigDecimal.valueOf(500)).build();
        LocalDate futureDate = LocalDate.now().plusDays(2);

        // Before 09:00
        assertThrows(InvalidAppointmentOperationException.class, () ->
                AppointmentValidator.validateAppointmentSchedule(futureDate, LocalTime.of(8, 30), LocalTime.of(9, 30), doctor));

        // After 17:00
        assertThrows(InvalidAppointmentOperationException.class, () ->
                AppointmentValidator.validateAppointmentSchedule(futureDate, LocalTime.of(16, 30), LocalTime.of(17, 30), doctor));
    }

    @Test
    @DisplayName("Schedule validation rules: endTime before startTime rejected")
    void testEndTimeBeforeStartTimeRejected() {
        Doctor doctor = Doctor.builder().id(1L).name("Dr. Smith").active(true).consultationFee(BigDecimal.valueOf(500)).build();
        LocalDate futureDate = LocalDate.now().plusDays(2);

        assertThrows(InvalidAppointmentOperationException.class, () ->
                AppointmentValidator.validateAppointmentSchedule(futureDate, LocalTime.of(11, 0), LocalTime.of(10, 0), doctor));
    }

    @Test
    @DisplayName("Schedule validation rules: inactive doctor rejected")
    void testInactiveDoctorRejected() {
        Doctor inactiveDoctor = Doctor.builder().id(1L).name("Dr. Inactive").active(false).consultationFee(BigDecimal.valueOf(500)).build();
        LocalDate futureDate = LocalDate.now().plusDays(2);

        assertThrows(InvalidAppointmentOperationException.class, () ->
                AppointmentValidator.validateAppointmentSchedule(futureDate, LocalTime.of(10, 0), LocalTime.of(10, 30), inactiveDoctor));
    }
}
