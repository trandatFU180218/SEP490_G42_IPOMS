/**
 * Mock per domain (docs/api-wiring-guide.md § Mock). A request goes to the browser mock when its domain is mocked, to the
 * real backend otherwise:
 * - `npm run dev:mock` (mode mock): every domain, unless VITE_MOCK_DOMAINS lists some.
 * - `npm run dev` + VITE_MOCK_DOMAINS=dealer,finance (.env.local): only those domains, the others call the backend.
 * - production build: never (the mock code is not even bundled).
 * Domain names = folders of src/domains (where the service function lives).
 */
export const MOCK_DOMAINS = ['auth', 'account', 'catalog', 'dealer', 'finance', 'order', 'production', 'quality', 'report', 'warranty'] as const
export type MockDomain = (typeof MOCK_DOMAINS)[number]

/** Path (without /api/v1) → domain of its service function. First match wins: specific paths before their resource. */
const ROUTES: readonly [RegExp, MockDomain][] = [
  [/^\/auth(\/|$)/, 'auth'],
  [/^\/(users|roles|permissions|employees)(\/|$)/, 'account'],
  [/^\/catalog\/(dealer-tiers)(\/|$)/, 'dealer'],
  [/^\/catalog\/order-priorities(\/|$)/, 'order'],
  [/^\/catalog\/(defect-codes|defect-groups)(\/|$)/, 'quality'],
  [/^\/catalog\/(production-stages|reason-categories)(\/|$)/, 'production'],
  [/^\/(catalog|price-lists)(\/|$)/, 'catalog'],
  [/^\/(dealers|branches)(\/|$)/, 'dealer'],
  [/^\/(payment-requests|credit-requests|approval-requests|settings\/factory-bank-account)(\/|$)/, 'finance'],
  [/^\/rx-orders\/\d+\/warranty-tickets(\/|$)/, 'warranty'],
  [/^\/rx-orders\/\d+\/(production-setup|release|waiting-blank|cannot-produce|cancel|restore|ready-to-delivery)(\/|$)/, 'production'],
  [/^\/rx-orders(\/|$)/, 'order'],
  [/^\/(jobs\/\d+\/defect-reports|defect-reports)(\/|$)/, 'quality'],
  [/^\/(jobs|blanks|process-logs|production-stages|production-steps|production-routes|system-parameters)(\/|$)/, 'production'],
  [/^\/reports(\/|$)/, 'report'],
  [/^\/(warranty-requests|warranty-tickets)(\/|$)/, 'warranty'],
]

export function mockDomainOf(path: string): MockDomain | null {
  const clean = path.replace(/^https?:\/\/[^/]+/, '').replace(/^\/api\/v1/, '').split('?')[0]
  return ROUTES.find(([pattern]) => pattern.test(clean))?.[1] ?? null
}

/** Parse VITE_MOCK_DOMAINS ("dealer,finance", "all", or empty). Unknown names are ignored. */
export function parseMockDomains(value: string | undefined, allByDefault: boolean): ReadonlySet<MockDomain> {
  const names = (value ?? '').split(',').map(name => name.trim().toLowerCase()).filter(Boolean)
  if (!names.length) return new Set(allByDefault ? MOCK_DOMAINS : [])
  if (names.includes('all')) return new Set(MOCK_DOMAINS)
  return new Set(MOCK_DOMAINS.filter(domain => names.includes(domain)))
}
