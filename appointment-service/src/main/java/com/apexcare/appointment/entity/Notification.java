package com.apexcare.appointment.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "notifications")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "patient_id", nullable = false)
    private Long patientId;

    @Column(name = "appointment_id")
    private Long appointmentId;

    @Column(name = "recipient_contact", nullable = false)
    private String recipientContact;

    @Column(name = "notification_type", nullable = false)
    private String notificationType; // BOOKING_CONFIRMATION, RESCHEDULE_ALERT, CANCELLATION_NOTICE, REMINDER

    @Column(name = "channel", nullable = false)
    private String channel; // SMS, EMAIL, IN_APP

    @Column(name = "message", length = 1000, nullable = false)
    private String message;

    @Column(name = "status", nullable = false)
    private String status; // SENT, DELIVERED, PENDING

    @CreationTimestamp
    @Column(name = "sent_at", updatable = false)
    private LocalDateTime sentAt;
}
