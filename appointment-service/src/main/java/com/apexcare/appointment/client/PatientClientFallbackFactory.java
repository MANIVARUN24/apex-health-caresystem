package com.apexcare.appointment.client;

import com.apexcare.appointment.client.dto.ExistsResponse;
import com.apexcare.appointment.exception.ResourceNotFoundException;
import com.apexcare.appointment.exception.ServiceUnavailableException;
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
            public ExistsResponse checkPatientExists(Long id) {
                if (cause instanceof ResourceNotFoundException rnfe) {
                    throw rnfe;
                }
                log.error("Fallback triggered for PatientClient.checkPatientExists(id={}): {}", id, cause.getMessage());
                throw new ServiceUnavailableException(
                        "Patient Service is currently unavailable. Please try again later."
                );
            }
        };
    }
}
