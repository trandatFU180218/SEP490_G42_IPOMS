export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? '/api/v1'

export const API_TIMEOUT_MS = 30_000

export const STORAGE_KEYS = {
  ACCESS_TOKEN: 'ipoms.accessToken',
  AUTH_USER: 'ipoms.authUser',
} as const
