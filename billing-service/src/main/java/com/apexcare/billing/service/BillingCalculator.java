package com.apexcare.billing.service;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class BillingCalculator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal DEFAULT_TAX_PERCENT = BigDecimal.valueOf(5.00);

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CalculationResult {
        private BigDecimal consultationFee;
        private BigDecimal medicineCharges;
        private BigDecimal labCharges;
        private BigDecimal discountPercent;
        private BigDecimal taxPercent;
        private BigDecimal subtotal;
        private BigDecimal discountAmount;
        private BigDecimal taxableAmount;
        private BigDecimal taxAmount;
        private BigDecimal totalAmount;
    }

    public static CalculationResult calculate(
            BigDecimal consultationFee,
            BigDecimal medicineCharges,
            BigDecimal labCharges,
            BigDecimal discountPercent,
            BigDecimal taxPercent
    ) {
        BigDecimal fee = (consultationFee != null ? consultationFee : BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal med = (medicineCharges != null ? medicineCharges : BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal lab = (labCharges != null ? labCharges : BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal discPct = (discountPercent != null ? discountPercent : BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal taxPct = (taxPercent != null ? taxPercent : DEFAULT_TAX_PERCENT)
                .setScale(2, RoundingMode.HALF_UP);

        // subtotal = consultation + medicine + lab
        BigDecimal subtotal = fee.add(med).add(lab).setScale(2, RoundingMode.HALF_UP);

        // discountAmount = subtotal * discountPercent / 100
        BigDecimal discountAmount = subtotal.multiply(discPct)
                .divide(HUNDRED, 2, RoundingMode.HALF_UP);

        // taxable = subtotal - discountAmount
        BigDecimal taxable = subtotal.subtract(discountAmount).setScale(2, RoundingMode.HALF_UP);
        if (taxable.compareTo(BigDecimal.ZERO) < 0) {
            taxable = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        // taxAmount = taxable * taxPercent / 100 (default 5% GST)
        BigDecimal taxAmount = taxable.multiply(taxPct)
                .divide(HUNDRED, 2, RoundingMode.HALF_UP);

        // total = taxable + taxAmount
        BigDecimal total = taxable.add(taxAmount).setScale(2, RoundingMode.HALF_UP);

        return CalculationResult.builder()
                .consultationFee(fee)
                .medicineCharges(med)
                .labCharges(lab)
                .discountPercent(discPct)
                .taxPercent(taxPct)
                .subtotal(subtotal)
                .discountAmount(discountAmount)
                .taxableAmount(taxable)
                .taxAmount(taxAmount)
                .totalAmount(total)
                .build();
    }
}
