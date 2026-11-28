package com.apexcare.appointment.service;

import com.apexcare.appointment.client.BillingClient;
import com.apexcare.appointment.client.PatientClient;
import com.apexcare.appointment.client.dto.ExistsResponse;
import com.apexcare.appointment.dto.BookAppointmentRequest;
import com.apexcare.appointment.entity.Appointment;
import com.apexcare.appointment.entity.AppointmentStatus;
import com.apexcare.appointment.entity.Doctor;
import com.apexcare.appointment.exception.AppointmentOverlapException;
import com.apexcare.appointment.repository.AppointmentRepository;
import com.apexcare.appointment.repository.DoctorRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("test")
class AppointmentConcurrencyIntegrationTest {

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

    private Doctor doctor1;
    private Doctor doctor2;
    private LocalDate targetDate;

    @BeforeEach
    void setUp() {
        appointmentRepository.deleteAll();
        doctorRepository.deleteAll();

        doctor1 = doctorRepository.save(Doctor.builder()
                .name("Dr. Eric Foreman")
                .specialization("Neurology")
                .consultationFee(BigDecimal.valueOf(800.00))
                .active(true)
                .build());

        doctor2 = doctorRepository.save(Doctor.builder()
                .name("Dr. Robert Chase")
                .specialization("Surgeon")
                .consultationFee(BigDecimal.valueOf(900.00))
                .active(true)
                .build());

        targetDate = LocalDate.now().plusDays(5);
        when(patientClient.checkPatientExists(anyLong())).thenReturn(new ExistsResponse(true));
    }

    @AfterEach
    void tearDown() {
        appointmentRepository.deleteAll();
        doctorRepository.deleteAll();
    }

    @RepeatedTest(5)
    @DisplayName("Concurrency Test: Two threads booking the same doctor and slot simultaneously -> exactly 1 succeeds, 1 gets AppointmentOverlapException")
    void testConcurrentBookingSameDoctorAndSlot() throws Exception {
        int threads = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch readyLatch = new CountDownLatch(threads);
        CountDownLatch startGate = new CountDownLatch(1);

        BookAppointmentRequest request1 = BookAppointmentRequest.builder()
                .patientId(101L)
                .doctorId(doctor1.getId())
                .appointmentDate(targetDate)
                .startTime(LocalTime.of(14, 0))
                .endTime(LocalTime.of(14, 30))
                .reason("Thread 1 Booking")
                .build();

        BookAppointmentRequest request2 = BookAppointmentRequest.builder()
                .patientId(102L)
                .doctorId(doctor1.getId())
                .appointmentDate(targetDate)
                .startTime(LocalTime.of(14, 0))
                .endTime(LocalTime.of(14, 30))
                .reason("Thread 2 Booking")
                .build();

        List<Callable<Object>> tasks = new ArrayList<>();
        tasks.add(() -> {
            readyLatch.countDown();
            startGate.await();
            return appointmentService.bookAppointment(request1);
        });

        tasks.add(() -> {
            readyLatch.countDown();
            startGate.await();
            return appointmentService.bookAppointment(request2);
        });

        List<Future<Object>> futures = new ArrayList<>();
        for (Callable<Object> task : tasks) {
            futures.add(executor.submit(task));
        }

        readyLatch.await(5, TimeUnit.SECONDS);
        startGate.countDown(); // release all threads simultaneously

        int successCount = 0;
        int overlapExceptionCount = 0;

        for (Future<Object> future : futures) {
            try {
                Object result = future.get(10, TimeUnit.SECONDS);
                if (result instanceof Appointment) {
                    successCount++;
                }
            } catch (ExecutionException e) {
                Throwable cause = e.getCause();
                if (cause instanceof AppointmentOverlapException) {
                    overlapExceptionCount++;
                } else {
                    throw e;
                }
            }
        }

        executor.shutdown();
        executor.awaitTermination(5, TimeUnit.SECONDS);

        // Assert exactly 1 success and 1 AppointmentOverlapException
        assertEquals(1, successCount, "Exactly one thread must succeed");
        assertEquals(1, overlapExceptionCount, "Exactly one thread must fail with AppointmentOverlapException");

        // Assert database holds exactly 1 SCHEDULED appointment
        List<Appointment> appointmentsInDb = appointmentRepository.findByDoctorIdAndAppointmentDate(doctor1.getId(), targetDate);
        assertEquals(1, appointmentsInDb.size());
        assertEquals(AppointmentStatus.SCHEDULED, appointmentsInDb.get(0).getStatus());
    }

    @Test
    @DisplayName("Concurrency Test: Two threads booking DIFFERENT doctors at the same time must BOTH succeed")
    void testConcurrentBookingDifferentDoctorsBothSucceed() throws Exception {
        int threads = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch readyLatch = new CountDownLatch(threads);
        CountDownLatch startGate = new CountDownLatch(1);

        BookAppointmentRequest request1 = BookAppointmentRequest.builder()
                .patientId(101L)
                .doctorId(doctor1.getId())
                .appointmentDate(targetDate)
                .startTime(LocalTime.of(15, 0))
                .endTime(LocalTime.of(15, 30))
                .reason("Doctor 1 Booking")
                .build();

        BookAppointmentRequest request2 = BookAppointmentRequest.builder()
                .patientId(102L)
                .doctorId(doctor2.getId())
                .appointmentDate(targetDate)
                .startTime(LocalTime.of(15, 0))
                .endTime(LocalTime.of(15, 30))
                .reason("Doctor 2 Booking")
                .build();

        List<Callable<Object>> tasks = new ArrayList<>();
        tasks.add(() -> {
            readyLatch.countDown();
            startGate.await();
            return appointmentService.bookAppointment(request1);
        });

        tasks.add(() -> {
            readyLatch.countDown();
            startGate.await();
            return appointmentService.bookAppointment(request2);
        });

        List<Future<Object>> futures = new ArrayList<>();
        for (Callable<Object> task : tasks) {
            futures.add(executor.submit(task));
        }

        readyLatch.await(5, TimeUnit.SECONDS);
        startGate.countDown();

        int successCount = 0;
        for (Future<Object> future : futures) {
            Object result = future.get(10, TimeUnit.SECONDS);
            if (result instanceof Appointment) {
                successCount++;
            }
        }

        executor.shutdown();
        executor.awaitTermination(5, TimeUnit.SECONDS);

        assertEquals(2, successCount, "Both bookings for different doctors must succeed concurrently");
        assertEquals(2, appointmentRepository.count());
    }
}
