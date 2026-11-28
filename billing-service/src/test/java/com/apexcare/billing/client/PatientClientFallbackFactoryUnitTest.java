package com.apexcare.billing.client;

import com.apexcare.billing.client.dto.PatientDTO;
import com.apexcare.billing.dto.ApiResponse;
import com.apexcare.billing.exception.ResourceNotFoundException;
import com.apexcare.billing.exception.ServiceUnavailableException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PatientClientFallbackFactoryUnitTest {

    @Test
    @DisplayName("PatientClientFallbackFactory re-throws ResourceNotFoundException directly")
    void testPatientFallbackRethrowsResourceNotFound() {
        PatientClientFallbackFactory factory = new PatientClientFallbackFactory();
        PatientClient client = factory.create(new ResourceNotFoundException("Patient not found with id: 999"));

        assertThatThrownBy(() -> client.getPatientById(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Patient not found with id: 999");
    }

    @Test
    @DisplayName("PatientClientFallbackFactory wraps downstream network failure into ServiceUnavailableException")
    void testPatientFallbackWrapsNetworkFailure() {
        PatientClientFallbackFactory factory = new PatientClientFallbackFactory();
        PatientClient client = factory.create(new RuntimeException("Connection refused to patient-service:8082"));

        assertThatThrownBy(() -> client.getPatientById(1L))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessageContaining("Patient Service is currently unavailable");
    }
}
