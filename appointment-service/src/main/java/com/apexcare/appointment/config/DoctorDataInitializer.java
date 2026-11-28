package com.apexcare.appointment.config;

import com.apexcare.appointment.entity.Doctor;
import com.apexcare.appointment.repository.DoctorRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class DoctorDataInitializer implements CommandLineRunner {

    private final DoctorRepository doctorRepository;

    @Override
    public void run(String... args) {
        if (doctorRepository.count() == 0) {
            List<Doctor> doctors = List.of(
                    Doctor.builder()
                            .name("Dr. Sarah Jenkins")
                            .specialization("Cardiology")
                            .consultationFee(BigDecimal.valueOf(600.00))
                            .active(true)
                            .build(),
                    Doctor.builder()
                            .name("Dr. Robert Chen")
                            .specialization("Neurology")
                            .consultationFee(BigDecimal.valueOf(750.00))
                            .active(true)
                            .build(),
                    Doctor.builder()
                            .name("Dr. Emily Rodriguez")
                            .specialization("Pediatrics")
                            .consultationFee(BigDecimal.valueOf(450.00))
                            .active(true)
                            .build(),
                    Doctor.builder()
                            .name("Dr. Michael Chang")
                            .specialization("General Medicine")
                            .consultationFee(BigDecimal.valueOf(350.00))
                            .active(true)
                            .build(),
                    Doctor.builder()
                            .name("Dr. Priya Sharma")
                            .specialization("Dermatology")
                            .consultationFee(BigDecimal.valueOf(500.00))
                            .active(true)
                            .build()
            );
            doctorRepository.saveAll(doctors);
            log.info("Seeded {} sample doctors into appointment_db", doctors.size());
        }
    }
}
