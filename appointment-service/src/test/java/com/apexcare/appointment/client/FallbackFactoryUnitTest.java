package com.apexcare.appointment.client;

import com.apexcare.appointment.client.dto.BillGenerateRequest;
import com.apexcare.appointment.client.dto.BillResponseDTO;
import com.apexcare.appointment.client.dto.ExistsResponse;
import com.apexcare.appointment.dto.ApiResponse;
import com.apexcare.appointment.exception.DuplicateResourceException;
import com.apexcare.appointment.exception.InvalidAppointmentOperationException;
import com.apexcare.appointment.exception.ResourceNotFoundException;
import com.apexcare.appointment.exception.ServiceUnavailableException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FallbackFactoryUnitTest {

    @Test
    @DisplayName("PatientClientFallbackFactory re-throws ResourceNotFoundException directly")
    void testPatientFallbackRethrowsResourceNotFound() {
        PatientClientFallbackFactory factory = new PatientClientFallbackFactory();
        PatientClient client = factory.create(new ResourceNotFoundException("Patient not found"));

        assertThatThrownBy(() -> client.checkPatientExists(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Patient not found");
    }

    @Test
    @DisplayName("PatientClientFallbackFactory wraps connection failure into ServiceUnavailableException")
    void testPatientFallbackWrapsConnectionFailure() {
        PatientClientFallbackFactory factory = new PatientClientFallbackFactory();
        PatientClient client = factory.create(new RuntimeException("Connection refused"));

        assertThatThrownBy(() -> client.checkPatientExists(1L))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessageContaining("Patient Service is currently unavailable");
    }

    @Test
    @DisplayName("BillingClientFallbackFactory re-throws DuplicateResourceException directly")
    void testBillingFallbackRethrowsDuplicate() {
        BillingClientFallbackFactory factory = new BillingClientFallbackFactory();
        BillingClient client = factory.create(new DuplicateResourceException("Bill already exists"));

        BillGenerateRequest req = BillGenerateRequest.builder().appointmentId(100L).build();
        assertThatThrownBy(() -> client.generateBill(req))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("Bill already exists");
    }

    @Test
    @DisplayName("BillingClientFallbackFactory wraps network exception into ServiceUnavailableException")
    void testBillingFallbackWrapsNetworkFailure() {
        BillingClientFallbackFactory factory = new BillingClientFallbackFactory();
        BillingClient client = factory.create(new RuntimeException("Socket timeout"));

        BillGenerateRequest req = BillGenerateRequest.builder().appointmentId(100L).build();
        assertThatThrownBy(() -> client.generateBill(req))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessageContaining("Billing Service is currently unavailable");
    }
}
