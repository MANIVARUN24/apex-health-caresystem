package com.apexcare.appointment.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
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
public class PrescriptionRequest {

    @NotBlank(message = "Medicine name is required")
    private String medicineName;

    @NotBlank(message = "Dosage is required (e.g. 500mg)")
    private String dosage;

    @NotBlank(message = "Frequency is required (e.g. Twice daily)")
    private String frequency;

    @NotBlank(message = "Duration is required (e.g. 5 days)")
    private String duration;

    private String instructions;

    @NotNull(message = "Medicine price is required")
    @DecimalMin(value = "0.0", message = "Price cannot be negative")
    private BigDecimal price;
}
