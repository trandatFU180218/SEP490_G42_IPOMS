/**
 * Production Statistics (AC-13 bản 15, Accountant + Director; GBR-AC-12): periods, comparison and the figures derived from
 * the counts sent by the server. Unit tests: productionStatsRules.test.ts.
 */
import { comparisonRange, type DateRange } from './dashboardRules'

/** AC-13 bản 15: day / week / month / quarter / year / custom (week stays here, unlike the dashboard, GBR-AC-12). */
export const STATS_PERIODS = ['DAY', 'WEEK', 'MONTH', 'QUARTER', 'YEAR', 'CUSTOM'] as const
export type StatsPeriod = (typeof STATS_PERIODS)[number]
/** Previous period or the same period last year (GBR-AC-12). */
export const STATS_COMPARISONS = ['PREVIOUS', 'LAST_YEAR'] as const
export type StatsComparison = (typeof STATS_COMPARISONS)[number]

/** The 5 production stages of DB V11 (production_stage); QC1 / QC2 are QC steps of stages 2 / 5, never a stage. */
export const MAIN_STAGE_CODES = ['PREPARATION', 'SURFACE', 'HARD_COAT', 'AR_COAT', 'PRINTING_PACKING'] as const
/** Stages whose first QC result counts as first-pass yield: Surface → QC1, Printing & Packing (printing) → QC2. */
export const YIELD_STAGE_CODES: readonly string[] = ['SURFACE', 'PRINTING_PACKING']

const pad = (value: number) => String(value).padStart(2, '0')
const iso = (date: Date) => `${date.getUTCFullYear()}-${pad(date.getUTCMonth() + 1)}-${pad(date.getUTCDate())}`
const at = (value: string) => new Date(`${value}T00:00:00Z`)
const lastDay = (year: number, month: number) => new Date(Date.UTC(year, month, 0)).getUTCDate()
const shiftDays = (value: string, days: number) => { const date = at(value); date.setUTCDate(date.getUTCDate() + days); return iso(date) }

/**
 * The last complete period before `today` (AC-13: default = previous month). DAY = yesterday, WEEK = last Monday–Sunday,
 * MONTH / QUARTER / YEAR = the previous calendar month / quarter / year. PENDING: DN chưa nói có cần "kỳ hiện tại tới hôm nay".
 */
export function statsPeriodRange(preset: Exclude<StatsPeriod, 'CUSTOM'>, today: string): DateRange {
  const [year, month] = today.split('-').map(Number)
  if (preset === 'DAY') { const day = shiftDays(today, -1); return { from: day, to: day } }
  if (preset === 'WEEK') {
    const weekday = (at(today).getUTCDay() + 6) % 7
    const thisMonday = shiftDays(today, -weekday)
    return { from: shiftDays(thisMonday, -7), to: shiftDays(thisMonday, -1) }
  }
  if (preset === 'MONTH') {
    const [y, m] = month === 1 ? [year - 1, 12] : [year, month - 1]
    return { from: `${y}-${pad(m)}-01`, to: `${y}-${pad(m)}-${pad(lastDay(y, m))}` }
  }
  if (preset === 'QUARTER') {
    const start = Math.floor((month - 1) / 3) * 3 + 1
    const [y, m] = start === 1 ? [year - 1, 10] : [year, start - 3]
    return { from: `${y}-${pad(m)}-01`, to: `${y}-${pad(m + 2)}-${pad(lastDay(y, m + 2))}` }
  }
  return { from: `${year - 1}-01-01`, to: `${year - 1}-12-31` }
}

/**
 * Comparison range: PREVIOUS = the calendar period just before for a preset (previous month for a month), the same number
 * of days just before for a custom range; LAST_YEAR = the same dates one year earlier.
 */
export function statsComparisonRange(period: DateRange, preset: StatsPeriod, mode: StatsComparison): DateRange {
  if (mode === 'LAST_YEAR' || preset === 'CUSTOM' || preset === 'DAY' || preset === 'WEEK') return comparisonRange(period, mode)
  const previousEnd = shiftDays(period.from, -1)
  const [year, month] = previousEnd.split('-').map(Number)
  const months = preset === 'MONTH' ? 1 : preset === 'QUARTER' ? 3 : 12
  const startMonth = month - months + 1
  const [y, m] = startMonth >= 1 ? [year, startMonth] : [year - 1, startMonth + 12]
  return { from: `${y}-${pad(m)}-01`, to: previousEnd }
}

/** First-pass QC yield in % (passed at the first inspection / inspected, GBR-AC-12), or null when nothing was inspected. */
export const firstPassYield = (passed: number, inspected: number): number | null => inspected > 0 ? (passed / inspected) * 100 : null

/**
 * Defect rate in % of a worker × stage (chốt 17/11): NG of every stage execution (STOPPED ones included, ng_qty = eyes the
 * worker reported) over the lenses handled = lenses of FINISHED executions + NG. null when nothing was handled.
 */
export const defectRate = (ng: number, finishedLenses: number): number | null => finishedLenses + ng > 0 ? (ng / (finishedLenses + ng)) * 100 : null

/** Actual time as % of the standard time (100 = on standard, lower = faster), or null without a standard. */
export const timeVsStandard = (actualMinutes: number, standardMinutes: number): number | null =>
  standardMinutes > 0 ? (actualMinutes / standardMinutes) * 100 : null
