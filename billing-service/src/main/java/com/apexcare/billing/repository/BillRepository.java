package com.apexcare.billing.repository;

import com.apexcare.billing.entity.Bill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BillRepository extends JpaRepository<Bill, Long> {

    boolean existsByAppointmentId(Long appointmentId);

    Optional<Bill> findByAppointmentId(Long appointmentId);

    List<Bill> findByPatientId(Long patientId);

    Optional<Bill> findByBillNumber(String billNumber);

    Optional<Bill> findTopByOrderByIdDesc();
}
