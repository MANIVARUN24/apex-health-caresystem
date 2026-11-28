package com.apexcare.appointment.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class BillResponseDTO {

    private Long id;
    private String billNumber;
    private Long patientId;
    private String patientName;
    private Long appointmentId;
    private BigDecimal totalAmount;
    private String status;
}
