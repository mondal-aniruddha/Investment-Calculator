package com.infinance.beginner.dto;

import com.infinance.beginner.engine.BeginnerCalculatorEngine;
import java.math.BigDecimal;
import java.util.List;

public record BudgetResponse(
        BigDecimal needsPercent,
        BigDecimal wantsPercent,
        BigDecimal savingsPercent,
        BigDecimal recommendedNeeds,
        BigDecimal recommendedWants,
        BigDecimal recommendedSavings,
        BigDecimal unallocatedOrDeficit,
        String status,
        String summary,
        List<String> tips,
        String disclaimer
) {
    public static BudgetResponse from(BeginnerCalculatorEngine.BudgetResult r, String disclaimer) {
        return new BudgetResponse(
                r.needsPercent(), r.wantsPercent(), r.savingsPercent(),
                r.recommendedNeeds(), r.recommendedWants(), r.recommendedSavings(),
                r.unallocatedOrDeficit(), r.status(), r.summary(), r.tips(), disclaimer
        );
    }
}
