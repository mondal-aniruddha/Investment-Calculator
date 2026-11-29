/**
 * CreditCardPayoffPage — Min-due trap vs Avalanche vs Snowball payoff strategies.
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
import { calculateCreditCardPayoff } from '../api/beginnerApi'

const TIPS = [
  'Paying only the minimum due on a 36% APR card can trap you in debt for years — most payment covers only interest.',
  'Avalanche (highest interest first) saves the most rupees in total interest paid.',
  'Snowball (smallest balance first) gives quick wins that keep you motivated; the difference is usually small vs Avalanche.',
]

const INITIAL_CARD = {
  name: '',
  balance: 50000,
  annualInterestRatePercent: 36,
  minimumDuePercent: 5,
}

function StrategyRow({ label, outcome, highlight }) {
  return (
    <div
      style={{
        display: 'flex',
        justifyContent: 'space-between',
        padding: 'var(--space-2)',
        borderRadius: 8,
        background: highlight ? 'var(--accent)11' : 'transparent',
        border: highlight ? '1px solid var(--accent)33' : '1px solid transparent',
        marginBottom: 'var(--space-1)',
      }}
    >
      <span style={{ fontWeight: highlight ? 700 : 400 }}>{label}</span>
      <span>
        {outcome.monthsToPayoff} months · ₹
        {Number(outcome.totalInterestPaid).toLocaleString('en-IN')} interest
        {outcome.cappedAtLimit && ' ⚠️'}
      </span>
    </div>
  )
}

export default function CreditCardPayoffPage({ setApiOnline }) {
  const revealRef = useScrollReveal()
  const [cards, setCards] = useState([{ ...INITIAL_CARD }])
  const [fixedPayment, setFixedPayment] = useState(4000)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(null)
  const [result, setResult] = useState(null)

  const updateCard = useCallback(
    (idx, key) => (e) => {
      setCards((prev) => {
        const next = [...prev]
        next[idx] = {
          ...next[idx],
          [key]: key === 'name' ? e.target.value : Number(e.target.value),
        }
        return next
      })
    },
    []
  )

  const addCard = useCallback(() => setCards((prev) => [...prev, { ...INITIAL_CARD }]), [])
  const removeCard = useCallback((idx) => setCards((prev) => prev.filter((_, i) => i !== idx)), [])

  const handleSubmit = useCallback(
    async (e) => {
      e.preventDefault()
      setLoading(true)
      setError(null)
      try {
        const data = await calculateCreditCardPayoff({ cards, fixedMonthlyPayment: fixedPayment })
        setResult(data)
        if (setApiOnline) setApiOnline(true)
      } catch (err) {
        setError(err?.message || 'Calculation failed. Please try again.')
        if (setApiOnline) setApiOnline(false)
      } finally {
        setLoading(false)
      }
    },
    [cards, fixedPayment, setApiOnline]
  )

  return (
    <>
      <CalcPageHeader
        label="BEGINNER / DEBT"
        title="Credit Card Payoff Planner"
        subtitle="Discover how much interest you lose by paying only the minimum due, and how much Avalanche or Snowball repayment can save you."
      />

      <div ref={revealRef} className="reveal">
        <CalculatorLayout>
          {/* ── Form ── */}
          <form onSubmit={handleSubmit} noValidate>
            {cards.map((card, idx) => (
              <div
                key={idx}
                className="card"
                style={{ padding: 'var(--space-3)', marginBottom: 'var(--space-3)' }}
              >
                <div
                  style={{
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'center',
                    marginBottom: 'var(--space-2)',
                  }}
                >
                  <strong>Card {idx + 1}</strong>
                  {cards.length > 1 && (
                    <button
                      type="button"
                      onClick={() => removeCard(idx)}
                      style={{
                        background: 'none',
                        border: 'none',
                        cursor: 'pointer',
                        color: '#ef4444',
                      }}
                      aria-label={`Remove card ${idx + 1}`}
                    >
                      ✕ Remove
                    </button>
                  )}
                </div>
                <div style={{ marginBottom: 'var(--space-2)' }}>
                  <label style={{ display: 'block', marginBottom: 4, fontSize: '0.85rem' }}>
                    Card Name (optional)
                  </label>
                  <input
                    type="text"
                    value={card.name}
                    onChange={updateCard(idx, 'name')}
                    placeholder="e.g. HDFC Regalia"
                    style={{
                      width: '100%',
                      padding: '8px',
                      borderRadius: 6,
                      border: '1px solid var(--border)',
                      background: 'var(--surface)',
                      color: 'var(--text)',
                    }}
                  />
                </div>
                <MoneyField
                  label="Outstanding Balance (₹)"
                  value={card.balance}
                  onChange={updateCard(idx, 'balance')}
                  required
                />
                <NumberField
                  label="Annual Interest Rate (%)"
                  value={card.annualInterestRatePercent}
                  onChange={updateCard(idx, 'annualInterestRatePercent')}
                  min={0}
                  max={100}
                  step={0.5}
                  required
                />
                <NumberField
                  label="Minimum Due % (default 5%)"
                  value={card.minimumDuePercent}
                  onChange={updateCard(idx, 'minimumDuePercent')}
                  min={1}
                  max={100}
                  step={0.5}
                />
              </div>
            ))}

            <button
              type="button"
              onClick={addCard}
              style={{
                marginBottom: 'var(--space-3)',
                background: 'none',
                border: '1px dashed var(--border)',
                borderRadius: 8,
                padding: '8px 16px',
                cursor: 'pointer',
                color: 'var(--text-muted)',
                width: '100%',
              }}
            >
              + Add another card
            </button>

            <MoneyField
              label="Fixed Monthly Payment Budget (₹)"
              value={fixedPayment}
              onChange={(e) => setFixedPayment(Number(e.target.value))}
              required
            />

            {error && <ErrorBox message={error} />}
            <SubmitButton loading={loading}>Compare Strategies</SubmitButton>
          </form>

          {/* ── Results ── */}
          <div className="results-column">
            {result && (
              <div className="card" style={{ padding: 'var(--space-4)' }}>
                <h3 style={{ marginTop: 0 }}>Payoff Comparison</h3>
                <p
                  style={{
                    fontSize: '0.88rem',
                    color: 'var(--text-muted)',
                    marginBottom: 'var(--space-3)',
                  }}
                >
                  Total balance: ₹{Number(result.totalBalance).toLocaleString('en-IN')}
                </p>
                <StrategyRow label="🔴 Minimum Due (trap)" outcome={result.minimumDueTrap} />
                <StrategyRow
                  label="🟢 Avalanche (highest APR first)"
                  outcome={result.avalanche}
                  highlight={result.recommendedStrategy === 'AVALANCHE'}
                />
                <StrategyRow
                  label="🔵 Snowball (smallest balance first)"
                  outcome={result.snowball}
                  highlight={result.recommendedStrategy === 'SNOWBALL'}
                />
                <div
                  style={{
                    marginTop: 'var(--space-3)',
                    padding: 'var(--space-2)',
                    background: '#22c55e11',
                    borderRadius: 8,
                    border: '1px solid #22c55e33',
                  }}
                >
                  <strong>
                    You save ₹
                    {Number(result.interestSavedAvalancheVsMinimum).toLocaleString('en-IN')}{' '}
                  </strong>
                  and {result.monthsSavedAvalancheVsMinimum} months by using Avalanche vs. minimum
                  due.
                </div>
                <p
                  style={{
                    marginTop: 'var(--space-3)',
                    fontSize: '0.88rem',
                    color: 'var(--text-muted)',
                  }}
                >
                  {result.summary}
                </p>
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
        <HowItWorks text="Minimum-due simulation: each month's payment covers interest first, so principal barely shrinks. Avalanche: a fixed budget is applied to the highest-APR card first; freed cash rolls down. Snowball: targets the smallest balance first for psychological quick wins. All simulations use compound monthly interest (APR ÷ 12)." />
      </div>
    </>
  )
}
