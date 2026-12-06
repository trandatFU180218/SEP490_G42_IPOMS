
export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? '/api/v1'

const STORAGE_PREFIX = 'ipoms'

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
