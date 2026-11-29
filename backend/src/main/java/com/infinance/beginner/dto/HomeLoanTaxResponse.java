package com.infinance.beginner.dto;

import com.infinance.beginner.engine.BeginnerCalculatorEngine;
import java.math.BigDecimal;
import java.util.List;

public record HomeLoanTaxResponse(
        BigDecimal eligibleSection24bInterest,
        BigDecimal eligibleSection80cPrincipal,
        BigDecimal totalOldRegimeDeduction,
        BigDecimal oldRegimeTaxSaved,
        BigDecimal newRegimeTaxSaved,
        BigDecimal effectiveInterestCostOldRegime,
        String summary,
        List<String> tips,
        String disclaimer
) {
    public static HomeLoanTaxResponse from(BeginnerCalculatorEngine.HomeLoanTaxResult r, String disclaimer) {
        return new HomeLoanTaxResponse(
                r.eligibleSection24bInterest(), r.eligibleSection80cPrincipal(),
                r.totalOldRegimeDeduction(), r.oldRegimeTaxSaved(), r.newRegimeTaxSaved(),
                r.effectiveInterestCostOldRegime(), r.summary(), r.tips(), disclaimer
        );
    }
}
