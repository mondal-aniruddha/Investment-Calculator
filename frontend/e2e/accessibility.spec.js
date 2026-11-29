/**
 * accessibility.spec.js — WCAG 2.2 AA automated checks using axe-core/playwright.
 *
 * Tests the key public pages for accessibility violations.
 * Run alongside the main Playwright suite: `npx playwright test`.
 */
import { test, expect } from '@playwright/test'
import AxeBuilder from '@axe-core/playwright'

const PUBLIC_ROUTES = [
  { path: '/', name: 'Home' },
  { path: '/sip', name: 'SIP Calculator' },
  { path: '/loan', name: 'Loan Calculator' },
  { path: '/learn', name: 'Learn Hub' },
  { path: '/glossary', name: 'Glossary' },
  { path: '/budget', name: 'Budget Analyser' },
  { path: '/emergency-fund', name: 'Emergency Fund' },
]

for (const { path, name } of PUBLIC_ROUTES) {
  test(`${name} (${path}) has no WCAG 2.2 AA violations`, async ({ page }) => {
    await page.goto(path)
    // Wait for the lazy-loaded page to hydrate
    await page.waitForLoadState('networkidle')

    const results = await new AxeBuilder({ page })
      .withTags(['wcag2a', 'wcag2aa', 'wcag22aa'])
      .exclude('#HW') // exclude any third-party widgets
      .analyze()

    // Log violation details on failure for easier debugging
    if (results.violations.length > 0) {
      console.error(
        `\nAccessibility violations on ${path}:\n`,
        JSON.stringify(results.violations.map((v) => ({
          id: v.id,
          impact: v.impact,
          description: v.description,
          nodes: v.nodes.map((n) => n.target),
        })), null, 2)
      )
    }

    expect(results.violations).toEqual([])
  })
}
