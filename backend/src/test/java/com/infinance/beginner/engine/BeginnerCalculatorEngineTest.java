package com.infinance.beginner.engine;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BeginnerCalculatorEngineTest {

    // ── 1. Budget ─────────────────────────────────────────────────────────────

    @Nested
    class BudgetTests {

        @Test
        void surplusScenario_salariedWorker() {
            // Income 100 000; needs 40 000; wants 25 000; savings 20 000  → surplus 15 000
            var r = BeginnerCalculatorEngine.calculateBudget(
                    new BigDecimal("100000"),
                    new BigDecimal("40000"),
                    new BigDecimal("25000"),
                    new BigDecimal("20000")
            );
            assertThat(r.status()).isEqualTo("SURPLUS");
            assertThat(r.unallocatedOrDeficit()).isEqualByComparingTo("15000.00");
            assertThat(r.needsPercent()).isEqualByComparingTo("40.00");
            assertThat(r.recommendedNeeds()).isEqualByComparingTo("50000.00");
            assertThat(r.tips()).isNotEmpty();
        }

        @Test
        void deficitScenario() {
            // Income 50 000; needs 35 000; wants 15 000; savings 10 000 → deficit -10 000
            var r = BeginnerCalculatorEngine.calculateBudget(
                    new BigDecimal("50000"),
                    new BigDecimal("35000"),
                    new BigDecimal("15000"),
                    new BigDecimal("10000")
            );
            assertThat(r.status()).isEqualTo("DEFICIT");
            assertThat(r.unallocatedOrDeficit()).isEqualByComparingTo("-10000.00");
        }

        @Test
        void balancedScenario() {
            // 50 / 30 / 20 exact split on 100 000
            var r = BeginnerCalculatorEngine.calculateBudget(
                    new BigDecimal("100000"),
                    new BigDecimal("50000"),
                    new BigDecimal("30000"),
                    new BigDecimal("20000")
            );
            assertThat(r.status()).isEqualTo("BALANCED");
            assertThat(r.unallocatedOrDeficit()).isEqualByComparingTo("0.00");
        }

        @Test
        void zeroIncomeHandledGracefully() {
            var r = BeginnerCalculatorEngine.calculateBudget(
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO
            );
            assertThat(r.needsPercent()).isEqualByComparingTo("0.00");
            assertThat(r.status()).isEqualTo("BALANCED");
        }
    }

    // ── 2. Credit Card Payoff ──────────────────────────────────────────────────

    @Nested
    class CreditCardPayoffTests {

        private static BeginnerCalculatorEngine.CardInput singleCard(String balance, String apr) {
            return new BeginnerCalculatorEngine.CardInput("TestCard",
                    new BigDecimal(balance), new BigDecimal(apr), new BigDecimal("5"));
        }

        @Test
        void avalancheInterestAlwaysLessOrEqualThanMinimumDue() {
            var cards = List.of(singleCard("50000", "36"));
            var r = BeginnerCalculatorEngine.calculateCreditCardPayoff(
                    cards, new BigDecimal("3000"));
            assertThat(r.avalanche().totalInterestPaid())
                    .isLessThanOrEqualTo(r.minimumDueTrap().totalInterestPaid());
            assertThat(r.interestSavedAvalancheVsMinimum()).isGreaterThanOrEqualTo(BigDecimal.ZERO);
        }

        @Test
        void minimumDueTrapTakesMoreMonthsThanAvalanche() {
            var cards = List.of(singleCard("50000", "36"));
            var r = BeginnerCalculatorEngine.calculateCreditCardPayoff(
                    cards, new BigDecimal("4000"));
            assertThat(r.minimumDueTrap().monthsToPayoff())
                    .isGreaterThan(r.avalanche().monthsToPayoff());
        }

        @Test
        void totalBalanceSumsAllCards() {
            var cards = List.of(
                    singleCard("30000", "36"),
                    singleCard("20000", "24")
            );
            var r = BeginnerCalculatorEngine.calculateCreditCardPayoff(
                    cards, new BigDecimal("5000"));
            assertThat(r.totalBalance()).isEqualByComparingTo("50000.00");
        }

        @Test
        void zeroPaymentFallsBackToMinimumDueStrategy() {
            var cards = List.of(singleCard("10000", "36"));
            // fixedMonthlyPayment = 0 → should not throw, outcome = same as min-due
            var r = BeginnerCalculatorEngine.calculateCreditCardPayoff(
                    cards, BigDecimal.ZERO);
            assertThat(r.avalanche().monthsToPayoff()).isEqualTo(r.minimumDueTrap().monthsToPayoff());
        }
    }

    // ── 3. Emergency Fund ──────────────────────────────────────────────────────

    @Nested
    class EmergencyFundTests {

        @Test
        void selfEmployedWithTwoDependents_elevenMonths() {
            // base 9 for SELF_EMPLOYED + 2 dependents = 11, capped at 12
            var r = BeginnerCalculatorEngine.calculateEmergencyFund(
                    new BigDecimal("40000"),  // monthly essentials
                    BigDecimal.ZERO,          // current savings
                    new BigDecimal("5000"),   // monthly capacity
                    2,
                    "SELF_EMPLOYED_FREELANCE"
            );
            assertThat(r.recommendedMonths()).isEqualTo(11);
            assertThat(r.targetAmount()).isEqualByComparingTo("440000.00");
            assertThat(r.readinessPercent()).isEqualByComparingTo("0.00");
            assertThat(r.monthsToTarget()).isEqualTo(88); // 440000 / 5000
        }

        @Test
        void stableSalariedNoDependents_sixMonths() {
            var r = BeginnerCalculatorEngine.calculateEmergencyFund(
                    new BigDecimal("30000"),
                    BigDecimal.ZERO,
                    new BigDecimal("10000"),
                    0,
                    "STABLE_SALARIED"
            );
            assertThat(r.recommendedMonths()).isEqualTo(6);
            assertThat(r.targetAmount()).isEqualByComparingTo("180000.00");
        }

        @Test
        void fullyFunded_readinessHundredPercent() {
            var r = BeginnerCalculatorEngine.calculateEmergencyFund(
                    new BigDecimal("30000"),
                    new BigDecimal("300000"), // ≥ 10 × 30000
                    new BigDecimal("5000"),
                    0,
                    "STABLE_SALARIED"
            );
            // 6 months target = 180000; savings 300000 > target → surplus
            assertThat(r.readinessPercent()).isEqualByComparingTo("100.00");
            assertThat(r.shortfallOrSurplus()).isNegative(); // surplus
        }

        @Test
        void variableSalariedOneDependentSevenPlus() {
            // base 7 + 1 dependent = 8
            var r = BeginnerCalculatorEngine.calculateEmergencyFund(
                    new BigDecimal("20000"),
                    BigDecimal.ZERO,
                    new BigDecimal("2000"),
                    1,
                    "VARIABLE_SALARIED"
            );
            assertThat(r.recommendedMonths()).isEqualTo(8);
        }
    }

    // ── 4. Home Loan Tax Benefit ──────────────────────────────────────────────

    @Nested
    class HomeLoanTaxTests {

        @Test
        void selfOccupied_interestCappedAt2Lakh() {
            // Interest = ₹2,40,000 → eligible = ₹2,00,000 (Sec 24b cap)
            var r = BeginnerCalculatorEngine.calculateHomeLoanTaxBenefit(
                    new BigDecimal("240000"),  // annual interest
                    new BigDecimal("120000"),  // annual principal
                    BigDecimal.ZERO,           // other 80C
                    true,
                    new BigDecimal("30")       // 30% marginal rate
            );
            assertThat(r.eligibleSection24bInterest()).isEqualByComparingTo("200000.00");
            assertThat(r.oldRegimeTaxSaved()).isPositive();
            assertThat(r.newRegimeTaxSaved()).isEqualByComparingTo("0.00");
        }

        @Test
        void letOut_noCapOnInterest() {
            // Let-out: full interest deductible (no ₹2L cap)
            var r = BeginnerCalculatorEngine.calculateHomeLoanTaxBenefit(
                    new BigDecimal("350000"),
                    new BigDecimal("100000"),
                    BigDecimal.ZERO,
                    false,
                    new BigDecimal("30")
            );
            assertThat(r.eligibleSection24bInterest()).isEqualByComparingTo("350000.00");
        }

        @Test
        void section80cHeadroomReducedByOther80CContributions() {
            // 80C headroom = 1,50,000 − 1,20,000 existing = 30,000 available
            // principal = 50,000 → eligible = 30,000
            var r = BeginnerCalculatorEngine.calculateHomeLoanTaxBenefit(
                    new BigDecimal("150000"),
                    new BigDecimal("50000"),
                    new BigDecimal("120000"), // other 80C
                    true,
                    new BigDecimal("20")
            );
            assertThat(r.eligibleSection80cPrincipal()).isEqualByComparingTo("30000.00");
        }

        @Test
        void zeroInterest_noOldRegimeBenefit() {
            var r = BeginnerCalculatorEngine.calculateHomeLoanTaxBenefit(
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    true,
                    new BigDecimal("30")
            );
            assertThat(r.oldRegimeTaxSaved()).isEqualByComparingTo("0.00");
        }
    }
}
