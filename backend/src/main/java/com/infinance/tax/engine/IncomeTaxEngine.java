package com.infinance.tax.engine;

import com.infinance.common.dto.MoneyAmount;
import com.infinance.tax.dto.RegimeTaxSummaryDto;
import com.infinance.tax.dto.SlabBreakdownItemDto;
import com.infinance.tax.dto.TaxSlabDto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure, stateless calculation engine for Indian Income Tax under Old and New Regimes.
 *
 * <p>Key Rules &amp; Mathematical Formulas:</p>
 * <ul>
 *   <li><b>Gross Total Income (GTI):</b> Salary + House Property + Other Sources</li>
 *   <li><b>Taxable Income:</b> max(0, GTI - Standard Deduction - Eligible Deductions)</li>
 *   <li><b>Marginal Tax:</b> Evaluated bracket-by-bracket across progressive slabs</li>
 *   <li><b>Section 87A Rebate (FY 2026-27):</b>
 *     <ul>
 *       <li>New Regime: 100% tax rebate up to ₹60,000 if taxable income &le; ₹12,00,000.
 *           Marginal relief applies if income marginally exceeds ₹12 Lakhs.</li>
 *       <li>Old Regime: 100% tax rebate up to ₹12,500 if taxable income &le; ₹5,00,000.</li>
 *     </ul>
 *   </li>
 *   <li><b>Health &amp; Education Cess:</b> 4% applied to (Tax after rebate + Surcharge).</li>
 *   <li><b>Source:</b> Income-tax Act, 2025 (AY 2027-28); incometax.gov.in; PIB Budget 2025-26</li>
 * </ul>
 */
public final class IncomeTaxEngine {

    private static final BigDecimal CESS_RATE = new BigDecimal("0.04");
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    // ── Caps under Indian Income Tax Act (Old Regime) ─────────────────────────
    public static final BigDecimal CAP_SECTION_80C = new BigDecimal("150000.00");
    public static final BigDecimal CAP_SECTION_80CCD_1B = new BigDecimal("50000.00");
    public static final BigDecimal CAP_SECTION_24B_SELF_OCCUPIED = new BigDecimal("200000.00");
    // 80D caps vary by age; see cap80D() helper
    public static final BigDecimal CAP_SECTION_80D_NORMAL = new BigDecimal("25000.00");
    public static final BigDecimal CAP_SECTION_80D_SENIOR = new BigDecimal("50000.00");

    // ── Standard Deductions ───────────────────────────────────────────────────
    /** FY 2026-27 New Regime standard deduction (salaried). */
    public static final BigDecimal STD_DEDUCTION_NEW_REGIME = new BigDecimal("75000.00");
    /** Old Regime standard deduction (salaried). */
    public static final BigDecimal STD_DEDUCTION_OLD_REGIME = new BigDecimal("50000.00");

    // ── Section 87A Thresholds — FY 2026-27 ──────────────────────────────────
    /** New regime: rebate applies when taxable income ≤ ₹12,00,000. */
    public static final BigDecimal REBATE_87A_LIMIT_NEW = new BigDecimal("1200000.00");
    /** New regime: maximum rebate amount ₹60,000. */
    public static final BigDecimal REBATE_87A_MAX_NEW = new BigDecimal("60000.00");
    /** Old regime: rebate applies when taxable income ≤ ₹5,00,000. */
    public static final BigDecimal REBATE_87A_LIMIT_OLD = new BigDecimal("500000.00");
    /** Old regime: maximum rebate amount ₹12,500. */
    public static final BigDecimal REBATE_87A_MAX_OLD = new BigDecimal("12500.00");

    private IncomeTaxEngine() {
    }

