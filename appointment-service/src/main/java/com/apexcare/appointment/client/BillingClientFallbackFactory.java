package com.apexcare.appointment.client;

import com.apexcare.appointment.client.dto.BillGenerateRequest;
import com.apexcare.appointment.client.dto.BillResponseDTO;
import com.apexcare.appointment.dto.ApiResponse;
import com.apexcare.appointment.exception.DuplicateResourceException;
import com.apexcare.appointment.exception.InvalidAppointmentOperationException;
import com.apexcare.appointment.exception.ResourceNotFoundException;
import com.apexcare.appointment.exception.ServiceUnavailableException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class BillingClientFallbackFactory implements FallbackFactory<BillingClient> {

    @Override
    public BillingClient create(Throwable cause) {
        return new BillingClient() {
            @Override
            public ApiResponse<BillResponseDTO> generateBill(BillGenerateRequest request) {
                if (cause instanceof DuplicateResourceException dre) {
                    throw dre;
                }
                if (cause instanceof ResourceNotFoundException rnfe) {
                    throw rnfe;
                }
                if (cause instanceof InvalidAppointmentOperationException iaoe) {
                    throw iaoe;
                }
                log.error("Fallback triggered for BillingClient.generateBill(appointmentId={}): {}", request.getAppointmentId(), cause.getMessage());
                throw new ServiceUnavailableException(
                        "Billing Service is currently unavailable. Please try again later."
                );
            }
        };
    }
}
