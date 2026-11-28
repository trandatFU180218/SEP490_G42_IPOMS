import { parseMockDomains, type MockDomain } from '@/services/mockDomains'

export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? '/api/v1'

// Explicit development mode only; production builds always use real APIs.
/** `npm run dev:mock`: the whole app on the browser mock (sign-in included). */
export const IS_MOCK_MODE = import.meta.env.DEV && import.meta.env.MODE === 'mock'
/**
 * Domains answered by the browser mock (development only): every domain in mock mode unless VITE_MOCK_DOMAINS narrows it;
 * with `npm run dev`, only the domains VITE_MOCK_DOMAINS lists (the others call the backend). docs/api-wiring-guide.md § Mock.
 */
export const MOCKED_DOMAINS: ReadonlySet<MockDomain> = import.meta.env.DEV ? parseMockDomains(import.meta.env.VITE_MOCK_DOMAINS, IS_MOCK_MODE) : new Set()
export const isMockedDomain = (domain: MockDomain) => MOCKED_DOMAINS.has(domain)
const STORAGE_PREFIX = IS_MOCK_MODE ? 'ipoms.mock' : 'ipoms'

/**
 * Forgotten password by e-mail link (UC-AU-06 proposed, BE-MISSING /auth/password-reset/*). Hidden for now (user 28/11): no
 * "Forgot password?" link and /forgot-password, /reset-password go back to the sign-in. Set to true to show it again.
 */
export const FORGOT_PASSWORD_ENABLED = false

export const API_TIMEOUT_MS = 30_000

export const STORAGE_KEYS = {
  ACCESS_TOKEN: `${STORAGE_PREFIX}.accessToken`,
  AUTH_USER: `${STORAGE_PREFIX}.authUser`,
  ACCESS_TOKEN_EXPIRES_AT: `${STORAGE_PREFIX}.accessTokenExpiresAt`,
  /** "1" when the user pinned the sidebar open on this device (UI preference only). */
  SIDEBAR_PINNED: `${STORAGE_PREFIX}.sidebarPinned`,
} as const
