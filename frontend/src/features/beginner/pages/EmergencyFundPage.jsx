/**
 * EmergencyFundPage — Emergency fund readiness calculator.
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
  SelectField,
  ErrorBox,
} from '../../../shared/components/ui/index'
import { calculateEmergencyFund } from '../api/beginnerApi'

const TIPS = [
  'Keep your emergency fund in a liquid instrument — sweep-in FD, liquid mutual fund, or a high-yield savings account.',
  'Build your emergency fund before aggressively investing in equity; a market dip can force you to sell at a loss otherwise.',
  'Freelancers and self-employed individuals should target 9–12 months of essentials, not the standard 3–6.',
]

const STABILITY_OPTIONS = [
  { value: 'STABLE_SALARIED', label: 'Stable Salaried (government / large private)' },
  { value: 'VARIABLE_SALARIED', label: 'Variable / Commission-based Salaried' },
  { value: 'SELF_EMPLOYED_FREELANCE', label: 'Self-Employed / Freelancer' },
]

const DEPENDENTS_OPTIONS = Array.from({ length: 11 }, (_, i) => ({
  value: String(i),
  label: String(i),
}))

function ReadinessMeter({ pct }) {
  const color = pct >= 100 ? '#22c55e' : pct >= 50 ? '#f59e0b' : '#ef4444'
  return (
    <div style={{ marginBottom: 'var(--space-3)' }}>
      <div
        style={{
          display: 'flex',
          justifyContent: 'space-between',
          fontSize: '0.85rem',
          marginBottom: 4,
        }}
      >
        <span>Readiness</span>
        <span style={{ color, fontWeight: 700 }}>{Number(pct).toFixed(1)}%</span>
      </div>
      <div style={{ background: 'var(--border)', borderRadius: 6, height: 12 }}>
        <div
          style={{
            width: `${Math.min(pct, 100)}%`,
            height: '100%',
            borderRadius: 6,
            background: color,
            transition: 'width 0.5s ease',
          }}
        />
      </div>
    </div>
  )
}

export default function EmergencyFundPage({ setApiOnline }) {
  const revealRef = useScrollReveal()
  const [form, setForm] = useState({
    monthlyEssentialExpenses: 40000,
    currentEmergencySavings: 60000,
    monthlySavingsCapacity: 5000,
    dependentsCount: 1,
    incomeStability: 'STABLE_SALARIED',
  })
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(null)
  const [result, setResult] = useState(null)

  const update = useCallback(
    (key) => (e) =>
      setForm((prev) => ({
        ...prev,
        [key]: key === 'incomeStability' ? e.target.value : Number(e.target.value),
      })),
    []
  )

  const handleSubmit = useCallback(
    async (e) => {
      e.preventDefault()
      setLoading(true)
      setError(null)
      try {
        const data = await calculateEmergencyFund(form)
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
        label="BEGINNER / SAFETY NET"
        title="Emergency Fund Calculator"
        subtitle="Find out how many months of expenses you should save as a safety net — and how close you already are to that target."
      />

      <div ref={revealRef} className="reveal">
        <CalculatorLayout>
          {/* ── Form ── */}
          <form onSubmit={handleSubmit} noValidate>
            <MoneyField
              label="Monthly Essential Expenses (₹)"
              value={form.monthlyEssentialExpenses}
              onChange={update('monthlyEssentialExpenses')}
              required
            />
            <MoneyField
              label="Current Emergency Savings (₹)"
              value={form.currentEmergencySavings}
              onChange={update('currentEmergencySavings')}
              required
            />
            <MoneyField
              label="Monthly Amount You Can Add to Fund (₹)"
              value={form.monthlySavingsCapacity}
              onChange={update('monthlySavingsCapacity')}
              required
            />
            <SelectField
              label="Number of Dependents"
              value={String(form.dependentsCount)}
              onChange={(e) =>
                setForm((prev) => ({ ...prev, dependentsCount: Number(e.target.value) }))
              }
              options={DEPENDENTS_OPTIONS}
            />
            <SelectField
              label="Income Stability"
              value={form.incomeStability}
              onChange={(e) => setForm((prev) => ({ ...prev, incomeStability: e.target.value }))}
              options={STABILITY_OPTIONS}
            />
            {error && <ErrorBox message={error} />}
            <SubmitButton loading={loading}>Calculate Target</SubmitButton>
          </form>

          {/* ── Results ── */}
          <div className="results-column">
            {result && (
              <div className="card" style={{ padding: 'var(--space-4)' }}>
                <h3 style={{ marginTop: 0 }}>Emergency Fund Status</h3>
                <ReadinessMeter pct={result.readinessPercent} />
                <div
                  style={{
                    display: 'grid',
                    gridTemplateColumns: '1fr 1fr',
                    gap: 'var(--space-2)',
                    marginBottom: 'var(--space-3)',
                  }}
                >
                  <div
                    style={{
                      textAlign: 'center',
                      padding: 'var(--space-2)',
                      background: 'var(--surface-alt)',
                      borderRadius: 8,
                    }}
                  >
                    <div style={{ fontSize: '1.4rem', fontWeight: 700 }}>
                      ₹{Number(result.targetAmount).toLocaleString('en-IN')}
                    </div>
                    <div style={{ fontSize: '0.78rem', color: 'var(--text-muted)' }}>
                      Target ({result.recommendedMonths} months)
                    </div>
                  </div>
                  <div
                    style={{
                      textAlign: 'center',
                      padding: 'var(--space-2)',
                      background: 'var(--surface-alt)',
                      borderRadius: 8,
                    }}
                  >
                    <div style={{ fontSize: '1.4rem', fontWeight: 700 }}>
                      {result.monthsToTarget > 0 ? `${result.monthsToTarget} mo` : '✓ Done'}
                    </div>
                    <div style={{ fontSize: '0.78rem', color: 'var(--text-muted)' }}>
                      {result.monthsToTarget > 0 ? 'Months to target' : 'Fully funded!'}
                    </div>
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
        <HowItWorks text="Recommended months = base months (6 for stable salaried, 7 for variable, 9 for self-employed) + number of dependents (capped at +3), capped at 12. Readiness % = current savings ÷ target × 100. Months to target = remaining shortfall ÷ monthly savings capacity." />
      </div>
    </>
  )
}
