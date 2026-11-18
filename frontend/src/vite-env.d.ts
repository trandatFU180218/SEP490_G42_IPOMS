/// <reference types="vite/client" />

interface ImportMetaEnv {
  readonly VITE_API_BASE_URL?: string
  /** Domains answered by the browser mock in development, e.g. "dealer,finance" or "all" (services/mockDomains.ts). */
  readonly VITE_MOCK_DOMAINS?: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
