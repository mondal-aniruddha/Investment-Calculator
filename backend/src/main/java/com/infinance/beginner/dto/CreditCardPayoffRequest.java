package com.infinance.beginner.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

public record CreditCardPayoffRequest(
        @NotEmpty @Valid List<CardItem> cards,
        @NotNull @DecimalMin("0.00") BigDecimal fixedMonthlyPayment
) {
    public record CardItem(
            String name,
            @NotNull @DecimalMin("0.00") BigDecimal balance,
            @NotNull @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal annualInterestRatePercent,
            @DecimalMin("1.00") @DecimalMax("100.00") BigDecimal minimumDuePercent
    ) {}
}
