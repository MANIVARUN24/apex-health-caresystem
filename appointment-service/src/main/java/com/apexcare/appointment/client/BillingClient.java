package com.apexcare.appointment.client;

import com.apexcare.appointment.client.dto.BillGenerateRequest;
import com.apexcare.appointment.client.dto.BillResponseDTO;
import com.apexcare.appointment.dto.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "billing-service", fallbackFactory = BillingClientFallbackFactory.class)
public interface BillingClient {

    @PostMapping("/api/bills/generate")
    ApiResponse<BillResponseDTO> generateBill(@RequestBody BillGenerateRequest request);
}
