-- V10__tax_slabs_fy_2025_2026_and_2026_2027.sql
-- Adds age_category column to tax_slabs, backfills existing OLD slabs,
-- seeds age-specific OLD slabs for FY 2024-25, seeds FY 2025-26 (new regime same as 2024-25),
-- and seeds FY 2026-27 (Income-tax Act, 2025, effective AY 2027-28).
--
-- Sources:
--   FY 2026-27 New Regime: Income-tax Act, 2025; PIB Budget 2025-26 press release
--     https://pib.gov.in/PressReleasePage.aspx?PRID=2097025
--   FY 2026-27 Old Regime: Same slabs as prior years (no structural change in Budget 2025-26)
--   Section 87A rebate FY 2026-27 New: ₹60,000 up to taxable income ₹12,00,000
--   Section 87A rebate FY 2026-27 Old: ₹12,500 up to taxable income ₹5,00,000 (unchanged)
--   Verified: 2026-11-29 by InFinance team (see docs/project-details/tax-verification-2026-27.md)

-- ── Step 1: Add age_category column ──────────────────────────────────────────
ALTER TABLE tax_slabs ADD COLUMN age_category VARCHAR(32) NOT NULL DEFAULT 'ALL';

-- ── Step 2: Backfill existing FY 2024-25 slabs ───────────────────────────────
-- OLD regime rows in V1 were only for NORMAL_BELOW_60 (no age distinction existed)
UPDATE tax_slabs
SET age_category = 'NORMAL_BELOW_60'
WHERE regime = 'OLD' AND financial_year = '2024-2025';

-- NEW regime is age-agnostic
UPDATE tax_slabs
SET age_category = 'ALL'
WHERE regime = 'NEW';

-- ── Step 3: FY 2024-25 OLD — SENIOR_60_TO_80 slabs ───────────────────────────
INSERT INTO tax_slabs (financial_year, regime, slab_order, income_from, income_to, tax_rate_percent, age_category) VALUES
('2024-2025', 'OLD', 1,       0.00,  300000.00,  0.00, 'SENIOR_60_TO_80'),
('2024-2025', 'OLD', 2,  300000.00,  500000.00,  5.00, 'SENIOR_60_TO_80'),
('2024-2025', 'OLD', 3,  500000.00, 1000000.00, 20.00, 'SENIOR_60_TO_80'),
('2024-2025', 'OLD', 4, 1000000.00,       NULL, 30.00, 'SENIOR_60_TO_80');

-- ── Step 4: FY 2024-25 OLD — SUPER_SENIOR_ABOVE_80 slabs ─────────────────────
INSERT INTO tax_slabs (financial_year, regime, slab_order, income_from, income_to, tax_rate_percent, age_category) VALUES
('2024-2025', 'OLD', 1,       0.00,  500000.00,  0.00, 'SUPER_SENIOR_ABOVE_80'),
('2024-2025', 'OLD', 2,  500000.00, 1000000.00, 20.00, 'SUPER_SENIOR_ABOVE_80'),
('2024-2025', 'OLD', 3, 1000000.00,       NULL, 30.00, 'SUPER_SENIOR_ABOVE_80');

-- ── Step 5: FY 2025-26 NEW regime ────────────────────────────────────────────
-- Slabs unchanged from FY 2024-25 (Budget 2025-26 kept new regime slabs same
-- then announced FY 2026-27 changes via Income-tax Act, 2025)
INSERT INTO tax_slabs (financial_year, regime, slab_order, income_from, income_to, tax_rate_percent, age_category) VALUES
('2025-2026', 'NEW', 1,       0.00,  300000.00,  0.00, 'ALL'),
('2025-2026', 'NEW', 2,  300000.00,  700000.00,  5.00, 'ALL'),
('2025-2026', 'NEW', 3,  700000.00, 1000000.00, 10.00, 'ALL'),
('2025-2026', 'NEW', 4, 1000000.00, 1200000.00, 15.00, 'ALL'),
('2025-2026', 'NEW', 5, 1200000.00, 1500000.00, 20.00, 'ALL'),
('2025-2026', 'NEW', 6, 1500000.00,       NULL, 30.00, 'ALL');

