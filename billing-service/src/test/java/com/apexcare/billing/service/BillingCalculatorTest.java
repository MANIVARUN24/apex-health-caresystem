package com.apexcare.billing.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class BillingCalculatorTest {

    @Test
    @DisplayName("Zero discount calculation")
    void testZeroDiscount() {
        BigDecimal fee = new BigDecimal("500.00");
        BigDecimal med = new BigDecimal("150.00");
        BigDecimal lab = new BigDecimal("200.00");
        BigDecimal discount = BigDecimal.ZERO;
        BigDecimal tax = new BigDecimal("5.00");

        BillingCalculator.CalculationResult result = BillingCalculator.calculate(fee, med, lab, discount, tax);

        assertNotNull(result);
        assertEquals(0, new BigDecimal("850.00").compareTo(result.getSubtotal()));
        assertEquals(0, BigDecimal.ZERO.compareTo(result.getDiscountAmount()));
        assertEquals(0, new BigDecimal("850.00").compareTo(result.getTaxableAmount()));
        assertEquals(0, new BigDecimal("42.50").compareTo(result.getTaxAmount()));
        assertEquals(0, new BigDecimal("892.50").compareTo(result.getTotalAmount()));
    }

    @Test
    @DisplayName("100% discount calculation")
    void testHundredPercentDiscount() {
        BigDecimal fee = new BigDecimal("1000.00");
        BigDecimal med = new BigDecimal("500.00");
        BigDecimal lab = new BigDecimal("250.00");
        BigDecimal discount = new BigDecimal("100.00");
        BigDecimal tax = new BigDecimal("10.00");

        BillingCalculator.CalculationResult result = BillingCalculator.calculate(fee, med, lab, discount, tax);

        assertNotNull(result);
        assertEquals(0, new BigDecimal("1750.00").compareTo(result.getSubtotal()));
        assertEquals(0, new BigDecimal("1750.00").compareTo(result.getDiscountAmount()));
        assertEquals(0, BigDecimal.ZERO.compareTo(result.getTaxableAmount()));
        assertEquals(0, BigDecimal.ZERO.compareTo(result.getTaxAmount()));
        assertEquals(0, BigDecimal.ZERO.compareTo(result.getTotalAmount()));
    }

    @Test
    @DisplayName("Zero tax percentage calculation")
    void testZeroTax() {
        BigDecimal fee = new BigDecimal("400.00");
        BigDecimal med = new BigDecimal("100.00");
        BigDecimal lab = BigDecimal.ZERO;
        BigDecimal discount = new BigDecimal("10.00");
        BigDecimal tax = BigDecimal.ZERO;

        BillingCalculator.CalculationResult result = BillingCalculator.calculate(fee, med, lab, discount, tax);

        assertNotNull(result);
        assertEquals(0, new BigDecimal("500.00").compareTo(result.getSubtotal()));
        assertEquals(0, new BigDecimal("50.00").compareTo(result.getDiscountAmount()));
        assertEquals(0, new BigDecimal("450.00").compareTo(result.getTaxableAmount()));
        assertEquals(0, BigDecimal.ZERO.compareTo(result.getTaxAmount()));
        assertEquals(0, new BigDecimal("450.00").compareTo(result.getTotalAmount()));
    }

    @Test
    @DisplayName("Half-Up Rounding edge case: 0.005 rounds up to 0.01")
    void testHalfUpRounding() {
        // subtotal = 1.00, discount = 0.5% -> 0.005 -> 0.01
        BigDecimal fee = new BigDecimal("1.00");
        BigDecimal med = BigDecimal.ZERO;
        BigDecimal lab = BigDecimal.ZERO;
        BigDecimal discount = new BigDecimal("0.50");
        BigDecimal tax = BigDecimal.ZERO;

        BillingCalculator.CalculationResult result = BillingCalculator.calculate(fee, med, lab, discount, tax);

        assertNotNull(result);
        assertEquals(0, new BigDecimal("1.00").compareTo(result.getSubtotal()));
        assertEquals(0, new BigDecimal("0.01").compareTo(result.getDiscountAmount()));
        assertEquals(0, new BigDecimal("0.99").compareTo(result.getTaxableAmount()));
        assertEquals(0, new BigDecimal("0.99").compareTo(result.getTotalAmount()));
    }

    @Test
    @DisplayName("Complex calculation with default tax fallback and null inputs")
    void testNullInputsAndDefaultTax() {
        BillingCalculator.CalculationResult result = BillingCalculator.calculate(null, null, null, null, null);

        assertNotNull(result);
        assertEquals(0, BigDecimal.ZERO.compareTo(result.getSubtotal()));
        assertEquals(0, BigDecimal.ZERO.compareTo(result.getDiscountAmount()));
        assertEquals(0, BigDecimal.ZERO.compareTo(result.getTaxableAmount()));
        assertEquals(0, BigDecimal.ZERO.compareTo(result.getTaxAmount()));
        assertEquals(0, BigDecimal.ZERO.compareTo(result.getTotalAmount()));
        assertEquals(0, new BigDecimal("5.00").compareTo(result.getTaxPercent()));
    }
}
