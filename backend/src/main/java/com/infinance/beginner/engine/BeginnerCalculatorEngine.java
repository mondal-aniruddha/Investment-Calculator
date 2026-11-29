package com.infinance.beginner.engine;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Pure, deterministic BigDecimal calculation engine for beginner personal-finance calculators:
 * <ul>
 *   <li>Monthly Budget &amp; Savings (50/30/20 rule)</li>
 *   <li>Credit Card Debt Payoff (Minimum-due trap vs. Fixed Avalanche vs. Snowball)</li>
 *   <li>Emergency Fund Target (3–12 months based on stability &amp; dependents)</li>
 *   <li>Home Loan Tax Benefit (Old vs. New Regime under Income-tax Act, 2025)</li>
 * </ul>
 */
public final class BeginnerCalculatorEngine {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal TWELVE = new BigDecimal("12");
    private static final BigDecimal MIN_FLOOR_INR = new BigDecimal("200");
    private static final BigDecimal SEC_24B_CAP = new BigDecimal("200000");
    private static final BigDecimal SEC_80C_CAP = new BigDecimal("150000");
    private static final BigDecimal CESS_FACTOR = new BigDecimal("1.04");
    private static final int MAX_PAYOFF_MONTHS = 600;

    private BeginnerCalculatorEngine() {}

    // ── 1. Monthly Budget & Savings ───────────────────────────────────────────

    public record BudgetResult(
            BigDecimal needsPercent,
            BigDecimal wantsPercent,
            BigDecimal savingsPercent,
            BigDecimal recommendedNeeds,
            BigDecimal recommendedWants,
            BigDecimal recommendedSavings,
            BigDecimal unallocatedOrDeficit,
            String status,
            String summary,
            List<String> tips
    ) {}

    public static BudgetResult calculateBudget(
            BigDecimal monthlyIncome,
            BigDecimal essentialExpenses,
            BigDecimal discretionaryExpenses,
            BigDecimal savingsAndInvestments
    ) {
        BigDecimal income = nonNeg(monthlyIncome);
        BigDecimal needs = nonNeg(essentialExpenses);
        BigDecimal wants = nonNeg(discretionaryExpenses);
        BigDecimal savings = nonNeg(savingsAndInvestments);

        BigDecimal recNeeds = pctOf(income, new BigDecimal("50"));
        BigDecimal recWants = pctOf(income, new BigDecimal("30"));
        BigDecimal recSavings = pctOf(income, new BigDecimal("20"));

        BigDecimal totalOutflow = needs.add(wants).add(savings);
        BigDecimal balance = income.subtract(totalOutflow).setScale(2, RoundingMode.HALF_UP);

        BigDecimal needsPct = ratioPercent(needs, income);
        BigDecimal wantsPct = ratioPercent(wants, income);
        BigDecimal savingsPct = ratioPercent(savings, income);

        String status;
        if (balance.compareTo(BigDecimal.ZERO) < 0) {
            status = "DEFICIT";
        } else if (balance.compareTo(BigDecimal.ZERO) > 0) {
            status = "SURPLUS";
        } else {
            status = "BALANCED";
        }

        List<String> tips = new ArrayList<>();
        if ("DEFICIT".equals(status)) {
            tips.add("Your monthly outflows exceed income by ₹" + balance.abs() + ". Trim discretionary wants before cutting essential needs.");
        } else if ("SURPLUS".equals(status)) {
            tips.add("You have ₹" + balance + " unallocated each month — sweep it into your emergency fund or an index SIP.");
        }
        if (savingsPct.compareTo(new BigDecimal("20")) < 0 && income.compareTo(BigDecimal.ZERO) > 0) {
            tips.add("Try automating a SIP on salary day to move savings from " + savingsPct + "% toward the 20% benchmark.");
        }
        if (needsPct.compareTo(new BigDecimal("50")) > 0) {
            tips.add("Essential expenses are " + needsPct + "% of income (above the 50% guideline); review rent or EMI commitments.");
        }
        if (tips.isEmpty()) {
            tips.add("Your budget aligns well with the 50/30/20 framework. Review quarterly as income grows.");
        }

        String summary = String.format(
                "Needs %.1f%% · Wants %.1f%% · Savings %.1f%% (%s: ₹%s)",
                needsPct.doubleValue(), wantsPct.doubleValue(), savingsPct.doubleValue(),
                "DEFICIT".equals(status) ? "Monthly shortfall" : "Unallocated surplus",
                balance.abs().toPlainString()
        );

        return new BudgetResult(
                needsPct, wantsPct, savingsPct,
                recNeeds, recWants, recSavings,
                balance, status, summary, tips
        );
    }

