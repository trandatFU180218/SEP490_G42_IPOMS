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
  [/^\/catalog\/(defect-codes|defect-groups)(\/|$)/, 'quality'],
  [/^\/catalog\/(production-stages|reason-categories)(\/|$)/, 'production'],
  [/^\/(catalog|price-lists|lens-products|additional-services)(\/|$)/, 'catalog'],
  [/^\/(dealers|branches)(\/|$)/, 'dealer'],
  [/^\/(payment-requests|credit-requests|approval-requests|settings\/factory-bank-account)(\/|$)/, 'finance'],
  [/^\/rx-orders\/\d+\/warranty-tickets(\/|$)/, 'warranty'],
  [/^\/rx-orders\/\d+\/(production-setup|release|waiting-blank|cannot-produce|cancel|restore|ready-to-delivery)(\/|$)/, 'production'],
  [/^\/rx-orders(\/|$)/, 'order'],
  [/^\/(jobs\/\d+\/defect-reports|defect-reports)(\/|$)/, 'quality'],
  [/^\/(jobs|blanks|process-logs|production-stages|production-steps|system-parameters)(\/|$)/, 'production'],
  [/^\/(reports|dashboard)(\/|$)/, 'report'],
  [/^\/(warranty-requests|warranty-tickets)(\/|$)/, 'warranty'],
]

/**
 * Paths of an already wired domain that the backend has not built yet (BE-MISSING on their service function). They stay on the
 * browser mock in development even when their domain calls the backend, so the screens around them keep working. Remove a
 * line when the backend adds the endpoint. A line with a method only covers that method (the backend has the other ones).
 * - Order (wired 17/11): CS actions, recall, resubmission of a returned order, export, deliveries of an order.
 * - Finance (wired 21/11 on develop 3abe8a3): Sales cancelling a payment request, creating a credit limit / discount request.
 * - Account (17/11, the BE only has GET /employees): accounts, roles, permissions, creating / editing an employee.
 * - Report (17/11, the BE only has GET /reports/worker-statistics): production statistics, dashboards.
 */
const BE_MISSING: readonly (RegExp | { method: string; pattern: RegExp })[] = [
  // Order (BE 3abe8a3 has resubmit, recall-requests, reject and the recall decision): CS receive / return, deliveries, export.
  /^\/rx-orders\/\d+\/(receive|return|deliveries)(\/|$)/,
  /^\/rx-orders\/export$/,
  // Finance (wired 21/11 on develop 3abe8a3): Sales cancelling a payment request, creating a credit limit / discount request.
  /^\/payment-requests\/\d+\/cancel$/,
  { method: 'POST', pattern: /^\/credit-requests$/ },
  { method: 'POST', pattern: /^\/approval-requests$/ },
  // Warranty (21/11, develop 3abe8a3): only the QC / Lab Leader part is wired (list, detail, qc-verification, release). The
  // BE has no cancel / update / old lens / quote / dealer response / physical lens request, and the tickets and the CS / Sales
  // actions are not checked against the BE yet (TODO: wire with their owners).
  /^\/warranty-tickets(\/|$)/,
  /^\/rx-orders\/\d+\/warranty-tickets$/,
  { method: 'POST', pattern: /^\/warranty-requests$/ },
  /^\/warranty-requests\/\d+\/(cancel|accept|reject|old-lens\/(sent-back|received)|quote|dealer-response|request-physical-lens)$/,
  { method: 'PUT', pattern: /^\/warranty-requests\/\d+$/ },
]
const cleanPath = (path: string) => path.replace(/^https?:\/\/[^/]+/, '').replace(/^\/api\/v1/, '').split('?')[0]
/** True for a request of BE_MISSING (always answered by the mock in development). method: HTTP method, any case. */
export const isBeMissingPath = (path: string, method = 'GET') => {
  const clean = cleanPath(path)
  return BE_MISSING.some(entry => entry instanceof RegExp ? entry.test(clean) : entry.method === method.toUpperCase() && entry.pattern.test(clean))
}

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
