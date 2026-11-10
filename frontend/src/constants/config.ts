export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? '/api/v1'

// Explicit development mode only; production builds always use real APIs.
export const IS_MOCK_MODE = import.meta.env.DEV && import.meta.env.MODE === 'mock'
const STORAGE_PREFIX = IS_MOCK_MODE ? 'ipoms.mock' : 'ipoms'

export const API_TIMEOUT_MS = 30_000

export const STORAGE_KEYS = {
  ACCESS_TOKEN: `${STORAGE_PREFIX}.accessToken`,
  AUTH_USER: `${STORAGE_PREFIX}.authUser`,
  ACCESS_TOKEN_EXPIRES_AT: `${STORAGE_PREFIX}.accessTokenExpiresAt`,
  /** "1" when the user pinned the sidebar open on this device (UI preference only). */
  SIDEBAR_PINNED: `${STORAGE_PREFIX}.sidebarPinned`,
} as const
