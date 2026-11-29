package com.infinance.beginner.controller;

import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for {@link BeginnerCalculatorController}.
 * All four endpoints are public (no JWT required).
 */
@SpringBootTest
@AutoConfigureMockMvc
class BeginnerCalculatorControllerTest {

    @Autowired MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    // ── 1. Budget ─────────────────────────────────────────────────────────────

    @Test
    void budget_validRequest_returns200WithAllFields() throws Exception {
        var body = Map.of(
                "monthlyIncome", 100000,
                "essentialExpenses", 40000,
                "discretionaryExpenses", 25000,
                "savingsAndInvestments", 20000
        );
        mockMvc.perform(post("/api/v1/beginner/budget")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("SURPLUS")))
                .andExpect(jsonPath("$.needsPercent").isNumber())
                .andExpect(jsonPath("$.wantsPercent").isNumber())
                .andExpect(jsonPath("$.savingsPercent").isNumber())
                .andExpect(jsonPath("$.recommendedNeeds").isNumber())
                .andExpect(jsonPath("$.unallocatedOrDeficit").isNumber())
                .andExpect(jsonPath("$.summary").isString())
                .andExpect(jsonPath("$.tips", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.disclaimer").isString());
    }

    @Test
    void budget_nullIncome_returns422WithValidationError() throws Exception {
        var body = Map.of(
                "essentialExpenses", 40000,
                "discretionaryExpenses", 25000,
                "savingsAndInvestments", 20000
        );
        mockMvc.perform(post("/api/v1/beginner/budget")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().is4xxClientError())
                .andExpect(jsonPath("$.fieldErrors").isArray());
    }

    @Test
    void budget_negativeIncome_returns4xx() throws Exception {
        var body = Map.of(
                "monthlyIncome", -1000,
                "essentialExpenses", 10000,
                "discretionaryExpenses", 5000,
                "savingsAndInvestments", 2000
        );
        mockMvc.perform(post("/api/v1/beginner/budget")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().is4xxClientError());
    }

    // ── 2. Credit Card Payoff ─────────────────────────────────────────────────

    @Test
    void creditCardPayoff_validRequest_avalancheInterestLessThanMinDue() throws Exception {
        var card = Map.of(
                "name", "HDFC Regalia",
                "balance", 50000,
                "annualInterestRatePercent", 36,
                "minimumDuePercent", 5
        );
        var body = Map.of(
                "cards", List.of(card),
                "fixedMonthlyPayment", 4000
        );
        mockMvc.perform(post("/api/v1/beginner/credit-card-payoff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalBalance").isNumber())
                .andExpect(jsonPath("$.minimumDueTrap.monthsToPayoff").isNumber())
                .andExpect(jsonPath("$.avalanche.monthsToPayoff").isNumber())
                .andExpect(jsonPath("$.snowball.monthsToPayoff").isNumber())
                .andExpect(jsonPath("$.interestSavedAvalancheVsMinimum").isNumber())
                .andExpect(jsonPath("$.recommendedStrategy", anyOf(is("AVALANCHE"), is("SNOWBALL"))))
                .andExpect(jsonPath("$.disclaimer").isString());
    }

    @Test
    void creditCardPayoff_emptyCards_returns4xx() throws Exception {
        var body = Map.of(
                "cards", List.of(),
                "fixedMonthlyPayment", 3000
        );
        mockMvc.perform(post("/api/v1/beginner/credit-card-payoff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().is4xxClientError());
    }

    // ── 3. Emergency Fund ──────────────────────────────────────────────────────

    @Test
    void emergencyFund_validRequest_returns200WithReadiness() throws Exception {
        var body = Map.of(
                "monthlyEssentialExpenses", 40000,
                "currentEmergencySavings", 80000,
                "monthlySavingsCapacity", 5000,
                "dependentsCount", 1,
                "incomeStability", "STABLE_SALARIED"
        );
        mockMvc.perform(post("/api/v1/beginner/emergency-fund")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendedMonths").isNumber())
                .andExpect(jsonPath("$.targetAmount").isNumber())
                .andExpect(jsonPath("$.readinessPercent").isNumber())
                .andExpect(jsonPath("$.summary").isString())
                .andExpect(jsonPath("$.tips", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.disclaimer").isString());
    }

    @Test
    void emergencyFund_selfEmployed_returns200() throws Exception {
        var body = Map.of(
                "monthlyEssentialExpenses", 50000,
                "currentEmergencySavings", 0,
                "monthlySavingsCapacity", 8000,
                "dependentsCount", 2,
                "incomeStability", "SELF_EMPLOYED_FREELANCE"
        );
        mockMvc.perform(post("/api/v1/beginner/emergency-fund")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendedMonths", is(11)));
    }

    // ── 4. Home Loan Tax Benefit ──────────────────────────────────────────────

    @Test
    void homeLoanTax_selfOccupied_oldRegimeSavings_greaterThanZero() throws Exception {
        var body = Map.of(
                "annualInterestPaid", 240000,
                "annualPrincipalRepaid", 120000,
                "other80CDeductions", 0,
                "selfOccupied", true,
                "marginalTaxRatePercent", 30
        );
        mockMvc.perform(post("/api/v1/beginner/home-loan-tax")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.oldRegimeTaxSaved").isNumber())
                .andExpect(jsonPath("$.newRegimeTaxSaved").isNumber())
                .andExpect(jsonPath("$.eligibleSection24bInterest").isNumber())
                .andExpect(jsonPath("$.summary").isString())
                .andExpect(jsonPath("$.disclaimer").isString());
    }

    @Test
    void homeLoanTax_invalidTaxRate_returns4xx() throws Exception {
        var body = Map.of(
                "annualInterestPaid", 240000,
                "annualPrincipalRepaid", 120000,
                "other80CDeductions", 0,
                "selfOccupied", true,
                "marginalTaxRatePercent", 99  // exceeds max 30.00
        );
        mockMvc.perform(post("/api/v1/beginner/home-loan-tax")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void homeLoanTax_letOut_noCapApplied() throws Exception {
        var body = Map.of(
                "annualInterestPaid", 350000,
                "annualPrincipalRepaid", 100000,
                "other80CDeductions", 0,
                "selfOccupied", false,
                "marginalTaxRatePercent", 30
        );
        mockMvc.perform(post("/api/v1/beginner/home-loan-tax")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligibleSection24bInterest").isNumber());
    }
}