-- ── Step 6: FY 2025-26 OLD regime (same slabs as FY 2024-25) ─────────────────
INSERT INTO tax_slabs (financial_year, regime, slab_order, income_from, income_to, tax_rate_percent, age_category) VALUES
('2025-2026', 'OLD', 1,       0.00,  250000.00,  0.00, 'NORMAL_BELOW_60'),
('2025-2026', 'OLD', 2,  250000.00,  500000.00,  5.00, 'NORMAL_BELOW_60'),
('2025-2026', 'OLD', 3,  500000.00, 1000000.00, 20.00, 'NORMAL_BELOW_60'),
('2025-2026', 'OLD', 4, 1000000.00,       NULL, 30.00, 'NORMAL_BELOW_60'),

('2025-2026', 'OLD', 1,       0.00,  300000.00,  0.00, 'SENIOR_60_TO_80'),
('2025-2026', 'OLD', 2,  300000.00,  500000.00,  5.00, 'SENIOR_60_TO_80'),
('2025-2026', 'OLD', 3,  500000.00, 1000000.00, 20.00, 'SENIOR_60_TO_80'),
('2025-2026', 'OLD', 4, 1000000.00,       NULL, 30.00, 'SENIOR_60_TO_80'),

('2025-2026', 'OLD', 1,       0.00,  500000.00,  0.00, 'SUPER_SENIOR_ABOVE_80'),
('2025-2026', 'OLD', 2,  500000.00, 1000000.00, 20.00, 'SUPER_SENIOR_ABOVE_80'),
('2025-2026', 'OLD', 3, 1000000.00,       NULL, 30.00, 'SUPER_SENIOR_ABOVE_80');

-- ── Step 7: FY 2026-27 NEW regime ────────────────────────────────────────────
-- Source: Income-tax Act, 2025 (Section 115BAC restructured slabs, AY 2027-28)
-- PIB press release: https://pib.gov.in/PressReleasePage.aspx?PRID=2097025
INSERT INTO tax_slabs (financial_year, regime, slab_order, income_from, income_to, tax_rate_percent, age_category) VALUES
('2026-2027', 'NEW', 1,       0.00,  400000.00,  0.00, 'ALL'),
('2026-2027', 'NEW', 2,  400000.00,  800000.00,  5.00, 'ALL'),
('2026-2027', 'NEW', 3,  800000.00, 1200000.00, 10.00, 'ALL'),
('2026-2027', 'NEW', 4, 1200000.00, 1600000.00, 15.00, 'ALL'),
('2026-2027', 'NEW', 5, 1600000.00, 2000000.00, 20.00, 'ALL'),
('2026-2027', 'NEW', 6, 2000000.00, 2400000.00, 25.00, 'ALL'),
('2026-2027', 'NEW', 7, 2400000.00,       NULL, 30.00, 'ALL');

-- ── Step 8: FY 2026-27 OLD regime (unchanged from prior years) ───────────────
INSERT INTO tax_slabs (financial_year, regime, slab_order, income_from, income_to, tax_rate_percent, age_category) VALUES
('2026-2027', 'OLD', 1,       0.00,  250000.00,  0.00, 'NORMAL_BELOW_60'),
('2026-2027', 'OLD', 2,  250000.00,  500000.00,  5.00, 'NORMAL_BELOW_60'),
('2026-2027', 'OLD', 3,  500000.00, 1000000.00, 20.00, 'NORMAL_BELOW_60'),
('2026-2027', 'OLD', 4, 1000000.00,       NULL, 30.00, 'NORMAL_BELOW_60'),

('2026-2027', 'OLD', 1,       0.00,  300000.00,  0.00, 'SENIOR_60_TO_80'),
('2026-2027', 'OLD', 2,  300000.00,  500000.00,  5.00, 'SENIOR_60_TO_80'),
('2026-2027', 'OLD', 3,  500000.00, 1000000.00, 20.00, 'SENIOR_60_TO_80'),
('2026-2027', 'OLD', 4, 1000000.00,       NULL, 30.00, 'SENIOR_60_TO_80'),

('2026-2027', 'OLD', 1,       0.00,  500000.00,  0.00, 'SUPER_SENIOR_ABOVE_80'),
('2026-2027', 'OLD', 2,  500000.00, 1000000.00, 20.00, 'SUPER_SENIOR_ABOVE_80'),
('2026-2027', 'OLD', 3, 1000000.00,       NULL, 30.00, 'SUPER_SENIOR_ABOVE_80');