    // ── 2. Credit Card Debt Payoff ───────────────────────────────────────────

    public record CardInput(
            String name,
            BigDecimal balance,
            BigDecimal annualInterestRatePercent,
            BigDecimal minimumDuePercent
    ) {}

    public record StrategyOutcome(
            int monthsToPayoff,
            BigDecimal totalInterestPaid,
            BigDecimal totalAmountPaid,
            boolean cappedAtLimit
    ) {}

    public record CreditCardPayoffResult(
            BigDecimal totalBalance,
            StrategyOutcome minimumDueTrap,
            StrategyOutcome avalanche,
            StrategyOutcome snowball,
            BigDecimal interestSavedAvalancheVsMinimum,
            int monthsSavedAvalancheVsMinimum,
            String recommendedStrategy,
            String summary,
            List<String> tips
    ) {}

    public static CreditCardPayoffResult calculateCreditCardPayoff(
            List<CardInput> cards,
            BigDecimal fixedMonthlyPayment
    ) {
        BigDecimal totalBalance = BigDecimal.ZERO;
        for (CardInput c : cards) {
            totalBalance = totalBalance.add(nonNeg(c.balance()));
        }
        totalBalance = totalBalance.setScale(2, RoundingMode.HALF_UP);

        StrategyOutcome minTrap = simulateMinimumDue(cards);
        BigDecimal payment = nonNeg(fixedMonthlyPayment);
        StrategyOutcome avalanche = simulateFixedPayment(cards, payment, true);
        StrategyOutcome snowball = simulateFixedPayment(cards, payment, false);

        BigDecimal interestSaved = minTrap.totalInterestPaid()
                .subtract(avalanche.totalInterestPaid())
                .max(BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
        int monthsSaved = Math.max(0, minTrap.monthsToPayoff() - avalanche.monthsToPayoff());

        String recommended = avalanche.totalInterestPaid().compareTo(snowball.totalInterestPaid()) <= 0
                ? "AVALANCHE"
                : "SNOWBALL";

        List<String> tips = new ArrayList<>();
        tips.add("Minimum-due payments mostly cover interest (36–42% APR is common in India) and keep you in debt for years.");
        tips.add("Avalanche (highest APR first) saves the most interest; Snowball (smallest balance first) builds quick momentum.");
        if (avalanche.cappedAtLimit()) {
            tips.add("Increase your fixed monthly payment above monthly interest charges so principal actually decreases.");
        }

        String summary = "Paying only minimum due takes " + minTrap.monthsToPayoff() + " months (₹"
                + minTrap.totalInterestPaid() + " interest) vs. " + avalanche.monthsToPayoff()
                + " months with Avalanche (saves ₹" + interestSaved + ").";

        return new CreditCardPayoffResult(
                totalBalance, minTrap, avalanche, snowball,
                interestSaved, monthsSaved, recommended, summary, tips
        );
    }

    private static StrategyOutcome simulateMinimumDue(List<CardInput> cards) {
        List<CardState> states = initStates(cards);
        BigDecimal totalInterest = BigDecimal.ZERO;
        BigDecimal totalPaid = BigDecimal.ZERO;
        int month = 0;

        while (hasBalance(states) && month < MAX_PAYOFF_MONTHS) {
            month++;
            for (CardState s : states) {
                if (s.balance.compareTo(BigDecimal.ZERO) <= 0) continue;
                BigDecimal interest = monthlyInterest(s.balance, s.apr);
                BigDecimal owed = s.balance.add(interest);
                BigDecimal minDue = s.balance.multiply(s.minPct).divide(HUNDRED, 2, RoundingMode.HALF_UP)
                        .max(MIN_FLOOR_INR);
                BigDecimal pay = owed.min(minDue);
                totalInterest = totalInterest.add(interest);
                totalPaid = totalPaid.add(pay);
                s.balance = owed.subtract(pay).setScale(2, RoundingMode.HALF_UP);
            }
        }
        return new StrategyOutcome(
                month,
                totalInterest.setScale(2, RoundingMode.HALF_UP),
                totalPaid.setScale(2, RoundingMode.HALF_UP),
                hasBalance(states)
        );
    }

    private static StrategyOutcome simulateFixedPayment(List<CardInput> cards, BigDecimal budget, boolean avalanche) {
        List<CardState> states = initStates(cards);
        if (budget.compareTo(BigDecimal.ZERO) <= 0) {
            return simulateMinimumDue(cards);
        }
        if (avalanche) {
            states.sort(Comparator.comparing((CardState c) -> c.apr).reversed());
        } else {
            states.sort(Comparator.comparing((CardState c) -> c.balance));
        }

        BigDecimal totalInterest = BigDecimal.ZERO;
        BigDecimal totalPaid = BigDecimal.ZERO;
        int month = 0;

        while (hasBalance(states) && month < MAX_PAYOFF_MONTHS) {
            month++;
            for (CardState s : states) {
                if (s.balance.compareTo(BigDecimal.ZERO) <= 0) continue;
                BigDecimal interest = monthlyInterest(s.balance, s.apr);
                totalInterest = totalInterest.add(interest);
                s.balance = s.balance.add(interest).setScale(2, RoundingMode.HALF_UP);
            }
            BigDecimal remaining = budget;
            // First cover minimums on each active card
            for (CardState s : states) {
                if (s.balance.compareTo(BigDecimal.ZERO) <= 0 || remaining.compareTo(BigDecimal.ZERO) <= 0) continue;
                BigDecimal minDue = s.balance.multiply(s.minPct).divide(HUNDRED, 2, RoundingMode.HALF_UP)
                        .max(MIN_FLOOR_INR).min(s.balance);
                BigDecimal pay = minDue.min(remaining);
                s.balance = s.balance.subtract(pay).setScale(2, RoundingMode.HALF_UP);
                remaining = remaining.subtract(pay);
                totalPaid = totalPaid.add(pay);
            }
            // Then direct surplus to priority card(s)
            for (CardState s : states) {
                if (s.balance.compareTo(BigDecimal.ZERO) <= 0 || remaining.compareTo(BigDecimal.ZERO) <= 0) continue;
                BigDecimal extra = s.balance.min(remaining);
                s.balance = s.balance.subtract(extra).setScale(2, RoundingMode.HALF_UP);
                remaining = remaining.subtract(extra);
                totalPaid = totalPaid.add(extra);
            }
        }

        return new StrategyOutcome(
                month,
                totalInterest.setScale(2, RoundingMode.HALF_UP),
                totalPaid.setScale(2, RoundingMode.HALF_UP),
                hasBalance(states)
        );
    }

    private static final class CardState {
        BigDecimal balance;
        final BigDecimal apr;
        final BigDecimal minPct;

        CardState(BigDecimal balance, BigDecimal apr, BigDecimal minPct) {
            this.balance = balance;
            this.apr = apr;
            this.minPct = minPct;
        }
    }

    private static List<CardState> initStates(List<CardInput> cards) {
        List<CardState> list = new ArrayList<>();
        for (CardInput c : cards) {
            BigDecimal bal = nonNeg(c.balance()).setScale(2, RoundingMode.HALF_UP);
            BigDecimal apr = nonNeg(c.annualInterestRatePercent());
            BigDecimal min = c.minimumDuePercent() != null && c.minimumDuePercent().compareTo(BigDecimal.ZERO) > 0
                    ? c.minimumDuePercent()
                    : new BigDecimal("5");
            if (bal.compareTo(BigDecimal.ZERO) > 0) {
                list.add(new CardState(bal, apr, min));
            }
        }
        return list;
    }

    private static boolean hasBalance(List<CardState> states) {
        return states.stream().anyMatch(s -> s.balance.compareTo(new BigDecimal("0.01")) >= 0);
    }

    private static BigDecimal monthlyInterest(BigDecimal balance, BigDecimal aprPercent) {
        return balance.multiply(aprPercent)
                .divide(HUNDRED.multiply(TWELVE), 4, RoundingMode.HALF_UP);
    }

    // ── 3. Emergency Fund Target ──────────────────────────────────────────────

    public record EmergencyFundResult(
            int recommendedMonths,
            BigDecimal targetAmount,
            BigDecimal currentSavings,
            BigDecimal shortfallOrSurplus,
            int monthsToTarget,
            BigDecimal readinessPercent,
            String summary,
            List<String> tips
    ) {}

    public static EmergencyFundResult calculateEmergencyFund(
            BigDecimal monthlyEssentialExpenses,
            BigDecimal currentEmergencySavings,
            BigDecimal monthlySavingsCapacity,
            int dependentsCount,
            String incomeStability
    ) {
        BigDecimal essentials = nonNeg(monthlyEssentialExpenses);
        BigDecimal current = nonNeg(currentEmergencySavings).setScale(2, RoundingMode.HALF_UP);
        BigDecimal capacity = nonNeg(monthlySavingsCapacity);
        int dependents = Math.max(0, dependentsCount);

        int baseMonths = switch (incomeStability == null ? "STABLE_SALARIED" : incomeStability.toUpperCase()) {
            case "SELF_EMPLOYED_FREELANCE" -> 9;
            case "VARIABLE_SALARIED" -> 7;
            default -> 6;
        };
        int recommendedMonths = Math.min(12, Math.max(3, baseMonths + Math.min(3, dependents)));
        BigDecimal target = essentials.multiply(BigDecimal.valueOf(recommendedMonths))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal diff = target.subtract(current).setScale(2, RoundingMode.HALF_UP);

        int monthsToTarget = 0;
        if (diff.compareTo(BigDecimal.ZERO) > 0) {
            if (capacity.compareTo(BigDecimal.ZERO) > 0) {
                monthsToTarget = diff.divide(capacity, 0, RoundingMode.CEILING).intValue();
            } else {
                monthsToTarget = -1;
            }
        }

        BigDecimal readiness = target.compareTo(BigDecimal.ZERO) > 0
                ? current.multiply(HUNDRED).divide(target, 2, RoundingMode.HALF_UP).min(HUNDRED)
                : HUNDRED;

        List<String> tips = new ArrayList<>();
        tips.add("Keep your emergency fund in a high-yield savings account, sweep-in FD, or liquid mutual fund — never in equity.");
        if (diff.compareTo(BigDecimal.ZERO) > 0) {
            tips.add("Target ₹" + target + " (" + recommendedMonths + " months of essentials) before aggressive equity investing.");
        } else {
            tips.add("Your emergency fund is fully funded! Redirect surplus monthly savings into goal-based SIPs.");
        }

        String summary = diff.compareTo(BigDecimal.ZERO) > 0
                ? String.format("Target: ₹%s (%d months). You are %.1f%% funded; ₹%s more needed.",
                        target.toPlainString(), recommendedMonths, readiness.doubleValue(), diff.toPlainString())
                : String.format("Fully funded at ₹%s against your %d-month target of ₹%s.",
                        current.toPlainString(), recommendedMonths, target.toPlainString());

        return new EmergencyFundResult(
                recommendedMonths, target, current, diff,
                monthsToTarget, readiness, summary, tips
        );
    }

    // ── 4. Home Loan Tax Benefit (Old vs New Regime) ──────────────────────────

    public record HomeLoanTaxResult(
            BigDecimal eligibleSection24bInterest,
            BigDecimal eligibleSection80cPrincipal,
            BigDecimal totalOldRegimeDeduction,
            BigDecimal oldRegimeTaxSaved,
            BigDecimal newRegimeTaxSaved,
            BigDecimal effectiveInterestCostOldRegime,
            String summary,
            List<String> tips
    ) {}

    public static HomeLoanTaxResult calculateHomeLoanTaxBenefit(
            BigDecimal annualInterestPaid,
            BigDecimal annualPrincipalRepaid,
            BigDecimal other80CDeductions,
            boolean selfOccupied,
            BigDecimal marginalTaxRatePercent
    ) {
        BigDecimal interest = nonNeg(annualInterestPaid);
        BigDecimal principal = nonNeg(annualPrincipalRepaid);
        BigDecimal other80c = nonNeg(other80CDeductions);
        BigDecimal slabRate = nonNeg(marginalTaxRatePercent).min(new BigDecimal("30"));

        BigDecimal eligible24b = selfOccupied ? interest.min(SEC_24B_CAP) : interest;
        BigDecimal remaining80cHeadroom = SEC_80C_CAP.subtract(other80c).max(BigDecimal.ZERO);
        BigDecimal eligible80c = principal.min(remaining80cHeadroom);

        BigDecimal totalOldDeduction = eligible24b.add(eligible80c).setScale(2, RoundingMode.HALF_UP);
        BigDecimal oldTaxSaved = totalOldDeduction.multiply(slabRate)
                .divide(HUNDRED, 2, RoundingMode.HALF_UP)
                .multiply(CESS_FACTOR)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal newTaxSaved = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal effectiveInterest = interest.subtract(oldTaxSaved).max(BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);

        List<String> tips = new ArrayList<>();
        tips.add("Under the New Tax Regime (FY 2026-27 default), self-occupied home loan interest (Sec 24b) and principal (Sec 80C) deductions are not available.");
        tips.add("Use the Income Tax Calculator to check whether total Old Regime deductions beat the New Regime's lower slab rates.");
        if (!selfOccupied) {
            tips.add("For a let-out property, interest deduction is against rental income; verify loss set-off limits before filing.");
        }

        String summary = String.format(
                "Old Regime saves ~₹%s/yr (₹%s under Sec 24(b) + ₹%s under Sec 80C). New Regime self-occupied tax benefit: ₹0.",
                oldTaxSaved.toPlainString(), eligible24b.setScale(2, RoundingMode.HALF_UP).toPlainString(),
                eligible80c.setScale(2, RoundingMode.HALF_UP).toPlainString()
        );

        return new HomeLoanTaxResult(
                eligible24b.setScale(2, RoundingMode.HALF_UP),
                eligible80c.setScale(2, RoundingMode.HALF_UP),
                totalOldDeduction,
                oldTaxSaved,
                newTaxSaved,
                effectiveInterest,
                summary,
                tips
        );
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static BigDecimal nonNeg(BigDecimal v) {
        return v == null || v.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : v;
    }

    private static BigDecimal pctOf(BigDecimal amount, BigDecimal pct) {
        return amount.multiply(pct).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal ratioPercent(BigDecimal part, BigDecimal total) {
        if (total.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return part.multiply(HUNDRED).divide(total, 2, RoundingMode.HALF_UP);
    }
}
