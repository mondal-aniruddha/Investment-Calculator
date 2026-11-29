package com.infinance.beginner.controller;

import com.infinance.beginner.dto.BudgetRequest;
import com.infinance.beginner.dto.BudgetResponse;
import com.infinance.beginner.dto.CreditCardPayoffRequest;
import com.infinance.beginner.dto.CreditCardPayoffResponse;
import com.infinance.beginner.dto.EmergencyFundRequest;
import com.infinance.beginner.dto.EmergencyFundResponse;
import com.infinance.beginner.dto.HomeLoanTaxRequest;
import com.infinance.beginner.dto.HomeLoanTaxResponse;
import com.infinance.beginner.engine.BeginnerCalculatorEngine;
import com.infinance.common.config.ApiConstants;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST controller for beginner personal-finance calculators.
 *
 * <p>All four endpoints are publicly accessible (no JWT required) and return
 * deterministic, BigDecimal-precision calculations with an educational disclaimer.
 * No real user data is stored; all inputs are ephemeral per request.
 */
@RestController
@RequestMapping(ApiConstants.BEGINNER)
@Tag(name = "Beginner Calculators", description = "Entry-level personal-finance tools for new investors — budget, credit card payoff, emergency fund, and home-loan tax benefit.")
public class BeginnerCalculatorController {

    static final String DISCLAIMER =
            "Educational estimate only. Numbers are based on the inputs you provide and standard financial guidelines. " +
            "Results are not financial advice. Consult a SEBI-registered investment advisor before making financial decisions.";

    // ── 1. Monthly Budget & Savings ───────────────────────────────────────────

    @Operation(
        summary = "50/30/20 Budget Analyser",
        description = "Analyses your monthly income vs. essential expenses, discretionary spending, and savings against the 50/30/20 benchmark."
    )
    @PostMapping("/budget")
    public BudgetResponse budget(@Valid @RequestBody BudgetRequest req) {
        BeginnerCalculatorEngine.BudgetResult result = BeginnerCalculatorEngine.calculateBudget(
                req.monthlyIncome(),
                req.essentialExpenses(),
                req.discretionaryExpenses(),
                req.savingsAndInvestments()
        );
        return BudgetResponse.from(result, DISCLAIMER);
    }

    // ── 2. Credit Card Debt Payoff ───────────────────────────────────────────

    @Operation(
        summary = "Credit Card Debt Payoff Strategies",
        description = "Compares minimum-due trap, Avalanche (highest APR first), and Snowball (smallest balance first) strategies across one or more credit cards."
    )
    @PostMapping("/credit-card-payoff")
    public CreditCardPayoffResponse creditCardPayoff(@Valid @RequestBody CreditCardPayoffRequest req) {
        List<BeginnerCalculatorEngine.CardInput> cards = req.cards().stream()
                .map(c -> new BeginnerCalculatorEngine.CardInput(
                        c.name(),
                        c.balance(),
                        c.annualInterestRatePercent(),
                        c.minimumDuePercent()
                ))
                .toList();
        BeginnerCalculatorEngine.CreditCardPayoffResult result =
                BeginnerCalculatorEngine.calculateCreditCardPayoff(cards, req.fixedMonthlyPayment());
        return CreditCardPayoffResponse.from(result, DISCLAIMER);
    }

    // ── 3. Emergency Fund Target ──────────────────────────────────────────────

    @Operation(
        summary = "Emergency Fund Calculator",
        description = "Recommends a 3–12 month emergency fund target based on income stability and number of dependents, and shows your current readiness percentage."
    )
    @PostMapping("/emergency-fund")
    public EmergencyFundResponse emergencyFund(@Valid @RequestBody EmergencyFundRequest req) {
        BeginnerCalculatorEngine.EmergencyFundResult result = BeginnerCalculatorEngine.calculateEmergencyFund(
                req.monthlyEssentialExpenses(),
                req.currentEmergencySavings(),
                req.monthlySavingsCapacity(),
                req.dependentsCount(),
                req.incomeStability()
        );
        return EmergencyFundResponse.from(result, DISCLAIMER);
    }

    // ── 4. Home Loan Tax Benefit (Old vs New Regime) ──────────────────────────

    @Operation(
        summary = "Home Loan Tax Benefit Estimator",
        description = "Estimates Section 24(b) interest and Section 80C principal deductions under the Old Regime. New Regime self-occupied benefit is ₹0 (FY 2026-27 default)."
    )
    @PostMapping("/home-loan-tax")
    public HomeLoanTaxResponse homeLoanTax(@Valid @RequestBody HomeLoanTaxRequest req) {
        BeginnerCalculatorEngine.HomeLoanTaxResult result = BeginnerCalculatorEngine.calculateHomeLoanTaxBenefit(
                req.annualInterestPaid(),
                req.annualPrincipalRepaid(),
                req.other80CDeductions(),
                req.selfOccupied(),
                req.marginalTaxRatePercent()
        );
        return HomeLoanTaxResponse.from(result, DISCLAIMER);
    }
}
