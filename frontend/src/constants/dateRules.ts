/**
 * Dates and times of the factory (DB V11, NFR 2.6). Every DATETIME column holds Vietnam time (Asia/Ho_Chi_Minh, UTC+7,
 * no daylight saving) without a zone, e.g. "2026-11-13T10:20:00"; DATE columns are "yyyy-MM-dd" (delivered_date,
 * expected_date, received_date...). Never cut a UTC ISO string to get a day.
 */
export const FACTORY_TIME_ZONE = 'Asia/Ho_Chi_Minh'
const FACTORY_OFFSET = '+07:00'
const HAS_ZONE = /(Z|[+-]\d{2}:?\d{2})$/i
const DATE_ONLY = /^\d{4}-\d{2}-\d{2}$/
const DAY = new Intl.DateTimeFormat('en-CA', { timeZone: FACTORY_TIME_ZONE, year: 'numeric', month: '2-digit', day: '2-digit' })

/**
 * Instant of a value sent by the backend: a DATETIME without zone is Vietnam time whatever the browser zone; a DATE is
 * midnight in Vietnam; a string with a zone (mock data) or a Date / epoch is used as is.
 */
export function parseFactoryDateTime(value: string | number | Date): Date {
  if (value instanceof Date || typeof value === 'number') return new Date(value)
  const text = value.trim()
  if (DATE_ONLY.test(text)) return new Date(`${text}T00:00:00${FACTORY_OFFSET}`)
  return new Date(HAS_ZONE.test(text) ? text : `${text.replace(' ', 'T')}${FACTORY_OFFSET}`)
}

/** Factory calendar day (yyyy-MM-dd) of a DATETIME / DATE / instant. A plain yyyy-MM-dd is already a factory day. */
export const factoryDate = (value: string | number | Date) => typeof value === 'string' && DATE_ONLY.test(value) ? value : DAY.format(parseFactoryDateTime(value))

/** Today in the factory calendar. */
export const factoryToday = () => factoryDate(new Date())

/** Calendar arithmetic on factory days (yyyy-MM-dd), independent of the browser zone. */
export function addFactoryDays(date: string, days: number): string {
  const value = new Date(`${factoryDate(date)}T00:00:00Z`)
  value.setUTCDate(value.getUTCDate() + days)
  return value.toISOString().slice(0, 10)
}

/** Whole calendar days from `from` to `to` (factory days). */
export const factoryDaysBetween = (from: string, to: string) =>
  Math.round((Date.parse(`${factoryDate(to)}T00:00:00Z`) - Date.parse(`${factoryDate(from)}T00:00:00Z`)) / 86_400_000)

const DATE_TIME = new Intl.DateTimeFormat('en-CA', {
  timeZone: FACTORY_TIME_ZONE, year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', second: '2-digit', hourCycle: 'h23',
})
/** DATETIME as the backend sends it (LocalDateTime): Vietnam time without zone, "yyyy-MM-ddTHH:mm:ss". */
export function factoryDateTime(value: string | number | Date = new Date()): string {
  const part = Object.fromEntries(DATE_TIME.formatToParts(parseFactoryDateTime(value)).map(item => [item.type, item.value]))
  return `${part.year}-${part.month}-${part.day}T${part.hour}:${part.minute}:${part.second}`
}

/** yyMM of the factory month (order / request codes). */
export const factoryYearMonth = (value: string | number | Date = new Date()) => factoryDate(value).slice(2, 7).replace('-', '')
