/**
 * HomeLoanTaxPage — Home loan tax benefit estimator (Old vs New Regime).
 */
import { useState, useCallback } from 'react'
import { useScrollReveal } from '../../../shared/hooks/useScrollReveal'
import {
  CalculatorLayout,
  CalcPageHeader,
  TipsCard,
  HowItWorks,
  SubmitButton,
  MoneyField,
  NumberField,
  ErrorBox,
} from '../../../shared/components/ui/index'
import { calculateHomeLoanTax } from '../api/beginnerApi'

const TIPS = [
  'Under the New Tax Regime (default from FY 2024-25), home-loan deductions under Sec 24(b) and 80C are not available for self-occupied property.',
  'The ₹2 lakh Sec 24(b) cap applies only to self-occupied property; for let-out, the full interest is deductible against rental income.',
  'If your total Old Regime deductions (80C + 24b + 80D + HRA…) exceed ~₹3.75L, the Old Regime is likely better — use the full Tax Calculator to compare.',
]

const RATE_OPTIONS = [
  { value: '5', label: '5% — Below ₹3L income' },
  { value: '10', label: '10% — Up to ₹7L (old regime)' },
  { value: '15', label: '15%' },
  { value: '20', label: '20% — Up to ₹10L' },
  { value: '30', label: '30% — Above ₹10L' },
]

