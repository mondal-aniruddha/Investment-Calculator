import { lazy, Suspense } from 'react'
import { Routes, Route, Navigate } from 'react-router'

import { ProtectedRoute } from '../features/auth/components/ProtectedRoute'

// Route-level lazy loading keeps the initial main bundle well under 250 kB
const HomePage = lazy(() => import('../features/home/pages/HomePage'))
const SipPage = lazy(() => import('../features/sip/pages/SipPage'))
const LoanPage = lazy(() => import('../features/loans/pages/LoanPage'))
const FixedIncomePage = lazy(() => import('../features/fixed-income/pages/FixedIncomePage'))
const MutualFundPage = lazy(() => import('../features/mutual-funds/pages/MutualFundPage'))
const PlanningPage = lazy(() => import('../features/planning/pages/PlanningPage'))
const OnboardingPage = lazy(() => import('../pages/OnboardingPage'))
const AboutPage = lazy(() => import('../pages/AboutPage'))
const LearnHubPage = lazy(() => import('../features/learn/pages/LearnHubPage'))
const ArticleDetailPage = lazy(() => import('../features/learn/pages/ArticleDetailPage'))
const GlossaryPage = lazy(() => import('../features/glossary/pages/GlossaryPage'))
const RoadmapPage = lazy(() => import('../pages/RoadmapPage'))
const PrivacyPage = lazy(() => import('../pages/PrivacyPage'))
const AskQueryPage = lazy(() => import('../pages/AskQueryPage'))
const AuthPage = lazy(() =>
  import('../features/auth/pages/AuthPage').then((m) => ({ default: m.AuthPage }))
)
const AccountPage = lazy(() =>
  import('../features/auth/pages/AccountPage').then((m) => ({ default: m.AccountPage }))
)
const BudgetPage = lazy(() => import('../features/beginner/pages/BudgetPage'))
const CreditCardPayoffPage = lazy(() => import('../features/beginner/pages/CreditCardPayoffPage'))
const EmergencyFundPage = lazy(() => import('../features/beginner/pages/EmergencyFundPage'))
const HomeLoanTaxPage = lazy(() => import('../features/beginner/pages/HomeLoanTaxPage'))

function RouteFallback() {
  return (
    <div
      className="container"
      style={{ padding: '48px 0', textAlign: 'center' }}
      role="status"
      aria-live="polite"
    >
      Loading…
    </div>
  )
}

export function AppRoutes({ setApiOnline }) {
  return (
    <Suspense fallback={<RouteFallback />}>
      <Routes>
        {/* ── Public pages ── */}
        <Route path="/" element={<HomePage setApiOnline={setApiOnline} />} />
        <Route path="/ask-query" element={<AskQueryPage setApiOnline={setApiOnline} />} />
        <Route path="/learn" element={<LearnHubPage />} />
        <Route path="/learn/:slug" element={<ArticleDetailPage />} />
        <Route path="/glossary" element={<GlossaryPage />} />
        <Route path="/roadmap" element={<RoadmapPage />} />
        <Route path="/privacy" element={<PrivacyPage />} />

        {/* Calculators & Planning */}
        <Route path="/sip" element={<SipPage setApiOnline={setApiOnline} />} />
        <Route path="/loan" element={<LoanPage setApiOnline={setApiOnline} />} />
        <Route path="/fixed" element={<FixedIncomePage setApiOnline={setApiOnline} />} />
        <Route path="/mutual" element={<MutualFundPage setApiOnline={setApiOnline} />} />
        <Route path="/planning" element={<PlanningPage setApiOnline={setApiOnline} />} />
        <Route path="/onboarding" element={<OnboardingPage />} />
        <Route path="/about" element={<AboutPage />} />
        <Route path="/login" element={<AuthPage initialMode="login" />} />
        <Route path="/register" element={<AuthPage initialMode="register" />} />

        {/* ── Beginner Calculators ── */}
        <Route path="/budget" element={<BudgetPage setApiOnline={setApiOnline} />} />
        <Route
          path="/credit-card-payoff"
          element={<CreditCardPayoffPage setApiOnline={setApiOnline} />}
        />
        <Route path="/emergency-fund" element={<EmergencyFundPage setApiOnline={setApiOnline} />} />
        <Route path="/home-loan-tax" element={<HomeLoanTaxPage setApiOnline={setApiOnline} />} />

        {/* ── Beginner Calculators ── */}
        <Route path="/budget" element={<BudgetPage setApiOnline={setApiOnline} />} />
        <Route
          path="/credit-card-payoff"
          element={<CreditCardPayoffPage setApiOnline={setApiOnline} />}
        />
        <Route path="/emergency-fund" element={<EmergencyFundPage setApiOnline={setApiOnline} />} />
        <Route path="/home-loan-tax" element={<HomeLoanTaxPage setApiOnline={setApiOnline} />} />

        {/* SEO clean URL aliases */}
        <Route path="/calculators/sip-calculator" element={<Navigate to="/sip" replace />} />
        <Route path="/calculators/loan-emi" element={<Navigate to="/loan" replace />} />
        <Route path="/calculators/tax-regime" element={<Navigate to="/planning" replace />} />

        {/* Legacy redirects */}
        <Route path="/education" element={<Navigate to="/glossary" replace />} />

        {/* ── Protected page ── */}
        <Route
          path="/account"
          element={
            <ProtectedRoute>
              <AccountPage />
            </ProtectedRoute>
          }
        />

        {/* Fallback */}
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </Suspense>
  )
}
