package com.apexcare.billing.client;

import com.apexcare.billing.client.dto.PatientDTO;
import com.apexcare.billing.dto.ApiResponse;
import com.apexcare.billing.exception.ResourceNotFoundException;
import com.apexcare.billing.exception.ServiceUnavailableException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class PatientClientFallbackFactory implements FallbackFactory<PatientClient> {

    @Override
    public PatientClient create(Throwable cause) {
        return new PatientClient() {
            @Override
            public ApiResponse<PatientDTO> getPatientById(Long id) {
                if (cause instanceof ResourceNotFoundException rnfe) {
                    throw rnfe;
                }
                log.error("Fallback triggered for Billing PatientClient.getPatientById(id={}): {}", id, cause.getMessage());
                throw new ServiceUnavailableException(
                        "Patient Service is currently unavailable. Please try again later."
                );
            }
        };
    }
}