    public record TaxComputationInput(
            BigDecimal grossSalary,
            BigDecimal incomeOtherSources,
            BigDecimal incomeHouseProperty,
            BigDecimal section80C,
            BigDecimal section80D,
            BigDecimal section80CCD1B,
            BigDecimal hraExemption,
            BigDecimal homeLoanInterest24b,
            BigDecimal otherDeductions,
            String ageCategory,
            List<TaxSlabDto> customNewSlabs,
            List<TaxSlabDto> customOldSlabs,
            BigDecimal customNewStdDeduction,
            BigDecimal customOldStdDeduction,
            BigDecimal customNewRebateLimit,
            BigDecimal customNewRebateMax
    ) {
        public TaxComputationInput(
                BigDecimal grossSalary,
                BigDecimal incomeOtherSources,
                BigDecimal incomeHouseProperty,
                BigDecimal section80C,
                BigDecimal section80D,
                BigDecimal section80CCD1B,
                BigDecimal hraExemption,
                BigDecimal homeLoanInterest24b,
                BigDecimal otherDeductions,
                String ageCategory,
                List<TaxSlabDto> customNewSlabs,
                List<TaxSlabDto> customOldSlabs,
                BigDecimal customNewStdDeduction,
                BigDecimal customOldStdDeduction
        ) {
            this(grossSalary, incomeOtherSources, incomeHouseProperty, section80C, section80D,
                    section80CCD1B, hraExemption, homeLoanInterest24b, otherDeductions, ageCategory,
                    customNewSlabs, customOldSlabs, customNewStdDeduction, customOldStdDeduction,
                    null, null);
        }
    }

    /**
     * Calculates tax under New Regime (Section 115BAC).
     */
    public static RegimeTaxSummaryDto calculateNewRegime(TaxComputationInput input) {
        BigDecimal grossTotalIncome = input.grossSalary()
                .add(input.incomeOtherSources())
                .add(input.incomeHouseProperty());

        BigDecimal stdDeduction = (input.customNewStdDeduction() != null)
                ? input.customNewStdDeduction()
                : STD_DEDUCTION_NEW_REGIME;

        // Standard deduction applies only up to gross salary
        BigDecimal effectiveStdDeduction = input.grossSalary().min(stdDeduction);

        // Under New Regime, Chapter VI-A deductions are not allowable for individuals
        BigDecimal totalDeductions = effectiveStdDeduction;
        BigDecimal taxableIncome = grossTotalIncome.subtract(totalDeductions).max(BigDecimal.ZERO);

        List<TaxSlabDto> slabs = (input.customNewSlabs() != null && !input.customNewSlabs().isEmpty())
                ? input.customNewSlabs()
                : getDefaultNewRegimeSlabs();

        SlabCalculationResult slabResult = calculateSlabTax(taxableIncome, slabs);

        // Section 87A Rebate & Marginal Relief
        BigDecimal rebateLimitNew = (input.customNewRebateLimit() != null)
                ? input.customNewRebateLimit()
                : REBATE_87A_LIMIT_NEW;
        BigDecimal rebateMaxNew = (input.customNewRebateMax() != null)
                ? input.customNewRebateMax()
                : REBATE_87A_MAX_NEW;

        BigDecimal taxBeforeRebate = slabResult.totalTax();
        BigDecimal rebate87A = BigDecimal.ZERO;
        BigDecimal taxAfterRebate = taxBeforeRebate;

        if (taxableIncome.compareTo(rebateLimitNew) <= 0) {
            rebate87A = taxBeforeRebate.min(rebateMaxNew);
            taxAfterRebate = taxBeforeRebate.subtract(rebate87A).max(BigDecimal.ZERO);
        } else {
            // Marginal relief for New Regime:
            // Tax payable cannot exceed (Taxable Income - rebateLimitNew)
            BigDecimal excessIncome = taxableIncome.subtract(rebateLimitNew);
            if (taxBeforeRebate.compareTo(excessIncome) > 0) {
                BigDecimal relief = taxBeforeRebate.subtract(excessIncome);
                taxAfterRebate = excessIncome;
                rebate87A = relief;
            }
        }

        BigDecimal surcharge = calculateSurcharge(taxableIncome, taxAfterRebate, true);
        BigDecimal cess = taxAfterRebate.add(surcharge).multiply(CESS_RATE).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalTax = taxAfterRebate.add(surcharge).add(cess).setScale(2, RoundingMode.HALF_UP);

        BigDecimal effectiveRate = (grossTotalIncome.compareTo(BigDecimal.ZERO) > 0)
                ? totalTax.divide(grossTotalIncome, 4, RoundingMode.HALF_UP).multiply(HUNDRED).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        return RegimeTaxSummaryDto.builder()
                .regimeName("NEW")
                .grossTotalIncome(grossTotalIncome)
                .standardDeduction(effectiveStdDeduction)
                .totalDeductions(totalDeductions)
                .netTaxableIncome(taxableIncome)
                .slabBreakdown(slabResult.items())
                .taxBeforeRebate(taxBeforeRebate)
                .rebate87A(rebate87A)
                .taxAfterRebate(taxAfterRebate)
                .surcharge(surcharge)
                .cess(cess)
                .totalTaxPayable(totalTax)
                .effectiveTaxRatePercent(effectiveRate)
                .grossIncomeFormatted(MoneyAmount.of(grossTotalIncome))
                .standardDeductionFormatted(MoneyAmount.of(effectiveStdDeduction))
                .totalDeductionsFormatted(MoneyAmount.of(totalDeductions))
                .netTaxableIncomeFormatted(MoneyAmount.of(taxableIncome))
                .taxBeforeRebateFormatted(MoneyAmount.of(taxBeforeRebate))
                .rebate87AFormatted(MoneyAmount.of(rebate87A))
                .cessFormatted(MoneyAmount.of(cess))
                .totalTaxPayableFormatted(MoneyAmount.of(totalTax))
                .build();
    }