export default function HomeLoanTaxPage({ setApiOnline }) {
  const revealRef = useScrollReveal()
  const [form, setForm] = useState({
    annualInterestPaid: 240000,
    annualPrincipalRepaid: 120000,
    other80CDeductions: 50000,
    selfOccupied: true,
    marginalTaxRatePercent: 30,
  })
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(null)
  const [result, setResult] = useState(null)

  const updateMoney = useCallback(
    (key) => (e) => setForm((prev) => ({ ...prev, [key]: Number(e.target.value) })),
    []
  )

  const handleSubmit = useCallback(
    async (e) => {
      e.preventDefault()
      setLoading(true)
      setError(null)
      try {
        const data = await calculateHomeLoanTax(form)
        setResult(data)
        if (setApiOnline) setApiOnline(true)
      } catch (err) {
        setError(err?.message || 'Calculation failed. Please try again.')
        if (setApiOnline) setApiOnline(false)
      } finally {
        setLoading(false)
      }
    },
    [form, setApiOnline]
  )

  return (
    <>
      <CalcPageHeader
        label="BEGINNER / TAX"
        title="Home Loan Tax Benefit"
        subtitle="Estimate your annual tax saving from home-loan deductions under the Old Tax Regime and see why the New Regime offers zero benefit for self-occupied property."
      />

      <div ref={revealRef} className="reveal">
        <CalculatorLayout>
          {/* ── Form ── */}
          <form onSubmit={handleSubmit} noValidate>
            <MoneyField
              label="Annual Home Loan Interest Paid (₹)"
              value={form.annualInterestPaid}
              onChange={updateMoney('annualInterestPaid')}
              required
            />
            <MoneyField
              label="Annual Principal Repaid (₹)"
              value={form.annualPrincipalRepaid}
              onChange={updateMoney('annualPrincipalRepaid')}
              required
            />
            <MoneyField
              label="Other Sec 80C Investments Already Made (EPF, PPF, ELSS…)"
              value={form.other80CDeductions}
              onChange={updateMoney('other80CDeductions')}
              required
            />

            {/* Property type toggle */}
            <div style={{ marginBottom: 'var(--space-3)' }}>
              <label style={{ display: 'block', marginBottom: 8, fontSize: '0.85rem' }}>
                Property Type
              </label>
              <div style={{ display: 'flex', gap: 'var(--space-2)' }}>
                {[true, false].map((val) => (
                  <button
                    key={String(val)}
                    type="button"
                    onClick={() => setForm((prev) => ({ ...prev, selfOccupied: val }))}
                    style={{
                      flex: 1,
                      padding: '8px',
                      borderRadius: 8,
                      border: `2px solid ${form.selfOccupied === val ? 'var(--accent)' : 'var(--border)'}`,
                      background: form.selfOccupied === val ? 'var(--accent)11' : 'var(--surface)',
                      cursor: 'pointer',
                      fontWeight: form.selfOccupied === val ? 700 : 400,
                      color: 'var(--text)',
                    }}
                  >
                    {val ? '🏠 Self-Occupied' : '🏢 Let-Out / Rented'}
                  </button>
                ))}
              </div>
            </div>

            {/* Tax rate */}
            <div style={{ marginBottom: 'var(--space-3)' }}>
              <label style={{ display: 'block', marginBottom: 4, fontSize: '0.85rem' }}>
                Marginal Tax Rate (Old Regime)
              </label>
              <select
                value={String(form.marginalTaxRatePercent)}
                onChange={(e) =>
                  setForm((prev) => ({ ...prev, marginalTaxRatePercent: Number(e.target.value) }))
                }
                style={{
                  width: '100%',
                  padding: '8px',
                  borderRadius: 6,
                  border: '1px solid var(--border)',
                  background: 'var(--surface)',
                  color: 'var(--text)',
                }}
              >
                {RATE_OPTIONS.map((o) => (
                  <option key={o.value} value={o.value}>
                    {o.label}
                  </option>
                ))}
              </select>
            </div>

            {error && <ErrorBox message={error} />}
            <SubmitButton loading={loading}>Calculate Tax Benefit</SubmitButton>
          </form>

          {/* ── Results ── */}
          <div className="results-column">
            {result && (
              <div className="card" style={{ padding: 'var(--space-4)' }}>
                <h3 style={{ marginTop: 0 }}>Tax Benefit Summary</h3>

                <div
                  style={{ display: 'grid', gap: 'var(--space-2)', marginBottom: 'var(--space-3)' }}
                >
                  <div
                    style={{
                      display: 'flex',
                      justifyContent: 'space-between',
                      padding: 'var(--space-2)',
                      background: 'var(--surface-alt)',
                      borderRadius: 8,
                    }}
                  >
                    <span>Sec 24(b) Interest Eligible</span>
                    <strong>
                      ₹{Number(result.eligibleSection24bInterest).toLocaleString('en-IN')}
                    </strong>
                  </div>
                  <div
                    style={{
                      display: 'flex',
                      justifyContent: 'space-between',
                      padding: 'var(--space-2)',
                      background: 'var(--surface-alt)',
                      borderRadius: 8,
                    }}
                  >
                    <span>Sec 80C Principal Eligible</span>
                    <strong>
                      ₹{Number(result.eligibleSection80cPrincipal).toLocaleString('en-IN')}
                    </strong>
                  </div>
                  <div
                    style={{
                      display: 'flex',
                      justifyContent: 'space-between',
                      padding: 'var(--space-2)',
                      background: '#22c55e11',
                      borderRadius: 8,
                      border: '1px solid #22c55e33',
                    }}
                  >
                    <span style={{ fontWeight: 700 }}>Old Regime Tax Saved</span>
                    <strong style={{ color: '#22c55e' }}>
                      ₹{Number(result.oldRegimeTaxSaved).toLocaleString('en-IN')}/yr
                    </strong>
                  </div>
                  <div
                    style={{
                      display: 'flex',
                      justifyContent: 'space-between',
                      padding: 'var(--space-2)',
                      background: '#ef444411',
                      borderRadius: 8,
                      border: '1px solid #ef444433',
                    }}
                  >
                    <span style={{ fontWeight: 700 }}>New Regime Tax Saved</span>
                    <strong style={{ color: '#ef4444' }}>₹0 (self-occupied)</strong>
                  </div>
                  <div
                    style={{
                      display: 'flex',
                      justifyContent: 'space-between',
                      padding: 'var(--space-2)',
                      background: 'var(--surface-alt)',
                      borderRadius: 8,
                    }}
                  >
                    <span>Effective Interest Cost (Old Regime)</span>
                    <strong>
                      ₹{Number(result.effectiveInterestCostOldRegime).toLocaleString('en-IN')}/yr
                    </strong>
                  </div>
                </div>

                <p style={{ fontSize: '0.9rem', color: 'var(--text-muted)' }}>{result.summary}</p>
                <ul style={{ paddingLeft: 'var(--space-3)', marginTop: 'var(--space-2)' }}>
                  {result.tips?.map((tip, i) => (
                    <li key={i} style={{ marginBottom: 'var(--space-1)', fontSize: '0.88rem' }}>
                      {tip}
                    </li>
                  ))}
                </ul>
                <p
                  style={{
                    fontSize: '0.78rem',
                    color: 'var(--text-muted)',
                    marginTop: 'var(--space-3)',
                    borderTop: '1px solid var(--border)',
                    paddingTop: 'var(--space-2)',
                  }}
                >
                  {result.disclaimer}
                </p>
              </div>
            )}
          </div>
        </CalculatorLayout>
      </div>

      <div style={{ marginTop: 'var(--space-4)' }}>
        <TipsCard tips={TIPS} />
        <HowItWorks text="Section 24(b): interest on self-occupied home loan is deductible up to ₹2 lakh/year. For let-out property, full interest is deductible. Section 80C: principal repayment eligible up to ₹1.5L minus other 80C contributions. Tax saved = eligible deductions × marginal rate × 1.04 (health & education cess). New Regime offers zero self-occupied deduction." />
      </div>
    </>
  )
}
