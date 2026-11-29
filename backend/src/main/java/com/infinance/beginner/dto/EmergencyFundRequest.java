package com.infinance.beginner.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record EmergencyFundRequest(
        @NotNull @DecimalMin("0.00") BigDecimal monthlyEssentialExpenses,
        @NotNull @DecimalMin("0.00") BigDecimal currentEmergencySavings,
        @NotNull @DecimalMin("0.00") BigDecimal monthlySavingsCapacity,
        @Min(0) @Max(20) int dependentsCount,
        String incomeStability
) {}