    /**
     * Calculates tax under Old Regime with Chapter VI-A deductions and Section 24(b).
     */
    public static RegimeTaxSummaryDto calculateOldRegime(TaxComputationInput input) {
        BigDecimal grossTotalIncome = input.grossSalary()
                .add(input.incomeOtherSources())
                .add(input.incomeHouseProperty());

        BigDecimal stdDeduction = (input.customOldStdDeduction() != null)
                ? input.customOldStdDeduction()
                : STD_DEDUCTION_OLD_REGIME;

        BigDecimal effectiveStdDeduction = input.grossSalary().min(stdDeduction);

        // Cap applicable deductions
        BigDecimal eligible80C = input.section80C().min(CAP_SECTION_80C);
        BigDecimal eligible80CCD = input.section80CCD1B().min(CAP_SECTION_80CCD_1B);
        BigDecimal eligible24b = input.homeLoanInterest24b().min(CAP_SECTION_24B_SELF_OCCUPIED);
        // 80D capped by age category (FY 2026-27 rules)
        BigDecimal eligible80D = input.section80D().min(cap80D(input.ageCategory()));
        BigDecimal eligibleHra = input.hraExemption();
        BigDecimal otherDeductions = input.otherDeductions();

        BigDecimal itemizedDeductions = eligible80C
                .add(eligible80CCD)
                .add(eligible24b)
                .add(eligible80D)
                .add(eligibleHra)
                .add(otherDeductions);

        BigDecimal totalDeductions = effectiveStdDeduction.add(itemizedDeductions);
        BigDecimal taxableIncome = grossTotalIncome.subtract(totalDeductions).max(BigDecimal.ZERO);

        List<TaxSlabDto> slabs = (input.customOldSlabs() != null && !input.customOldSlabs().isEmpty())
                ? input.customOldSlabs()
                : getDefaultOldRegimeSlabs(input.ageCategory());

        SlabCalculationResult slabResult = calculateSlabTax(taxableIncome, slabs);

        BigDecimal taxBeforeRebate = slabResult.totalTax();
        BigDecimal rebate87A = BigDecimal.ZERO;
        BigDecimal taxAfterRebate = taxBeforeRebate;

        if (taxableIncome.compareTo(REBATE_87A_LIMIT_OLD) <= 0) {
            rebate87A = taxBeforeRebate.min(REBATE_87A_MAX_OLD);
            taxAfterRebate = taxBeforeRebate.subtract(rebate87A).max(BigDecimal.ZERO);
        }

        BigDecimal surcharge = calculateSurcharge(taxableIncome, taxAfterRebate, false);
        BigDecimal cess = taxAfterRebate.add(surcharge).multiply(CESS_RATE).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalTax = taxAfterRebate.add(surcharge).add(cess).setScale(2, RoundingMode.HALF_UP);

        BigDecimal effectiveRate = (grossTotalIncome.compareTo(BigDecimal.ZERO) > 0)
                ? totalTax.divide(grossTotalIncome, 4, RoundingMode.HALF_UP).multiply(HUNDRED).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        return RegimeTaxSummaryDto.builder()
                .regimeName("OLD")
                .grossTotalIncome(grossTotalIncome)
                .standardDeduction(effectiveStdDeduction)
                .totalDeductions(totalDeductions)
                .netTaxableIncome(taxableIncome)
                .slabBreakdown(slabResult.items())
                .taxBeforeRebate(taxBeforeRebate)
                .rebate87A(rebate87A)
                .taxAfterRebate(taxAfterRebate)
                .surcharge(surcharge)
                .cess(cess)
                .totalTaxPayable(totalTax)
                .effectiveTaxRatePercent(effectiveRate)
                .grossIncomeFormatted(MoneyAmount.of(grossTotalIncome))
                .standardDeductionFormatted(MoneyAmount.of(effectiveStdDeduction))
                .totalDeductionsFormatted(MoneyAmount.of(totalDeductions))
                .netTaxableIncomeFormatted(MoneyAmount.of(taxableIncome))
                .taxBeforeRebateFormatted(MoneyAmount.of(taxBeforeRebate))
                .rebate87AFormatted(MoneyAmount.of(rebate87A))
                .cessFormatted(MoneyAmount.of(cess))
                .totalTaxPayableFormatted(MoneyAmount.of(totalTax))
                .build();
    }

