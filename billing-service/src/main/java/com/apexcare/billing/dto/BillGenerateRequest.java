package com.apexcare.billing.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillGenerateRequest {

    @NotNull(message = "Patient ID is required")
    private Long patientId;

    private String patientName;

    @NotNull(message = "Appointment ID is required")
    private Long appointmentId;

    @NotNull(message = "Consultation fee is required")
    @DecimalMin(value = "0.0", inclusive = true, message = "Consultation fee must be non-negative")
    private BigDecimal consultationFee;

    @DecimalMin(value = "0.0", inclusive = true, message = "Medicine charges must be non-negative")
    private BigDecimal medicineCharges;

    @DecimalMin(value = "0.0", inclusive = true, message = "Lab charges must be non-negative")
    private BigDecimal labCharges;

    @DecimalMin(value = "0.0", inclusive = true, message = "Discount percentage must be at least 0%")
    @DecimalMax(value = "100.0", inclusive = true, message = "Discount percentage cannot exceed 100%")
    private BigDecimal discountPercent;

    @DecimalMin(value = "0.0", inclusive = true, message = "Tax percentage must be at least 0%")
    @DecimalMax(value = "100.0", inclusive = true, message = "Tax percentage cannot exceed 100%")
    private BigDecimal taxPercent;
}
