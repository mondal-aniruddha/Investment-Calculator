# Tax Rules Verification — FY 2026-27 / AY 2027-28

**Verified:** 2026-11-29  
**Author:** InFinance Engineering Team  
**Act:** Income-tax Act, 2025 (replaces Income Tax Act, 1961 for assessment years 2027-28 onwards)

---

## Sources

| # | Source | URL |
|---|--------|-----|
| 1 | PIB Budget 2025-26 press release (new regime restructured slabs) | https://pib.gov.in/PressReleasePage.aspx?PRID=2097025 |
| 2 | Income Tax Department — Tax Rates FY 2026-27 | https://www.incometax.gov.in/iec/foportal/help/individual/return-applicable-1 |
| 3 | Bajaj Finserv — New Regime Slabs FY 2026-27 | https://www.bajajfinserv.in/income-tax-slabs |
| 4 | CBDT Circular — Section 87A rebate clarification | https://incometax.gov.in |
| 5 | Old Regime slabs (unchanged from prior years) | Confirmed in Budget 2025-26 speech; no slab revision |

---

## New Tax Regime (Section 115BAC) — FY 2026-27 / AY 2027-28

### Income Tax Slabs

| Income Range | Tax Rate |
|---|---|
| ₹0 – ₹4,00,000 | Nil |
| ₹4,00,001 – ₹8,00,000 | 5% |
| ₹8,00,001 – ₹12,00,000 | 10% |
| ₹12,00,001 – ₹16,00,000 | 15% |
| ₹16,00,001 – ₹20,00,000 | 20% |
| ₹20,00,001 – ₹24,00,000 | 25% |
| Above ₹24,00,000 | 30% |

> [!IMPORTANT]
> These slabs apply under the new default regime (Section 115BAC). They replaced the FY 2024-25 slabs (₹0-3L, 3-7L…) with effect from AY 2027-28.

### Section 87A Rebate (New Regime, FY 2026-27)

- **Threshold:** Taxable income ≤ ₹12,00,000
- **Maximum Rebate:** ₹60,000 (or actual tax, whichever is lower)
- **Result:** Zero tax liability for most salaried individuals with taxable income up to ₹12L
- **Marginal Relief:** Where taxable income exceeds ₹12L, tax payable cannot exceed the excess over ₹12L
- **Previous year (FY 2024-25):** Threshold ₹7L, max rebate ₹25,000

### Standard Deduction (New Regime, FY 2026-27)

- **Salaried individuals:** ₹75,000 (unchanged from FY 2024-25; now codified in Income-tax Act, 2025)

### Surcharge (New Regime)

| Taxable Income | Surcharge Rate |
|---|---|
| ≤ ₹50 Lakh | Nil |
| > ₹50 Lakh – ₹1 Crore | 10% |
| > ₹1 Crore – ₹2 Crore | 15% |
| > ₹2 Crore | 25% (**cap applies — max 25%**) |

> [!NOTE]
> The 25% surcharge cap under the new regime was introduced in Budget 2023-24 and is retained. 37% surcharge does **not** apply to the new regime.

---

## Old Tax Regime — FY 2026-27 / AY 2027-28

### Income Tax Slabs (Unchanged from prior years)

**Age < 60 (Normal)**

| Income Range | Tax Rate |
|---|---|
| ₹0 – ₹2,50,000 | Nil |
| ₹2,50,001 – ₹5,00,000 | 5% |
| ₹5,00,001 – ₹10,00,000 | 20% |
| Above ₹10,00,000 | 30% |

**Senior Citizens (60–80 years)**

| Income Range | Tax Rate |
|---|---|
| ₹0 – ₹3,00,000 | Nil |
| ₹3,00,001 – ₹5,00,000 | 5% |
| ₹5,00,001 – ₹10,00,000 | 20% |
| Above ₹10,00,000 | 30% |

**Super Senior Citizens (80+ years)**

| Income Range | Tax Rate |
|---|---|
| ₹0 – ₹5,00,000 | Nil |
| ₹5,00,001 – ₹10,00,000 | 20% |
| Above ₹10,00,000 | 30% |

### Section 87A Rebate (Old Regime, FY 2026-27)

- **Threshold:** Taxable income ≤ ₹5,00,000 (unchanged)
- **Maximum Rebate:** ₹12,500 (unchanged)

### Standard Deduction (Old Regime)

- **Salaried:** ₹50,000 (unchanged)

### Surcharge (Old Regime)

| Taxable Income | Surcharge Rate |
|---|---|
| ≤ ₹50 Lakh | Nil |
| > ₹50 Lakh – ₹1 Crore | 10% |
| > ₹1 Crore – ₹2 Crore | 15% |
| > ₹2 Crore – ₹5 Crore | 25% |
| **> ₹5 Crore** | **37%** |

> [!CAUTION]
> The 37% surcharge tier (> ₹5 Crore) **applies only to the old regime**. The previous codebase wrongly capped both regimes at 25%. The fix adds a `₹5 Crore` threshold check for old regime.

**Surcharge Marginal Relief:** Applies at all threshold crossings (₹50L, ₹1Cr, ₹2Cr, ₹5Cr). Tax + Surcharge cannot exceed the excess income above the preceding threshold.

### Health & Education Cess

- **4% on (Tax + Surcharge)** — both regimes, all years (unchanged)

---

## Chapter VI-A Deductions (Old Regime Only, FY 2026-27)

| Section | Limit | Category |
|---|---|---|
| 80C (ELSS, PPF, LIC, EPF…) | ₹1,50,000 | All |
| 80CCD(1B) NPS additional | ₹50,000 | All |
| 80D — Self+family below 60 | ₹25,000 | NORMAL_BELOW_60 |
| 80D — Self+family senior | ₹50,000 | SENIOR_60_TO_80 / SUPER_SENIOR_ABOVE_80 |
| 80D — Parents below 60 | ₹25,000 | Additive to above |
| 80D — Parents senior | ₹50,000 | Additive to above |
| 80D — Total cap | ₹1,00,000 | Combined self+family+parents |
| Section 24(b) — Self-occupied home loan interest | ₹2,00,000 | All |

> [!NOTE]
> The previous codebase applied 80D input directly without any cap. The fix applies the per-category cap (₹25k for below-60, ₹50k for senior/super-senior).

---

## Assessment Year Derivation

- Financial Year `2026-2027` → Assessment Year `2027-2028`
- Financial Year `2025-2026` → Assessment Year `2026-2027`
- Financial Year `2024-2025` → Assessment Year `2025-2026`

The assessment year is derived programmatically by splitting the financial year string on `-`, parsing start and end years, and incrementing both by 1.

---

## Code Changes Required (Phase 2)

1. `IncomeTaxEngine.java`: Update `REBATE_87A_LIMIT_NEW` → ₹12,00,000; `REBATE_87A_MAX_NEW` → ₹60,000; update `getDefaultNewRegimeSlabs()` to FY 2026-27 slabs; fix `calculateSurcharge()` for old regime ₹5Cr+ = 37% + marginal relief; add 80D cap by age category.
2. `TaxService.java`: Derive assessment year from FY string; fix `loadSlabs()` to pass age category for OLD; return validation error for unknown FY.
3. `TaxSlabEntity.java`: Add `age_category` column.
4. `TaxSlabRepository.java`: Add query method by financial year, regime, and age category.
5. `V10__tax_slabs_fy_2025_2026_and_2026_2027.sql`: Flyway migration (this sprint).
6. `application-assumptions.yml`: Change `current-financial-year` to `2026-2027`.
