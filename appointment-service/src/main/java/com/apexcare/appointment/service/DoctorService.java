package com.apexcare.appointment.service;

import com.apexcare.appointment.dto.DoctorDTO;
import com.apexcare.appointment.dto.TimeSlotDTO;
import com.apexcare.appointment.entity.Appointment;
import com.apexcare.appointment.entity.AppointmentStatus;
import com.apexcare.appointment.entity.Doctor;
import com.apexcare.appointment.exception.ResourceNotFoundException;
import com.apexcare.appointment.repository.AppointmentRepository;
import com.apexcare.appointment.repository.DoctorRepository;
import com.apexcare.appointment.util.AppointmentValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DoctorService {

    private final DoctorRepository doctorRepository;
    private final AppointmentRepository appointmentRepository;

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    @Transactional(readOnly = true)
    public List<Doctor> getAllDoctors() {
        return doctorRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Doctor getDoctorById(Long id) {
        return doctorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found with id: " + id));
    }

    @Transactional
    public Doctor createDoctor(DoctorDTO dto) {
        Doctor doctor = Doctor.builder()
                .name(dto.getName().trim())
                .specialization(dto.getSpecialization().trim())
                .consultationFee(dto.getConsultationFee())
                .active(dto.isActive())
                .build();
        return doctorRepository.save(doctor);
    }

    @Transactional
    public Doctor updateDoctor(Long id, DoctorDTO dto) {
        Doctor doctor = getDoctorById(id);
        doctor.setName(dto.getName().trim());
        doctor.setSpecialization(dto.getSpecialization().trim());
        doctor.setConsultationFee(dto.getConsultationFee());
        doctor.setActive(dto.isActive());
        return doctorRepository.save(doctor);
    }

    @Transactional
    public void deleteDoctor(Long id) {
        Doctor doctor = getDoctorById(id);
        doctorRepository.delete(doctor);
    }

    @Transactional(readOnly = true)
    public List<TimeSlotDTO> getDoctorAvailability(Long doctorId, LocalDate date) {
        Doctor doctor = getDoctorById(doctorId);
        if (!doctor.isActive()) {
            return List.of();
        }

        List<Appointment> bookedAppointments = appointmentRepository.findByDoctorIdAndAppointmentDate(doctorId, date)
                .stream()
                .filter(a -> a.getStatus() == AppointmentStatus.SCHEDULED)
                .toList();

        List<TimeSlotDTO> availableSlots = new ArrayList<>();
        LocalTime current = AppointmentValidator.CLINIC_OPEN; // 09:00

        while (current.plusMinutes(30).compareTo(AppointmentValidator.CLINIC_CLOSE) <= 0) {
            LocalTime slotStart = current;
            LocalTime slotEnd = current.plusMinutes(30);

            boolean isOccupied = bookedAppointments.stream().anyMatch(a ->
                    AppointmentValidator.isTimeOverlapping(slotStart, slotEnd, a.getStartTime(), a.getEndTime())
            );

            if (!isOccupied) {
                availableSlots.add(TimeSlotDTO.builder()
                        .startTime(slotStart)
                        .endTime(slotEnd)
                        .slot(slotStart.format(TIME_FORMATTER) + " - " + slotEnd.format(TIME_FORMATTER))
                        .build());
            }

            current = current.plusMinutes(30);
        }

        return availableSlots;
    }
}
