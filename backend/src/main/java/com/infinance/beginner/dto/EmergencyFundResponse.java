package com.infinance.beginner.dto;

import com.infinance.beginner.engine.BeginnerCalculatorEngine;
import java.math.BigDecimal;
import java.util.List;

public record EmergencyFundResponse(
        int recommendedMonths,
        BigDecimal targetAmount,
        BigDecimal currentSavings,
        BigDecimal shortfallOrSurplus,
        int monthsToTarget,
        BigDecimal readinessPercent,
        String summary,
        List<String> tips,
        String disclaimer
) {
    public static EmergencyFundResponse from(BeginnerCalculatorEngine.EmergencyFundResult r, String disclaimer) {
        return new EmergencyFundResponse(
                r.recommendedMonths(), r.targetAmount(), r.currentSavings(), r.shortfallOrSurplus(),
                r.monthsToTarget(), r.readinessPercent(), r.summary(), r.tips(), disclaimer
        );
    }
}