    /**
     * Section 80D cap by age category.
     * Below 60: ₹25,000 self+family; Senior/Super-Senior: ₹50,000 self+family.
     * (Additional parents cap handled upstream if needed.)
     */
    private static BigDecimal cap80D(String ageCategory) {
        String age = (ageCategory == null) ? "NORMAL_BELOW_60" : ageCategory.toUpperCase();
        return switch (age) {
            case "SENIOR_60_TO_80", "SUPER_SENIOR_ABOVE_80" -> CAP_SECTION_80D_SENIOR;
            default -> CAP_SECTION_80D_NORMAL;
        };
    }

    private record SlabCalculationResult(BigDecimal totalTax, List<SlabBreakdownItemDto> items) {}

    private static SlabCalculationResult calculateSlabTax(BigDecimal taxableIncome, List<TaxSlabDto> slabs) {
        BigDecimal totalTax = BigDecimal.ZERO;
        List<SlabBreakdownItemDto> breakdown = new ArrayList<>();

        for (TaxSlabDto slab : slabs) {
            BigDecimal min = slab.min();
            BigDecimal max = slab.max();
            BigDecimal rate = slab.ratePercent();

            if (taxableIncome.compareTo(min) <= 0) {
                // Taxable income doesn't reach this slab
                breakdown.add(new SlabBreakdownItemDto(
                        slab.displayRange(),
                        rate,
                        BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                        BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                        MoneyAmount.of(BigDecimal.ZERO),
                        MoneyAmount.of(BigDecimal.ZERO)
                ));
                continue;
            }

            BigDecimal taxableInThisSlab;
            if (max == null) {
                // Unlimited upper slab
                taxableInThisSlab = taxableIncome.subtract(min);
            } else {
                taxableInThisSlab = taxableIncome.min(max).subtract(min);
            }

            BigDecimal taxForSlab = taxableInThisSlab.multiply(rate)
                    .divide(HUNDRED, 2, RoundingMode.HALF_UP);

            totalTax = totalTax.add(taxForSlab);

            breakdown.add(new SlabBreakdownItemDto(
                    slab.displayRange(),
                    rate,
                    taxableInThisSlab.setScale(2, RoundingMode.HALF_UP),
                    taxForSlab.setScale(2, RoundingMode.HALF_UP),
                    MoneyAmount.of(taxableInThisSlab),
                    MoneyAmount.of(taxForSlab)
            ));
        }

        return new SlabCalculationResult(totalTax.setScale(2, RoundingMode.HALF_UP), breakdown);
    }

