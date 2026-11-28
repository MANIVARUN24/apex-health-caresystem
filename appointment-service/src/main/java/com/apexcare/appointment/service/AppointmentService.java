package com.apexcare.appointment.service;

import com.apexcare.appointment.client.BillingClient;
import com.apexcare.appointment.client.PatientClient;
import com.apexcare.appointment.client.dto.BillGenerateRequest;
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
import com.apexcare.appointment.util.AppointmentValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final PatientClient patientClient;
    private final BillingClient billingClient;

    @Transactional
    public Appointment bookAppointment(BookAppointmentRequest request) {
        // 1. Inter-service call to patient-service: verify patient existence
        ExistsResponse existsResponse = patientClient.checkPatientExists(request.getPatientId());
        if (existsResponse == null || !existsResponse.isExists()) {
            throw new ResourceNotFoundException("Patient not found with id: " + request.getPatientId());
        }

        // 2. Acquire PESSIMISTIC_WRITE lock on the Doctor record to serialize concurrent bookings for this doctor
        Doctor doctor = doctorRepository.findByIdForUpdate(request.getDoctorId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found with id: " + request.getDoctorId()));

        // 3. Validate scheduling rules (date not in past, times within 09:00-17:00, endTime > startTime, doctor active)
        AppointmentValidator.validateAppointmentSchedule(
                request.getAppointmentDate(),
                request.getStartTime(),
                request.getEndTime(),
                doctor
        );

        // 4. Check for overlapping SCHEDULED appointments for this doctor on this date
        long overlapCount = appointmentRepository.countOverlappingAppointments(
                request.getDoctorId(),
                request.getAppointmentDate(),
                request.getStartTime(),
                request.getEndTime(),
                null
        );

        if (overlapCount > 0) {
            throw new AppointmentOverlapException(
                    "Doctor " + doctor.getName() + " already has an overlapping appointment on " +
                    request.getAppointmentDate() + " between " + request.getStartTime() + " and " + request.getEndTime()
            );
        }

        // 5. Save and return appointment
        Appointment appointment = Appointment.builder()
                .patientId(request.getPatientId())
                .doctorId(request.getDoctorId())
                .appointmentDate(request.getAppointmentDate())
                .startTime(request.getStartTime())
                .endTime(request.getEndTime())
                .status(AppointmentStatus.SCHEDULED)
                .reason(request.getReason())
                .build();

        Appointment saved = appointmentRepository.save(appointment);
        log.info("Booked appointment id: {} for patient: {} with doctor: {} on: {}",
                saved.getId(), request.getPatientId(), doctor.getName(), saved.getAppointmentDate());
        return saved;
    }

    @Transactional
    public Appointment rescheduleAppointment(Long id, RescheduleAppointmentRequest request) {
        Appointment appointment = getAppointmentById(id);

        if (appointment.getStatus() != AppointmentStatus.SCHEDULED) {
            throw new InvalidAppointmentOperationException(
                    "Only SCHEDULED appointments can be rescheduled. Current status: " + appointment.getStatus()
            );
        }

        // 1. Acquire PESSIMISTIC_WRITE lock on the Doctor record
        Doctor doctor = doctorRepository.findByIdForUpdate(appointment.getDoctorId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found with id: " + appointment.getDoctorId()));

        // 2. Validate schedule
        AppointmentValidator.validateAppointmentSchedule(
                request.getAppointmentDate(),
                request.getStartTime(),
                request.getEndTime(),
                doctor
        );

        // 3. Check for overlapping appointments excluding current appointment id
        long overlapCount = appointmentRepository.countOverlappingAppointments(
                appointment.getDoctorId(),
                request.getAppointmentDate(),
                request.getStartTime(),
                request.getEndTime(),
                appointment.getId()
        );

        if (overlapCount > 0) {
            throw new AppointmentOverlapException(
                    "Doctor " + doctor.getName() + " already has an overlapping appointment on " +
                    request.getAppointmentDate() + " between " + request.getStartTime() + " and " + request.getEndTime()
            );
        }

        appointment.setAppointmentDate(request.getAppointmentDate());
        appointment.setStartTime(request.getStartTime());
        appointment.setEndTime(request.getEndTime());
        if (request.getReason() != null) {
            appointment.setReason(request.getReason());
        }

        return appointmentRepository.save(appointment);
    }

    @Transactional
    public Appointment cancelAppointment(Long id) {
        Appointment appointment = getAppointmentById(id);

        if (appointment.getStatus() == AppointmentStatus.CANCELLED) {
            throw new InvalidAppointmentOperationException("Appointment is already cancelled");
        }

        if (appointment.getStatus() == AppointmentStatus.COMPLETED) {
            throw new InvalidAppointmentOperationException("Cannot cancel a completed appointment");
        }

        appointment.setStatus(AppointmentStatus.CANCELLED);
        return appointmentRepository.save(appointment);
    }

    @Transactional
    public Appointment completeAppointment(Long id, CompleteAppointmentRequest request) {
        Appointment appointment = getAppointmentById(id);

        if (appointment.getStatus() != AppointmentStatus.SCHEDULED) {
            throw new InvalidAppointmentOperationException(
                    "Only SCHEDULED appointments can be marked as COMPLETED. Current status: " + appointment.getStatus()
            );
        }

        Doctor doctor = doctorRepository.findById(appointment.getDoctorId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found with id: " + appointment.getDoctorId()));

        // Inter-service call to billing-service: generate consultation bill
        BillGenerateRequest billRequest = BillGenerateRequest.builder()
                .patientId(appointment.getPatientId())
                .appointmentId(appointment.getId())
                .consultationFee(doctor.getConsultationFee())
                .build();

        ApiResponse<BillResponseDTO> billResponse = billingClient.generateBill(billRequest);
        Long billId = null;
        if (billResponse != null && billResponse.getData() != null) {
            billId = billResponse.getData().getId();
            log.info("Generated bill {} (id={}) for appointment {}",
                    billResponse.getData().getBillNumber(), billId, appointment.getId());
        }

        appointment.setStatus(AppointmentStatus.COMPLETED);
        appointment.setBillId(billId);

        if (request != null && request.getNotes() != null) {
            appointment.setNotes(request.getNotes());
        }

        return appointmentRepository.save(appointment);
    }

    @Transactional(readOnly = true)
    public Appointment getAppointmentById(Long id) {
        return appointmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with id: " + id));
    }

    @Transactional(readOnly = true)
    public List<Appointment> getAppointmentsByPatientId(Long patientId) {
        return appointmentRepository.findByPatientId(patientId);
    }

    @Transactional(readOnly = true)
    public List<Appointment> getAppointmentsByDoctorId(Long doctorId, LocalDate date) {
        if (date != null) {
            return appointmentRepository.findByDoctorIdAndAppointmentDate(doctorId, date);
        }
        return appointmentRepository.findByDoctorId(doctorId);
    }
}
