package com.infinance.tax.service;

import com.infinance.common.dto.BaseAssumptionsDto;
import com.infinance.common.dto.MoneyAmount;
import com.infinance.common.exception.InvalidFinancialInputException;
import com.infinance.configengine.service.AssumptionService;
import com.infinance.tax.dto.RegimeTaxSummaryDto;
import com.infinance.tax.dto.TaxCalculationRequestDto;
import com.infinance.tax.dto.TaxCalculationResponseDto;
import com.infinance.tax.dto.TaxSlabDto;
import com.infinance.tax.engine.IncomeTaxEngine;
import com.infinance.tax.entity.TaxSlabEntity;
import com.infinance.tax.repository.TaxSlabRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class TaxService {

    private final TaxSlabRepository slabRepository;
    private final AssumptionService assumptionService;

    public TaxService(TaxSlabRepository slabRepository, AssumptionService assumptionService) {
        this.slabRepository = slabRepository;
        this.assumptionService = assumptionService;
    }

    public TaxCalculationResponseDto calculateTax(TaxCalculationRequestDto request) {
        String effectiveFy = (request.getFinancialYear() != null && !request.getFinancialYear().isBlank())
                ? request.getFinancialYear()
                : assumptionService.getProperties().getCurrentFinancialYear();

        String ageCategory = request.getAgeCategory() != null
                ? request.getAgeCategory()
                : "NORMAL_BELOW_60";

        List<TaxSlabDto> newSlabs = loadSlabs(effectiveFy, "NEW", "ALL");
        List<TaxSlabDto> oldSlabs = loadSlabs(effectiveFy, "OLD", ageCategory);

        var taxYearConfig = assumptionService.getProperties().getTax().get(effectiveFy);
        BigDecimal newStdDed = (taxYearConfig != null && taxYearConfig.getNewRegime() != null
                && taxYearConfig.getNewRegime().getStandardDeduction() != null)
                ? taxYearConfig.getNewRegime().getStandardDeduction()
                : IncomeTaxEngine.STD_DEDUCTION_NEW_REGIME;
        BigDecimal oldStdDed = (taxYearConfig != null && taxYearConfig.getOldRegime() != null
                && taxYearConfig.getOldRegime().getStandardDeduction() != null)
                ? taxYearConfig.getOldRegime().getStandardDeduction()
                : IncomeTaxEngine.STD_DEDUCTION_OLD_REGIME;
        BigDecimal newRebateLimit = (taxYearConfig != null && taxYearConfig.getNewRegime() != null
                && taxYearConfig.getNewRegime().getRebate87aMaxIncome() != null)
                ? taxYearConfig.getNewRegime().getRebate87aMaxIncome()
                : ("2024-2025".equals(effectiveFy) || "2025-2026".equals(effectiveFy)
                        ? new BigDecimal("700000.00")
                        : IncomeTaxEngine.REBATE_87A_LIMIT_NEW);
        BigDecimal newRebateMax = (taxYearConfig != null && taxYearConfig.getNewRegime() != null
                && taxYearConfig.getNewRegime().getRebate87aMaxAmount() != null)
                ? taxYearConfig.getNewRegime().getRebate87aMaxAmount()
                : ("2024-2025".equals(effectiveFy) || "2025-2026".equals(effectiveFy)
                        ? new BigDecimal("25000.00")
                        : IncomeTaxEngine.REBATE_87A_MAX_NEW);

        IncomeTaxEngine.TaxComputationInput input = new IncomeTaxEngine.TaxComputationInput(
                request.getGrossSalary(),
                request.getIncomeFromOtherSources() != null ? request.getIncomeFromOtherSources() : BigDecimal.ZERO,
                request.getIncomeFromHouseProperty() != null ? request.getIncomeFromHouseProperty() : BigDecimal.ZERO,
                request.getSection80C() != null ? request.getSection80C() : BigDecimal.ZERO,
                request.getSection80DMedicalInsurance() != null ? request.getSection80DMedicalInsurance() : BigDecimal.ZERO,
                request.getSection80CCD1BNps() != null ? request.getSection80CCD1BNps() : BigDecimal.ZERO,
                request.getHraExemption() != null ? request.getHraExemption() : BigDecimal.ZERO,
                request.getHomeLoanInterestSection24b() != null ? request.getHomeLoanInterestSection24b() : BigDecimal.ZERO,
                request.getOtherDeductionsChapterVIA() != null ? request.getOtherDeductionsChapterVIA() : BigDecimal.ZERO,
                ageCategory,
                newSlabs,
                oldSlabs,
                newStdDed,
                oldStdDed,
                newRebateLimit,
                newRebateMax
        );

        RegimeTaxSummaryDto newSummary = IncomeTaxEngine.calculateNewRegime(input);
        RegimeTaxSummaryDto oldSummary = IncomeTaxEngine.calculateOldRegime(input);

        String recommended;
        BigDecimal diff;
        String summaryMsg;

        int compare = newSummary.getTotalTaxPayable().compareTo(oldSummary.getTotalTaxPayable());
        if (compare < 0) {
            recommended = "NEW";
            diff = oldSummary.getTotalTaxPayable().subtract(newSummary.getTotalTaxPayable());
            summaryMsg = "The New Tax Regime is more beneficial. You save " +
                    MoneyAmount.of(diff).formattedInr() + " in taxes compared to the Old Regime.";
        } else if (compare > 0) {
            recommended = "OLD";
            diff = newSummary.getTotalTaxPayable().subtract(oldSummary.getTotalTaxPayable());
            summaryMsg = "The Old Tax Regime is more beneficial due to your itemized deductions. You save " +
                    MoneyAmount.of(diff).formattedInr() + " in taxes compared to the New Regime.";
        } else {
            recommended = "EITHER";
            diff = BigDecimal.ZERO;
            summaryMsg = "Both regimes result in the exact same tax liability.";
        }

        Map<String, Object> moduleExtras = new HashMap<>();
        moduleExtras.put("newRegimeStandardDeduction", newStdDed);
        moduleExtras.put("oldRegimeStandardDeduction", oldStdDed);
        moduleExtras.put("section87aRebateThresholdNew", newRebateLimit);

        BaseAssumptionsDto assumptions = assumptionService.buildBaseAssumptions(effectiveFy, moduleExtras);

        return TaxCalculationResponseDto.builder()
                .financialYear(effectiveFy)
                .assessmentYear(deriveAssessmentYear(effectiveFy))
                .newRegime(newSummary)
                .oldRegime(oldSummary)
                .recommendedRegime(recommended)
                .taxDifference(diff)
                .taxDifferenceFormatted(MoneyAmount.of(diff))
                .summaryMessage(summaryMsg)
                .taxTipsAndExplainer(IncomeTaxEngine.getTaxTips())
                .assumptions(assumptions)
                .build();
    }

    public Map<String, List<TaxSlabDto>> getTaxSlabs(String financialYear) {
        String effectiveFy = (financialYear != null && !financialYear.isBlank())
                ? financialYear
                : assumptionService.getProperties().getCurrentFinancialYear();

        Map<String, List<TaxSlabDto>> result = new HashMap<>();
        result.put("newRegime", loadSlabs(effectiveFy, "NEW", "ALL"));
        result.put("oldRegime", loadSlabs(effectiveFy, "OLD", "NORMAL_BELOW_60"));
        return result;
    }

    /**
     * Derives the Assessment Year string from a Financial Year string.
     * Example: "2026-2027" → "2027-2028"
     */
    static String deriveAssessmentYear(String financialYear) {
        if (financialYear == null || !financialYear.contains("-")) {
            return financialYear;
        }
        String[] parts = financialYear.split("-");
        if (parts.length != 2) {
            return financialYear;
        }
        try {
            int start = Integer.parseInt(parts[0]);
            int end = Integer.parseInt(parts[1]);
            return (start + 1) + "-" + (end + 1);
        } catch (NumberFormatException e) {
            return financialYear;
        }
    }

    /**
     * Loads slabs from the database for a given financial year, regime, and age category.
     * Falls back to engine defaults only for the current FY; throws for unknown FY.
     *
     * @throws InvalidFinancialInputException if the FY is not found in the database and
     *         is not the current financial year (unknown year — not silently ignored)
     */
    private List<TaxSlabDto> loadSlabs(String financialYear, String regime, String ageCategory) {
        // For OLD regime, try age-specific slabs first; fallback to 'ALL' (for NEW regime rows)
        List<TaxSlabEntity> entities;
        if ("OLD".equalsIgnoreCase(regime)) {
            entities = slabRepository.findByFinancialYearAndRegimeAndAgeCategoryOrderBySlabOrderAsc(
                    financialYear, regime, ageCategory);
            if (entities.isEmpty()) {
                // Try NORMAL_BELOW_60 as fallback for OLD (should not happen after V10)
                entities = slabRepository.findByFinancialYearAndRegimeAndAgeCategoryOrderBySlabOrderAsc(
                        financialYear, regime, "NORMAL_BELOW_60");
            }
        } else {
            // NEW regime uses 'ALL'
            entities = slabRepository.findByFinancialYearAndRegimeAndAgeCategoryOrderBySlabOrderAsc(
                    financialYear, regime, "ALL");
            if (entities.isEmpty()) {
                // Try without age filter (backward compat for data before V10)
                entities = slabRepository.findByFinancialYearAndRegimeOrderBySlabOrderAsc(financialYear, regime);
            }
        }

        if (entities.isEmpty()) {
            String currentFy = assumptionService.getProperties().getCurrentFinancialYear();
            if (financialYear.equals(currentFy)) {
                // Current FY not in DB yet — use engine defaults
                return regime.equalsIgnoreCase("NEW")
                        ? IncomeTaxEngine.getDefaultNewRegimeSlabs()
                        : IncomeTaxEngine.getDefaultOldRegimeSlabs(ageCategory);
            }
            // Unknown/unsupported FY — return a validation error; do NOT silently fall back
            throw new InvalidFinancialInputException(
                    "Tax slab data not found for financial year: " + financialYear +
                    ". Supported years: 2024-2025, 2025-2026, 2026-2027.");
        }

        List<TaxSlabDto> list = new ArrayList<>();
        for (TaxSlabEntity e : entities) {
            String display;
            if (e.getIncomeTo() == null) {
                display = "Above ₹" + e.getIncomeFrom().divide(new BigDecimal("100000")).toPlainString() + " Lakh";
            } else {
                display = "₹" + e.getIncomeFrom().divide(new BigDecimal("100000")).toPlainString() + " Lakh - ₹" +
                        e.getIncomeTo().divide(new BigDecimal("100000")).toPlainString() + " Lakh";
            }
            list.add(new TaxSlabDto(e.getSlabOrder(), e.getIncomeFrom(), e.getIncomeTo(), e.getTaxRatePercent(), display));
        }
        return list;
    }
}