    /**
     * Surcharge computation with marginal relief at each threshold crossing.
     *
     * <p>New Regime (Section 115BAC): surcharge capped at 25% (no 37% tier).</p>
     * <p>Old Regime: 37% surcharge for taxable income &gt; ₹5 Crore.</p>
     *
     * <p>Surcharge marginal relief: at each threshold, (base tax + surcharge) must not exceed
     * the tax at the lower threshold + excess income above that threshold.</p>
     */
    private static BigDecimal calculateSurcharge(BigDecimal taxableIncome, BigDecimal baseTax, boolean isNewRegime) {
        BigDecimal fifty   = new BigDecimal("5000000.00");   // ₹50 lakh
        BigDecimal oneCr   = new BigDecimal("10000000.00");  // ₹1 crore
        BigDecimal twoCr   = new BigDecimal("20000000.00");  // ₹2 crore
        BigDecimal fiveCr  = new BigDecimal("50000000.00");  // ₹5 crore

        // Determine nominal surcharge rate
        BigDecimal surchargeRate;
        BigDecimal previousThreshold;

        if (!isNewRegime && taxableIncome.compareTo(fiveCr) > 0) {
            // Old regime only: 37% above ₹5 Crore
            surchargeRate = new BigDecimal("0.37");
            previousThreshold = fiveCr;
        } else if (taxableIncome.compareTo(twoCr) > 0) {
            surchargeRate = new BigDecimal("0.25");
            previousThreshold = twoCr;
        } else if (taxableIncome.compareTo(oneCr) > 0) {
            surchargeRate = new BigDecimal("0.15");
            previousThreshold = oneCr;
        } else if (taxableIncome.compareTo(fifty) > 0) {
            surchargeRate = new BigDecimal("0.10");
            previousThreshold = fifty;
        } else {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal nominalSurcharge = baseTax.multiply(surchargeRate).setScale(2, RoundingMode.HALF_UP);

        // Marginal relief: compute tax+surcharge at the lower threshold boundary
        // and ensure tax+surcharge <= lowerTax + excessIncome
        BigDecimal taxAtLowerThreshold = computeTaxAtThreshold(previousThreshold, isNewRegime);
        BigDecimal excessIncome = taxableIncome.subtract(previousThreshold);
        BigDecimal maxTaxPlusSurcharge = taxAtLowerThreshold.add(excessIncome);

        BigDecimal nominalTaxPlusSurcharge = baseTax.add(nominalSurcharge);
        if (nominalTaxPlusSurcharge.compareTo(maxTaxPlusSurcharge) > 0) {
            // Apply marginal relief: surcharge = maxTaxPlusSurcharge - baseTax
            BigDecimal relievedSurcharge = maxTaxPlusSurcharge.subtract(baseTax);
            return relievedSurcharge.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        }

        return nominalSurcharge;
    }

    /**
     * Computes the base tax at exactly the threshold income, using default slabs (no rebate).
     * Used for surcharge marginal relief calculation.
     */
    private static BigDecimal computeTaxAtThreshold(BigDecimal thresholdIncome, boolean isNewRegime) {
        List<TaxSlabDto> slabs = isNewRegime
                ? getDefaultNewRegimeSlabs()
                : getDefaultOldRegimeSlabs("NORMAL_BELOW_60");
        return calculateSlabTax(thresholdIncome, slabs).totalTax();
    }

    // ── Default Slabs — FY 2026-27 / AY 2027-28 ──────────────────────────────

    /**
     * Default New Regime slabs for FY 2026-27 (Income-tax Act, 2025, Section 115BAC).
     * Source: PIB Budget 2025-26; incometax.gov.in; verified 2026-11-29.
     */
    public static List<TaxSlabDto> getDefaultNewRegimeSlabs() {
        return List.of(
                new TaxSlabDto(1, new BigDecimal("0.00"),       new BigDecimal("400000.00"),  BigDecimal.ZERO,              "₹0 - ₹4 Lakh"),
                new TaxSlabDto(2, new BigDecimal("400000.00"),  new BigDecimal("800000.00"),  new BigDecimal("5.00"),  "₹4 Lakh - ₹8 Lakh"),
                new TaxSlabDto(3, new BigDecimal("800000.00"),  new BigDecimal("1200000.00"), new BigDecimal("10.00"), "₹8 Lakh - ₹12 Lakh"),
                new TaxSlabDto(4, new BigDecimal("1200000.00"), new BigDecimal("1600000.00"), new BigDecimal("15.00"), "₹12 Lakh - ₹16 Lakh"),
                new TaxSlabDto(5, new BigDecimal("1600000.00"), new BigDecimal("2000000.00"), new BigDecimal("20.00"), "₹16 Lakh - ₹20 Lakh"),
                new TaxSlabDto(6, new BigDecimal("2000000.00"), new BigDecimal("2400000.00"), new BigDecimal("25.00"), "₹20 Lakh - ₹24 Lakh"),
                new TaxSlabDto(7, new BigDecimal("2400000.00"), null,                         new BigDecimal("30.00"), "Above ₹24 Lakh")
        );
    }

    /**
     * FY 2024-25 New Regime slabs for use in tests or legacy comparisons.
     * These are the slabs that were in place before the Income-tax Act, 2025.
     */
    public static List<TaxSlabDto> getDefaultNewRegimeSlabsFy2425() {
        return List.of(
                new TaxSlabDto(1, new BigDecimal("0.00"),       new BigDecimal("300000.00"),  BigDecimal.ZERO,              "₹0 - ₹3 Lakh"),
                new TaxSlabDto(2, new BigDecimal("300000.00"),  new BigDecimal("700000.00"),  new BigDecimal("5.00"),  "₹3 Lakh - ₹7 Lakh"),
                new TaxSlabDto(3, new BigDecimal("700000.00"),  new BigDecimal("1000000.00"), new BigDecimal("10.00"), "₹7 Lakh - ₹10 Lakh"),
                new TaxSlabDto(4, new BigDecimal("1000000.00"), new BigDecimal("1200000.00"), new BigDecimal("15.00"), "₹10 Lakh - ₹12 Lakh"),
                new TaxSlabDto(5, new BigDecimal("1200000.00"), new BigDecimal("1500000.00"), new BigDecimal("20.00"), "₹12 Lakh - ₹15 Lakh"),
                new TaxSlabDto(6, new BigDecimal("1500000.00"), null,                         new BigDecimal("30.00"), "Above ₹15 Lakh")
        );
    }

    /**
     * Default Old Regime slabs by age category (unchanged FY 2024-25 through FY 2026-27).
     */
    public static List<TaxSlabDto> getDefaultOldRegimeSlabs(String ageCategory) {
        String age = (ageCategory == null) ? "NORMAL_BELOW_60" : ageCategory.toUpperCase();
        BigDecimal exemptionLimit = switch (age) {
            case "SUPER_SENIOR_ABOVE_80" -> new BigDecimal("500000.00");
            case "SENIOR_60_TO_80"       -> new BigDecimal("300000.00");
            default                      -> new BigDecimal("250000.00");
        };

        List<TaxSlabDto> list = new ArrayList<>();
        list.add(new TaxSlabDto(1, BigDecimal.ZERO, exemptionLimit, BigDecimal.ZERO,
                "₹0 - ₹" + exemptionLimit.divide(new BigDecimal("100000")).toPlainString() + " Lakh"));

        if (exemptionLimit.compareTo(new BigDecimal("500000.00")) < 0) {
            list.add(new TaxSlabDto(2, exemptionLimit, new BigDecimal("500000.00"), new BigDecimal("5.00"),
                    "₹" + exemptionLimit.divide(new BigDecimal("100000")).toPlainString() + " Lakh - ₹5 Lakh"));
        }

        list.add(new TaxSlabDto(3, new BigDecimal("500000.00"), new BigDecimal("1000000.00"), new BigDecimal("20.00"), "₹5 Lakh - ₹10 Lakh"));
        list.add(new TaxSlabDto(4, new BigDecimal("1000000.00"), null, new BigDecimal("30.00"), "Above ₹10 Lakh"));

        return list;
    }

    /**
     * Tax tips updated for FY 2026-27 / AY 2027-28.
     */
    public static List<String> getTaxTips() {
        return List.of(
                "Marginal vs Flat: Indian tax rates apply only to income within that particular slab, not on your entire income.",
                "New Regime Zero-Tax Rule: Under Section 87A (FY 2026-27), if your taxable income under New Regime is up to ₹12,00,000, you receive a full tax rebate of up to ₹60,000, making your tax ZERO.",
                "Standard Deduction: Salaried taxpayers get an automatic ₹75,000 standard deduction under New Regime (FY 26-27) and ₹50,000 under Old Regime without needing receipts.",
                "Breakeven Point: If your total deductions (80C + 80D + 24b + HRA) exceed ₹3.75 - ₹4.0 Lakhs, the Old Regime may yield higher savings; otherwise, the New Regime with lower slab rates is typically more beneficial.",
                "Health & Education Cess: A 4% mandatory cess is levied on the total tax calculated after rebate and surcharge."
        );
    }
}
