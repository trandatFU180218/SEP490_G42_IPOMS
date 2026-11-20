/**
 * system_parameter (DB V11, UC-SA-13, GBR-SA-06): keys and seed values of docs/db/Migrate_V11.sql. The rules read the
 * current values here instead of hardcoding them. After sign-in the app loads the live values once
 * (domains/production/hooks/useSystemParams → setSystemParams); until then, and on the mock, the seed values apply.
 */
export const SYSTEM_PARAM_DEFAULTS = {
  MIN_CREDIT_LIMIT: 5_000_000,
  MAX_CREDIT_LIMIT: 500_000_000,
  DEFAULT_PAYMENT_TERM_DAYS: 30,
  CREDIT_WARNING_PERCENT: 80,
  MAX_DISCOUNT_PERCENT: 65,
  DUE_SOON_DAYS: 1,
  DUE_SOON_PAYMENT_DAYS: 5,
  LOGIN_LOCK_THRESHOLD: 5,
  LOGIN_LOCK_MINUTES: 15,
  STATION_IDLE_MINUTES: 5,
  DEFECT_RATE_TARGET_PERCENT: 5,
  DASHBOARD_ALERT_PERCENT: 10,
  DASHBOARD_ALERT_MIN_LENSES: 15,
  DASHBOARD_MIN_SAMPLE: 10,
  FACTORY_BANK_NAME: '',
  FACTORY_BANK_ACCOUNT_NO: '',
  FACTORY_BANK_ACCOUNT_NAME: '',
} as const

/** attachment.file_size ≤ 10485760 (DB V11 CHECK): ceiling of every upload; screens may set a lower limit. */
export const ATTACHMENT_MAX_BYTES = 10 * 1024 * 1024

export type SystemParamKey = keyof typeof SYSTEM_PARAM_DEFAULTS
type NumberParamKey = { [K in SystemParamKey]: (typeof SYSTEM_PARAM_DEFAULTS)[K] extends number ? K : never }[SystemParamKey]

const current: Record<string, string | number> = { ...SYSTEM_PARAM_DEFAULTS }

/** Store the values sent by GET /system-parameters (unknown keys are kept, e.g. DIA_MAX; invalid numbers keep the default). */
export function setSystemParams(rows: readonly { key: string; value: string }[]) {
  for (const { key, value } of rows) {
    const fallback = (SYSTEM_PARAM_DEFAULTS as Record<string, string | number>)[key]
    current[key] = typeof fallback === 'number' ? (Number.isFinite(Number(value)) && value.trim() !== '' ? Number(value) : fallback) : value
  }
}

export const systemParamNumber = (key: NumberParamKey): number => Number(current[key])
export const systemParamText = (key: SystemParamKey): string => String(current[key] ?? '')
/** Every current value, for the mock list endpoint. */
export const systemParamRows = () => Object.entries(current).map(([key, value]) => ({ key, value: String(value) }))
