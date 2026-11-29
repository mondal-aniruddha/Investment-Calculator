package com.infinance.beginner.dto;

import com.infinance.beginner.engine.BeginnerCalculatorEngine;
import java.math.BigDecimal;
import java.util.List;

public record CreditCardPayoffResponse(
        BigDecimal totalBalance,
        BeginnerCalculatorEngine.StrategyOutcome minimumDueTrap,
        BeginnerCalculatorEngine.StrategyOutcome avalanche,
        BeginnerCalculatorEngine.StrategyOutcome snowball,
        BigDecimal interestSavedAvalancheVsMinimum,
        int monthsSavedAvalancheVsMinimum,
        String recommendedStrategy,
        String summary,
        List<String> tips,
        String disclaimer
) {
    public static CreditCardPayoffResponse from(BeginnerCalculatorEngine.CreditCardPayoffResult r, String disclaimer) {
        return new CreditCardPayoffResponse(
                r.totalBalance(), r.minimumDueTrap(), r.avalanche(), r.snowball(),
                r.interestSavedAvalancheVsMinimum(), r.monthsSavedAvalancheVsMinimum(),
                r.recommendedStrategy(), r.summary(), r.tips(), disclaimer
        );
    }
}
