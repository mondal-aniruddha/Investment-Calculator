/**
 * beginnerApi.js — API client for all four beginner personal-finance calculators.
 */
import { request } from '../../../shared/api/httpClient'
import { ENDPOINTS } from '../../../shared/api/endpoints'

/**
 * Analyses monthly income vs. essential/discretionary spending and savings
 * against the 50/30/20 benchmark.
 */
export async function calculateBudget(payload, options = {}) {
  return request(ENDPOINTS.BEGINNER.BUDGET, {
    method: 'POST',
    body: JSON.stringify(payload),
    ...options,
  })
}

/**
 * Compares minimum-due, Avalanche (highest APR first), and Snowball
 * (smallest balance first) credit-card payoff strategies.
 */
export async function calculateCreditCardPayoff(payload, options = {}) {
  return request(ENDPOINTS.BEGINNER.CREDIT_CARD_PAYOFF, {
    method: 'POST',
    body: JSON.stringify(payload),
    ...options,
  })
}

/**
 * Recommends a 3–12 month emergency fund target based on income stability
 * and dependents, and calculates current readiness percentage.
 */
export async function calculateEmergencyFund(payload, options = {}) {
  return request(ENDPOINTS.BEGINNER.EMERGENCY_FUND, {
    method: 'POST',
    body: JSON.stringify(payload),
    ...options,
  })
}

/**
 * Estimates Section 24(b) interest and Section 80C principal deductions
 * under the Old Regime vs. the New Regime (FY 2026-27).
 */
export async function calculateHomeLoanTax(payload, options = {}) {
  return request(ENDPOINTS.BEGINNER.HOME_LOAN_TAX, {
    method: 'POST',
    body: JSON.stringify(payload),
    ...options,
  })
}
