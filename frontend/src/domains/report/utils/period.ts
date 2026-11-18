/** Reporting periods for production statistics (DN A23): day, month, quarter, year, or a custom range. */
export type PeriodPreset = 'DAY' | 'MONTH' | 'QUARTER' | 'YEAR' | 'CUSTOM'

/** UC-LL-11 step 5.2: a custom range may span at most 12 months. */
export const MAX_RANGE_MONTHS = 12

const iso = (date: Date) => new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh' }).format(date)

/** Today in factory time (Asia/Ho_Chi_Minh), yyyy-MM-dd. */
export function todayIso(): string {
  return iso(new Date())
}

/** The current day / month / quarter / year containing `reference` (yyyy-MM-dd), up to that day. */
export function presetRange(preset: Exclude<PeriodPreset, 'CUSTOM'>, reference = todayIso()): { from: string; to: string } {
  const [year, month] = reference.split('-').map(Number)
  const pad = (value: number) => String(value).padStart(2, '0')
  if (preset === 'DAY') return { from: reference, to: reference }
  if (preset === 'MONTH') return { from: `${year}-${pad(month)}-01`, to: reference }
  if (preset === 'QUARTER') return { from: `${year}-${pad(Math.floor((month - 1) / 3) * 3 + 1)}-01`, to: reference }
  return { from: `${year}-01-01`, to: reference }
}

/** i18n key ("reports") of why the range is invalid, or null. */
export function rangeError(from: string, to: string): string | null {
  if (!from || !to) return 'workerStats.validation.rangeRequired'
  if (from > to) return 'workerStats.validation.fromAfterTo'
  const limit = new Date(`${from}T00:00:00`)
  limit.setMonth(limit.getMonth() + MAX_RANGE_MONTHS)
  if (new Date(`${to}T00:00:00`) > limit) return 'workerStats.validation.tooLong'
  return null
}
