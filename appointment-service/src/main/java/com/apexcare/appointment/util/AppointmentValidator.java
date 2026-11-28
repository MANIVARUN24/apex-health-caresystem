package com.apexcare.appointment.util;

import com.apexcare.appointment.entity.Doctor;
import com.apexcare.appointment.exception.InvalidAppointmentOperationException;

import java.time.LocalDate;
import java.time.LocalTime;

public class AppointmentValidator {

    public static final LocalTime CLINIC_OPEN = LocalTime.of(9, 0);
    public static final LocalTime CLINIC_CLOSE = LocalTime.of(17, 0);

    public static void validateAppointmentSchedule(LocalDate appointmentDate, LocalTime startTime, LocalTime endTime, Doctor doctor) {
        if (appointmentDate == null || startTime == null || endTime == null) {
            throw new InvalidAppointmentOperationException("Appointment date, start time, and end time are required");
        }

        if (appointmentDate.isBefore(LocalDate.now())) {
            throw new InvalidAppointmentOperationException("Appointment date cannot be in the past: " + appointmentDate);
        }

        if (!endTime.isAfter(startTime)) {
            throw new InvalidAppointmentOperationException("End time (" + endTime + ") must be after start time (" + startTime + ")");
        }

        if (startTime.isBefore(CLINIC_OPEN) || endTime.isAfter(CLINIC_CLOSE)) {
            throw new InvalidAppointmentOperationException("Appointment must be scheduled within clinic working hours (09:00 - 17:00). Provided: " + startTime + " - " + endTime);
        }

        if (doctor != null && !doctor.isActive()) {
            throw new InvalidAppointmentOperationException("Doctor " + doctor.getName() + " is currently inactive and cannot accept appointments");
        }
    }

    public static boolean isTimeOverlapping(LocalTime start1, LocalTime end1, LocalTime start2, LocalTime end2) {
        return start1.isBefore(end2) && end1.isAfter(start2);
    }
}
