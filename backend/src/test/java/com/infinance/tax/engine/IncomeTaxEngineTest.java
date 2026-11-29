package com.infinance.tax.engine;

import com.infinance.tax.dto.RegimeTaxSummaryDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class IncomeTaxEngineTest {

    // ──────────────────────────────────────────────────────────────────
    // Legacy tests for FY 2024-25 (custom slabs supplied explicitly)
    // These exercise the slab engine with the old constants; they remain
    // valid because the engine is parametric.
    // ──────────────────────────────────────────────────────────────────

    private static IncomeTaxEngine.TaxComputationInput fy2425NewInput(BigDecimal grossSalary) {
        return new IncomeTaxEngine.TaxComputationInput(
                grossSalary,
                BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                "NORMAL_BELOW_60",
                IncomeTaxEngine.getDefaultNewRegimeSlabsFy2425(), // explicit FY 2024-25 slabs
                null,
                new BigDecimal("75000.00"),  // FY 2024-25 new std deduction
                new BigDecimal("50000.00"),  // FY 2024-25 old std deduction
                new BigDecimal("700000.00"), // FY 2024-25 87A limit
                new BigDecimal("25000.00")   // FY 2024-25 87A max
        );
    }

    /**
     * Hand-worked Case 1 (FY 2024-25):
     * Gross = ₹7,75,000 → Taxable = ₹7,00,000
     * Slabs: 0–3L 0%; 3–7L 5% → tax = ₹20,000
     * 87A rebate (≤₹7L, max ₹25,000): covers all → total = ₹0
     */
    @Test
    @DisplayName("FY 2024-25 New Regime: ₹7.75L gross → ZERO tax via 87A rebate")
    void testNewRegimeFullRebateUnderSevenLakhs() {
        RegimeTaxSummaryDto result = IncomeTaxEngine.calculateNewRegime(fy2425NewInput(new BigDecimal("775000.00")));

        assertThat(result.getStandardDeduction()).isEqualByComparingTo(new BigDecimal("75000.00"));
        assertThat(result.getNetTaxableIncome()).isEqualByComparingTo(new BigDecimal("700000.00"));
        assertThat(result.getTaxBeforeRebate()).isEqualByComparingTo(new BigDecimal("20000.00"));
        assertThat(result.getRebate87A()).isEqualByComparingTo(new BigDecimal("20000.00"));
        assertThat(result.getTotalTaxPayable()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.getEffectiveTaxRatePercent()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    /**
     * Hand-worked Case 2 (FY 2024-25):
     * Gross = ₹15,75,000 → Taxable = ₹15,00,000
     * Tax: 0–3L 0%; 3–7L 5%=₹20k; 7–10L 10%=₹30k; 10–12L 15%=₹30k; 12–15L 20%=₹60k
     * Total = ₹1,40,000; cess 4% = ₹5,600 → total = ₹1,45,600
     */
    @Test
    @DisplayName("FY 2024-25 New Regime: ₹15.75L gross → ₹1,45,600 tax")
    void testNewRegimeFifteenLakhTaxable() {
        RegimeTaxSummaryDto result = IncomeTaxEngine.calculateNewRegime(fy2425NewInput(new BigDecimal("1575000.00")));

        assertThat(result.getNetTaxableIncome()).isEqualByComparingTo(new BigDecimal("1500000.00"));
        assertThat(result.getTaxBeforeRebate()).isEqualByComparingTo(new BigDecimal("140000.00"));
        assertThat(result.getCess()).isEqualByComparingTo(new BigDecimal("5600.00"));
        assertThat(result.getTotalTaxPayable()).isEqualByComparingTo(new BigDecimal("145600.00"));
        assertThat(result.getEffectiveTaxRatePercent()).isEqualByComparingTo(new BigDecimal("9.24"));
    }

    /**
     * Hand-worked Case 3: Old Regime with ₹2.5L total deductions
     * Gross = ₹15,50,000; deductions: std 50k + 80C 1.5L + 80D 25k + 80CCD 25k = ₹2,50,000
     * Taxable = ₹13,00,000
     * Tax: 0–2.5L 0%; 2.5–5L 5%=₹12.5k; 5–10L 20%=₹1L; 10–13L 30%=₹90k → ₹2,02,500
     * Cess 4% = ₹8,100 → total = ₹2,10,600
     */
    @Test
    @DisplayName("Old Regime with ₹2.5L total deductions → ₹2,10,600 tax")
    void testOldRegimeWithDeductions() {
        IncomeTaxEngine.TaxComputationInput input = new IncomeTaxEngine.TaxComputationInput(
                new BigDecimal("1550000.00"),
                BigDecimal.ZERO, BigDecimal.ZERO,
                new BigDecimal("150000.00"), // 80C
                new BigDecimal("25000.00"),  // 80D
                new BigDecimal("25000.00"),  // 80CCD(1B)
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                "NORMAL_BELOW_60",
                null, null,
                IncomeTaxEngine.STD_DEDUCTION_NEW_REGIME,
                IncomeTaxEngine.STD_DEDUCTION_OLD_REGIME
        );

        RegimeTaxSummaryDto result = IncomeTaxEngine.calculateOldRegime(input);

        assertThat(result.getTotalDeductions()).isEqualByComparingTo(new BigDecimal("250000.00"));
        assertThat(result.getNetTaxableIncome()).isEqualByComparingTo(new BigDecimal("1300000.00"));
        assertThat(result.getTaxBeforeRebate()).isEqualByComparingTo(new BigDecimal("202500.00"));
        assertThat(result.getCess()).isEqualByComparingTo(new BigDecimal("8100.00"));
        assertThat(result.getTotalTaxPayable()).isEqualByComparingTo(new BigDecimal("210600.00"));
    }

    @Test
    @DisplayName("Senior Citizen (60-80) gets ₹3,00,000 basic exemption under Old Regime")
    void testSeniorCitizenOldRegimeBasicExemption() {
        IncomeTaxEngine.TaxComputationInput input = new IncomeTaxEngine.TaxComputationInput(
                new BigDecimal("500000.00"),
                BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                "SENIOR_60_TO_80",
                null, null,
                IncomeTaxEngine.STD_DEDUCTION_NEW_REGIME,
                IncomeTaxEngine.STD_DEDUCTION_OLD_REGIME
        );

        RegimeTaxSummaryDto result = IncomeTaxEngine.calculateOldRegime(input);

        // Taxable = 5,00,000 - 50,000 = 4,50,000
        // Senior slab: 0–3L 0%; 3L–4.5L @ 5% = ₹7,500
        // 87A rebate covers ₹7,500 (taxable ≤ ₹5L)
        assertThat(result.getTaxBeforeRebate()).isEqualByComparingTo(new BigDecimal("7500.00"));
        assertThat(result.getRebate87A()).isEqualByComparingTo(new BigDecimal("7500.00"));
        assertThat(result.getTotalTaxPayable()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    // ──────────────────────────────────────────────────────────────────
    // FY 2026-27 / AY 2027-28 — FAILING until engine is updated
    // Source: Income-tax Act, 2025 (new regime), incometax.gov.in,
    //         PIB press release Budget 2025-26 (Feb 1 2025)
    // ──────────────────────────────────────────────────────────────────

    /**
     * FY 2026-27 New Regime:
     * Gross = ₹12,75,000; std deduction = ₹75,000 → taxable = ₹12,00,000
     * Under FY 2026-27 slabs: 0–4L 0%; 4–8L 5%=₹20k; 8–12L 10%=₹40k → ₹60,000
     * 87A rebate: taxable ≤ ₹12L, max rebate ₹60,000 → rebate = ₹60,000
     * Tax after rebate = ₹0 → total = ₹0
     * (This is the "₹12L zero-tax" guarantee under the Income-tax Act, 2025)
     */
    @Test
    @DisplayName("FY 2026-27 New Regime: ₹12.75L gross (taxable ₹12L) → ZERO tax via 87A rebate")
    void testFy2627NewRegimeTwelveLakhZeroTax() {
        IncomeTaxEngine.TaxComputationInput input = new IncomeTaxEngine.TaxComputationInput(
                new BigDecimal("1275000.00"),
                BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                "NORMAL_BELOW_60",
                null, null, // use engine defaults (FY 2026-27 after fix)
                IncomeTaxEngine.STD_DEDUCTION_NEW_REGIME,
                IncomeTaxEngine.STD_DEDUCTION_OLD_REGIME
        );

        RegimeTaxSummaryDto result = IncomeTaxEngine.calculateNewRegime(input);

        assertThat(result.getNetTaxableIncome()).isEqualByComparingTo(new BigDecimal("1200000.00"));
        // FY 2026-27 slabs: 0–4L 0%, 4–8L 5%=20k, 8–12L 10%=40k → 60,000
        assertThat(result.getTaxBeforeRebate()).isEqualByComparingTo(new BigDecimal("60000.00"));
        // Rebate: taxable <= 12L, rebate = min(60000, 60000) = 60000
        assertThat(result.getRebate87A()).isEqualByComparingTo(new BigDecimal("60000.00"));
        assertThat(result.getTotalTaxPayable()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    /**
     * FY 2026-27 New Regime marginal relief:
     * Gross = ₹12,85,000; std deduction = ₹75,000 → taxable = ₹12,10,000
     * Slabs: 0–4L 0%; 4–8L 5%=₹20k; 8–12L 10%=₹40k; 12–12.1L 15%=₹1,500 → ₹61,500
     * Taxable > ₹12L → no rebate. But marginal relief applies:
     *   excess over ₹12L = ₹10,000; tax (₹61,500) > excess (₹10,000)
     *   relief = ₹61,500 - ₹10,000 = ₹51,500; taxAfterRebate = ₹10,000
     * Cess 4% of ₹10,000 = ₹400 → total = ₹10,400
     */
    @Test
    @DisplayName("FY 2026-27 New Regime: ₹12.85L gross → marginal relief, total ₹10,400 tax")
    void testFy2627NewRegimeMarginalRelief() {
        IncomeTaxEngine.TaxComputationInput input = new IncomeTaxEngine.TaxComputationInput(
                new BigDecimal("1285000.00"),
                BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                "NORMAL_BELOW_60",
                null, null,
                IncomeTaxEngine.STD_DEDUCTION_NEW_REGIME,
                IncomeTaxEngine.STD_DEDUCTION_OLD_REGIME
        );

        RegimeTaxSummaryDto result = IncomeTaxEngine.calculateNewRegime(input);

        assertThat(result.getNetTaxableIncome()).isEqualByComparingTo(new BigDecimal("1210000.00"));
        assertThat(result.getTaxBeforeRebate()).isEqualByComparingTo(new BigDecimal("61500.00"));
        // Marginal relief: taxAfterRebate = excess = 1210000 - 1200000 = 10000
        assertThat(result.getTaxAfterRebate()).isEqualByComparingTo(new BigDecimal("10000.00"));
        assertThat(result.getCess()).isEqualByComparingTo(new BigDecimal("400.00"));
        assertThat(result.getTotalTaxPayable()).isEqualByComparingTo(new BigDecimal("10400.00"));
    }

    /**
     * FY 2026-27 New Regime:
     * Gross = ₹25,75,000; std deduction = ₹75,000 → taxable = ₹25,00,000
     * Slabs: 0–4L 0%; 4–8L 5%=₹20k; 8–12L 10%=₹40k; 12–16L 15%=₹60k;
     *        16–20L 20%=₹80k; 20–24L 25%=₹1L; 24–25L 30%=₹30k → ₹3,30,000
     * No rebate (taxable > ₹12L), no surcharge (≤ ₹50L)
     * Cess 4% = ₹13,200 → total = ₹3,43,200
     */
    @Test
    @DisplayName("FY 2026-27 New Regime: ₹25.75L gross → ₹3,43,200 tax")
    void testFy2627NewRegimeTwentyFiveLakh() {
        IncomeTaxEngine.TaxComputationInput input = new IncomeTaxEngine.TaxComputationInput(
                new BigDecimal("2575000.00"),
                BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                "NORMAL_BELOW_60",
                null, null,
                IncomeTaxEngine.STD_DEDUCTION_NEW_REGIME,
                IncomeTaxEngine.STD_DEDUCTION_OLD_REGIME
        );

        RegimeTaxSummaryDto result = IncomeTaxEngine.calculateNewRegime(input);

        assertThat(result.getNetTaxableIncome()).isEqualByComparingTo(new BigDecimal("2500000.00"));
        assertThat(result.getTaxBeforeRebate()).isEqualByComparingTo(new BigDecimal("330000.00"));
        assertThat(result.getSurcharge()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.getCess()).isEqualByComparingTo(new BigDecimal("13200.00"));
        assertThat(result.getTotalTaxPayable()).isEqualByComparingTo(new BigDecimal("343200.00"));
    }

    /**
     * Old Regime surcharge >₹5 Crore = 37% (not 25%).
     * Gross = ₹6,00,00,000 (₹6 Cr); std deduction ₹50,000 → taxable = ₹5,99,50,000
     * Old slabs: 0–2.5L 0%; 2.5–5L 5%=₹12.5k; 5–10L 20%=₹1L; above 10L 30% on (5,99,50,000-10L)
     *   = 30% * 5,89,50,000 = ₹1,76,85,000
     * Tax before rebate = ₹1,77,97,500
     * Surcharge at >₹5Cr: 37% of ₹1,77,97,500 = ₹65,85,075
     * Cess 4% of (₹1,77,97,500 + ₹65,85,075) = ₹9,73,323
     * Total = ₹2,53,55,898 (approximate; test checks surcharge rate = 37%)
     */
    @Test
    @DisplayName("Old Regime >₹5Cr: surcharge is 37% (not 25%)")
    void testOldRegimeSurchargeAboveFiveCrore() {
        IncomeTaxEngine.TaxComputationInput input = new IncomeTaxEngine.TaxComputationInput(
                new BigDecimal("60000000.00"), // ₹6 Cr
                BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                "NORMAL_BELOW_60",
                null, null,
                IncomeTaxEngine.STD_DEDUCTION_NEW_REGIME,
                IncomeTaxEngine.STD_DEDUCTION_OLD_REGIME
        );

        RegimeTaxSummaryDto result = IncomeTaxEngine.calculateOldRegime(input);

        // Taxable = 60,000,000 - 50,000 = 59,950,000
        // Slabs: 0–2.5L 0%; 2.5–5L 5%=12,500; 5L–10L 20%=1,00,000; above 10L 30% * 5,89,50,000 = 1,76,85,000
        // taxBeforeRebate = 12,500 + 1,00,000 + 1,76,85,000 = 1,77,97,500
        assertThat(result.getTaxBeforeRebate()).isEqualByComparingTo(new BigDecimal("17797500.00"));
        // Surcharge should be 37% of 1,77,97,500 = 65,85,075
        assertThat(result.getSurcharge()).isEqualByComparingTo(new BigDecimal("6585075.00"));
    }

    /**
     * Old Regime surcharge at >₹2Cr but ≤₹5Cr = 25%.
     * Taxable = ₹3,00,00,000; slabs: 0–2.5L 0%; 2.5–5L 5%=₹12.5k; 5–10L 20%=₹1L;
     *   above 10L 30% * ₹2,90,00,000 = ₹87,00,000 → tax = ₹88,12,500
     * Surcharge 25% of ₹88,12,500 = ₹22,03,125
     */
    @Test
    @DisplayName("Old Regime ₹3Cr: surcharge is 25%")
    void testOldRegimeSurchargeThreeCrore() {
        IncomeTaxEngine.TaxComputationInput input = new IncomeTaxEngine.TaxComputationInput(
                new BigDecimal("30000000.00"), // ₹3 Cr
                BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                "NORMAL_BELOW_60",
                null, null,
                IncomeTaxEngine.STD_DEDUCTION_NEW_REGIME,
                IncomeTaxEngine.STD_DEDUCTION_OLD_REGIME
        );

        RegimeTaxSummaryDto result = IncomeTaxEngine.calculateOldRegime(input);

        // Taxable = 30,000,000 - 50,000 = 29,950,000
        // 0–2.5L 0%; 2.5–5L 5%=12500; 5–10L 20%=100000; above 10L 30%*(29,950,000-1,000,000)=8,685,000
        // taxBeforeRebate = 12500+100000+8685000 = 8,797,500
        assertThat(result.getTaxBeforeRebate()).isEqualByComparingTo(new BigDecimal("8797500.00"));
        // 25% surcharge at >₹2Cr ≤ ₹5Cr
        assertThat(result.getSurcharge()).isEqualByComparingTo(new BigDecimal("2199375.00"));
    }

    /**
     * Section 80D cap: even if 80D input is ₹1,00,000, only ₹25,000 is allowed
     * for NORMAL_BELOW_60 self+family.
     * Gross = ₹10,00,000; std ded = ₹50k; 80D input ₹1L → eligible = ₹25k
     * Taxable = 10,00,000 - 50,000 - 25,000 = ₹9,25,000
     */
    @Test
    @DisplayName("Old Regime: section80D capped at ₹25,000 for below-60")
    void testOldRegimeSection80DCap() {
        IncomeTaxEngine.TaxComputationInput input = new IncomeTaxEngine.TaxComputationInput(
                new BigDecimal("1000000.00"),
                BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO,
                new BigDecimal("100000.00"), // 80D input (over cap)
                BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                "NORMAL_BELOW_60",
                null, null,
                IncomeTaxEngine.STD_DEDUCTION_NEW_REGIME,
                IncomeTaxEngine.STD_DEDUCTION_OLD_REGIME
        );

        RegimeTaxSummaryDto result = IncomeTaxEngine.calculateOldRegime(input);

        // stdDed=50k, eligible80D=25k → totalDed=75k; taxable=925000
        assertThat(result.getNetTaxableIncome()).isEqualByComparingTo(new BigDecimal("925000.00"));
    }

    /**
     * Section 80D for senior citizen: cap is ₹50,000.
     * Gross = ₹10,00,000; std ded = ₹50k; 80D input ₹1L → eligible = ₹50k
     * Taxable = 10,00,000 - 50,000 - 50,000 = ₹9,00,000
     */
    @Test
    @DisplayName("Old Regime: section80D capped at ₹50,000 for senior citizen (60-80)")
    void testOldRegimeSection80DCapSenior() {
        IncomeTaxEngine.TaxComputationInput input = new IncomeTaxEngine.TaxComputationInput(
                new BigDecimal("1000000.00"),
                BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO,
                new BigDecimal("100000.00"), // 80D input (over cap)
                BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                "SENIOR_60_TO_80",
                null, null,
                IncomeTaxEngine.STD_DEDUCTION_NEW_REGIME,
                IncomeTaxEngine.STD_DEDUCTION_OLD_REGIME
        );

        RegimeTaxSummaryDto result = IncomeTaxEngine.calculateOldRegime(input);

        // stdDed=50k, eligible80D=50k → totalDed=100k; taxable=900000
        assertThat(result.getNetTaxableIncome()).isEqualByComparingTo(new BigDecimal("900000.00"));
    }

    /**
     * FY 2026-27 New Regime: Assessment year must be "2027-2028"
     * (tested via TaxService, not the engine directly — but we also verify
     * the engine REBATE_87A constants for FY 2026-27 correctness here)
     */
    @Test
    @DisplayName("FY 2026-27: REBATE_87A constants reflect new ₹12L threshold and ₹60k max")
    void testFy2627RebateConstants() {
        assertThat(IncomeTaxEngine.REBATE_87A_LIMIT_NEW)
                .isEqualByComparingTo(new BigDecimal("1200000.00"));
        assertThat(IncomeTaxEngine.REBATE_87A_MAX_NEW)
                .isEqualByComparingTo(new BigDecimal("60000.00"));
    }

    /**
     * New Regime surcharge is capped at 25% even at ₹6 Cr.
     * Gross = ₹6,00,00,000; std ded ₹75k → taxable ₹5,99,25,000
     * Slabs: 0–4L 0%; 4–8L 5%=₹20k; 8–12L 10%=₹40k; 12–16L 15%=₹60k;
     *        16–20L 20%=₹80k; 20–24L 25%=₹1L; above 24L 30%*₹5,75,25,000=₹1,72,57,500
     * Tax ≈ ₹1,75,57,500 (no rebate; >₹50L); surcharge at >₹2Cr: 25%
     */
    @Test
    @DisplayName("New Regime >₹2Cr: surcharge capped at 25% (not 37%)")
    void testNewRegimeSurchargeCapAt25Percent() {
        IncomeTaxEngine.TaxComputationInput input = new IncomeTaxEngine.TaxComputationInput(
                new BigDecimal("60000000.00"),
                BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                "NORMAL_BELOW_60",
                null, null,
                IncomeTaxEngine.STD_DEDUCTION_NEW_REGIME,
                IncomeTaxEngine.STD_DEDUCTION_OLD_REGIME
        );

        RegimeTaxSummaryDto result = IncomeTaxEngine.calculateNewRegime(input);

        // New regime surcharge is 25% at >₹2Cr (capped, never 37%)
        // taxable = 59,925,000
        // slabs: 0–4L 0%, 4–8L 5%=20k, 8–12L 10%=40k, 12–16L 15%=60k,
        //        16–20L 20%=80k, 20–24L 25%=100k, above 24L 30%*5,75,25,000=17,257,500
        // taxBeforeRebate = 20k+40k+60k+80k+100k+17,257,500 = 17,557,500
        assertThat(result.getTaxBeforeRebate()).isEqualByComparingTo(new BigDecimal("17557500.00"));
        // 25% surcharge (new regime cap)
        assertThat(result.getSurcharge()).isEqualByComparingTo(new BigDecimal("4389375.00"));
    }
}
