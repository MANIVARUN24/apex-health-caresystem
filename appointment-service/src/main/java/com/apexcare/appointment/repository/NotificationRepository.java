package com.apexcare.appointment.repository;

import com.apexcare.appointment.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findByPatientIdOrderBySentAtDesc(Long patientId);

    List<Notification> findByAppointmentIdOrderBySentAtDesc(Long appointmentId);
}
