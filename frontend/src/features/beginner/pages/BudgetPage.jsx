/**
 * BudgetPage — 50/30/20 Monthly Budget Analyser.
 */
import { useState, useCallback } from 'react'
import { useCalculator } from '../../../shared/hooks/useCalculator'
import { useScrollReveal } from '../../../shared/hooks/useScrollReveal'
import {
  CalculatorLayout,
  CalcPageHeader,
  TipsCard,
  HowItWorks,
  SubmitButton,
  MoneyField,
  ErrorBox,
} from '../../../shared/components/ui/index'
import { calculateBudget } from '../api/beginnerApi'

const TIPS = [
  'Automate your savings transfer on salary day — pay yourself first before discretionary spending.',
  'If needs exceed 50%, look at rent, EMIs, or utility contracts — these have more leverage than small daily cuts.',
  'Surplus months are the best time to build your emergency fund to 6 months of essentials.',
]

const INITIAL = {
  monthlyIncome: 80000,
  essentialExpenses: 35000,
  discretionaryExpenses: 20000,
  savingsAndInvestments: 16000,
}

function StatusBadge({ status }) {
  const color = status === 'SURPLUS' ? '#22c55e' : status === 'DEFICIT' ? '#ef4444' : '#f59e0b'
  return (
    <span
      style={{
        display: 'inline-block',
        padding: '2px 10px',
        borderRadius: 20,
        background: color + '22',
        color,
        fontWeight: 700,
        fontSize: '0.85rem',
        border: `1px solid ${color}44`,
      }}
    >
      {status}
    </span>
  )
}

function BudgetBar({ label, actual, recommended, pct }) {
  const over = actual > recommended
  return (
    <div style={{ marginBottom: 'var(--space-2)' }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.85rem' }}>
        <span>{label}</span>
        <span style={{ color: over ? '#ef4444' : 'var(--text-muted)' }}>
          {pct?.toFixed(1)}% (₹{Number(actual).toLocaleString('en-IN')})
        </span>
      </div>
      <div style={{ background: 'var(--border)', borderRadius: 4, height: 8, marginTop: 4 }}>
        <div
          style={{
            width: `${Math.min(pct ?? 0, 100)}%`,
            height: '100%',
            borderRadius: 4,
            background: over ? '#ef4444' : '#22c55e',
            transition: 'width 0.4s ease',
          }}
        />
      </div>
    </div>
  )
}

export default function BudgetPage({ setApiOnline }) {
  const calc = useCalculator(setApiOnline)
  const revealRef = useScrollReveal()
  const [form, setForm] = useState(INITIAL)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(null)
  const [result, setResult] = useState(null)

  const update = useCallback(
    (key) => (e) => setForm((prev) => ({ ...prev, [key]: Number(e.target.value) })),
    []
  )

  const handleSubmit = useCallback(
    async (e) => {
      e.preventDefault()
      setLoading(true)
      setError(null)
      try {
        const data = await calculateBudget(form)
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

  // suppress unused warning — calc used for future scenarios integration
  void calc

  return (
    <>
      <CalcPageHeader
        label="BEGINNER / BUDGETING"
        title="50/30/20 Budget Analyser"
        subtitle="See how your monthly income maps to essential needs, discretionary wants, and savings — and get actionable tips to reach the 50/30/20 benchmark."
      />

      <div ref={revealRef} className="reveal">
        <CalculatorLayout>
          {/* ── Form ── */}
          <form onSubmit={handleSubmit} noValidate>
            <MoneyField
              label="Monthly Income (after tax)"
              value={form.monthlyIncome}
              onChange={update('monthlyIncome')}
              required
            />
            <MoneyField
              label="Essential Expenses (rent, EMI, groceries, utilities)"
              value={form.essentialExpenses}
              onChange={update('essentialExpenses')}
              required
            />
            <MoneyField
              label="Discretionary Spending (dining, travel, subscriptions)"
              value={form.discretionaryExpenses}
              onChange={update('discretionaryExpenses')}
              required
            />
            <MoneyField
              label="Savings & Investments (SIP, RD, EPF, PPF…)"
              value={form.savingsAndInvestments}
              onChange={update('savingsAndInvestments')}
              required
            />
            {error && <ErrorBox message={error} />}
            <SubmitButton loading={loading}>Analyse Budget</SubmitButton>
          </form>

          {/* ── Results ── */}
          <div className="results-column">
            {result && (
              <div className="card" style={{ padding: 'var(--space-4)' }}>
                <div
                  style={{
                    display: 'flex',
                    alignItems: 'center',
                    gap: 'var(--space-2)',
                    marginBottom: 'var(--space-3)',
                  }}
                >
                  <h3 style={{ margin: 0 }}>Budget Summary</h3>
                  <StatusBadge status={result.status} />
                </div>
                <BudgetBar
                  label="Needs (target ≤ 50%)"
                  actual={form.essentialExpenses}
                  recommended={result.recommendedNeeds}
                  pct={result.needsPercent}
                />
                <BudgetBar
                  label="Wants (target ≤ 30%)"
                  actual={form.discretionaryExpenses}
                  recommended={result.recommendedWants}
                  pct={result.wantsPercent}
                />
                <BudgetBar
                  label="Savings (target ≥ 20%)"
                  actual={form.savingsAndInvestments}
                  recommended={result.recommendedSavings}
                  pct={result.savingsPercent}
                />
                <p
                  style={{
                    marginTop: 'var(--space-3)',
                    fontSize: '0.9rem',
                    color: 'var(--text-muted)',
                  }}
                >
                  {result.summary}
                </p>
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
        <HowItWorks text="Your income is split across three buckets. The 50/30/20 rule (Elizabeth Warren, All Your Worth) suggests 50% for essential needs, 30% for discretionary wants, and at least 20% for savings. The backend computes your actual percentages and flags surplus, balanced, or deficit status." />
      </div>
    </>
  )
}
