package com.infinance.beginner.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record HomeLoanTaxRequest(
        @NotNull @DecimalMin("0.00") BigDecimal annualInterestPaid,
        @NotNull @DecimalMin("0.00") BigDecimal annualPrincipalRepaid,
        @NotNull @DecimalMin("0.00") BigDecimal other80CDeductions,
        boolean selfOccupied,
        @NotNull @DecimalMin("0.00") @DecimalMax("30.00") BigDecimal marginalTaxRatePercent
) {}
