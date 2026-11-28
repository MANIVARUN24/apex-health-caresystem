package com.apexcare.appointment.client;

import com.apexcare.appointment.client.dto.ExistsResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "patient-service", fallbackFactory = PatientClientFallbackFactory.class)
public interface PatientClient {

    @GetMapping("/api/patients/{id}/exists")
    ExistsResponse checkPatientExists(@PathVariable("id") Long id);
}
