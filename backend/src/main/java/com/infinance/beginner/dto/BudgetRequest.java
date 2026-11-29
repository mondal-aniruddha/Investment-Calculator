package com.infinance.beginner.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record BudgetRequest(
        @NotNull @DecimalMin("0.00") BigDecimal monthlyIncome,
        @NotNull @DecimalMin("0.00") BigDecimal essentialExpenses,
        @NotNull @DecimalMin("0.00") BigDecimal discretionaryExpenses,
        @NotNull @DecimalMin("0.00") BigDecimal savingsAndInvestments
) {}
