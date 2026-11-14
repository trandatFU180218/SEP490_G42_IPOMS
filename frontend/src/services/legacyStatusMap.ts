/**
 * TODO(BE-V11): temporary bridge while the backend still uses the order status codes before DB V11
 * (backend OrderStatusCode: WAITING, RETURN, REJECT, WAITING_FOR_PROCESS). The FE uses the V11 codes of `order_status`
 * (docs/db/Migrate_V11.sql). Delete this file and its two calls in apiClient once the backend is on V11.
 * Always by code, never by numeric id: the old ids 1–13 differ from the V11 seed.
 */
const LEGACY_TO_V11: Readonly<Record<string, string>> = {
  WAITING: 'PENDING',
  RETURN: 'RETURNED',
  REJECT: 'REJECTED',
  WAITING_FOR_PROCESS: 'READY_FOR_PRODUCTION',
}
const V11_TO_LEGACY: Readonly<Record<string, string>> = {
  RETURNED: 'RETURN',
  REJECTED: 'REJECT',
  READY_FOR_PRODUCTION: 'WAITING_FOR_PROCESS',
}
/** Response fields that hold an order status code. */
const STATUS_KEYS = new Set(['status', 'orderStatus', 'statusCode', 'fromStatus', 'toStatus', 'previousStatus'])
/** Only the order endpoints take order status filters (other resources have their own REJECTED etc.). */
const ORDER_URL = /^\/?rx-orders(\/|$|\?)/

/** Response body: legacy order status codes → V11 (only in status fields, any depth). */
export function legacyToV11<T>(value: T): T {
  if (Array.isArray(value)) return value.map(item => legacyToV11(item)) as T
  if (!value || typeof value !== 'object') return value
  const out: Record<string, unknown> = {}
  for (const [key, item] of Object.entries(value as Record<string, unknown>)) {
    out[key] = STATUS_KEYS.has(key) && typeof item === 'string' && item in LEGACY_TO_V11 ? LEGACY_TO_V11[item] : legacyToV11(item)
  }
  return out as T
}

/** Request params of the order endpoints: V11 status filters → legacy codes (`status`, `statusCodes` comma list). */
export function v11ParamsToLegacy(url: string | undefined, params: unknown): unknown {
  if (!url || !ORDER_URL.test(url) || !params || typeof params !== 'object') return params
  const out = { ...(params as Record<string, unknown>) }
  const map = (code: string) => V11_TO_LEGACY[code] ?? code
  if (typeof out.status === 'string') out.status = map(out.status)
  if (typeof out.statusCodes === 'string') out.statusCodes = out.statusCodes.split(',').map(map).join(',')
  return out
}
