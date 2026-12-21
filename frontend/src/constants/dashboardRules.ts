/**
 * Pure rules of the Director dashboard (UC-DR-01…04; file 00 §7; GBR-DR-02…07). No React, no API: the server computes the
 * figures, these functions only build the periods, compare two values and decide what the screen may show. Tested in
 * dashboardRules.test.ts; re-exported by domains/report/constants/dashboardPolicy.ts.
 */

/**
 * Period presets (DN A23: day, month, quarter, 6 months, year + custom range). No "week": GBR-DR-02 of Report 3 still lists
 * it; the business answer A23 does not (decision 16/11, Report 3 to be fixed).
 */
export const DASHBOARD_PERIODS = ['DAY', 'MONTH', 'QUARTER', 'HALF_YEAR', 'YEAR', 'CUSTOM'] as const
export type DashboardPeriod = (typeof DASHBOARD_PERIODS)[number]
/** Comparison (GBR-DR-02): previous period of the same length, same period last year, or a custom period. */
export const DASHBOARD_COMPARISONS = ['PREVIOUS', 'LAST_YEAR', 'CUSTOM'] as const
export type DashboardComparison = (typeof DASHBOARD_COMPARISONS)[number]
/** Tabs of the one /dashboard route (file 00 §7). */
export const DASHBOARD_TABS = ['overview', 'products', 'blanks', 'rx-technical'] as const
export type DashboardTab = (typeof DASHBOARD_TABS)[number]
/** Lens type filter (UC-DR-01 "lens type"): the lens groups of the stacked output chart. */
export const DASHBOARD_LENS_GROUPS = ['FF_PRO', 'SV', 'BF'] as const
export type DashboardLensGroup = (typeof DASHBOARD_LENS_GROUPS)[number]
/** Lens type code of the catalog → lens group (BE enum LensGroup). Only for labels: requests and drill-down keep the code. */
const LENS_TYPE_GROUP: Partial<Record<string, DashboardLensGroup>> = { PAL: 'FF_PRO', SV: 'SV', BF: 'BF' }
/** Group whose name is shown for a value of the product analytics; undefined = show the value itself. */
export const lensGroupOfValue = (attribute: ProductAttribute, value: string): DashboardLensGroup | undefined =>
  attribute === 'LENS_TYPE' ? LENS_TYPE_GROUP[value] : undefined
/** "View by" of the product analytics (GBR-DR-05). */
export const PRODUCT_ATTRIBUTES = ['LENS_TYPE', 'DESIGN', 'INDEX', 'MATERIAL', 'COLOR', 'FEATURE', 'COATING'] as const
export type ProductAttribute = (typeof PRODUCT_ATTRIBUTES)[number]

export interface DateRange { from: string; to: string }

const pad = (value: number) => String(value).padStart(2, '0')
const isoOf = (date: Date) => `${date.getUTCFullYear()}-${pad(date.getUTCMonth() + 1)}-${pad(date.getUTCDate())}`
const dateOf = (iso: string) => new Date(`${iso}T00:00:00Z`)
const addDays = (iso: string, days: number) => { const date = dateOf(iso); date.setUTCDate(date.getUTCDate() + days); return isoOf(date) }
/** Same calendar day `years` earlier; 29/02 becomes 28/02. */
const minusYears = (iso: string, years: number) => {
  const [year, month, day] = iso.split('-').map(Number)
  const last = new Date(Date.UTC(year - years, month, 0)).getUTCDate()
  return `${year - years}-${pad(month)}-${pad(Math.min(day, last))}`
}
/** Inclusive number of days of a range. */
export const rangeDays = (range: DateRange) => Math.round((dateOf(range.to).getTime() - dateOf(range.from).getTime()) / 86_400_000) + 1

/** Default period = current month (UC-DR-01 step 2), up to today. `today` is the factory date (yyyy-MM-dd). */
export function periodRange(preset: Exclude<DashboardPeriod, 'CUSTOM'>, today: string): DateRange {
  const [year, month] = today.split('-').map(Number)
  if (preset === 'DAY') return { from: today, to: today }
  if (preset === 'MONTH') return { from: `${year}-${pad(month)}-01`, to: today }
  if (preset === 'QUARTER') return { from: `${year}-${pad(Math.floor((month - 1) / 3) * 3 + 1)}-01`, to: today }
  if (preset === 'HALF_YEAR') return { from: `${year}-${month <= 6 ? '01' : '07'}-01`, to: today }
  return { from: `${year}-01-01`, to: today }
}

/** Comparison range (GBR-DR-02): the same number of days just before, or the same dates one year earlier. */
export function comparisonRange(period: DateRange, mode: Exclude<DashboardComparison, 'CUSTOM'>): DateRange {
  if (mode === 'LAST_YEAR') return { from: minusYears(period.from, 1), to: minusYears(period.to, 1) }
  const to = addDays(period.from, -1)
  return { from: addDays(to, -(rangeDays(period) - 1)), to }
}

/** i18n key ("reports") when a custom range is invalid (MSG-CM-39), else null. */
export function dashboardRangeError(range: Partial<DateRange>): string | null {
  if (!range.from || !range.to) return 'dashboard.validation.rangeRequired'
  if (range.from > range.to) return 'dashboard.validation.fromAfterTo'
  return null
}

export type ChangeKind = 'count' | 'amount' | 'rate'
export interface Change {
  /** period − comparison (percentage points for a rate). */
  difference: number
  /** % change = (period − comparison) / |comparison| × 100; null when not shown. */
  percent: number | null
  /** NEW: comparison = 0 and period ≠ 0; NONE: both 0 ("–"); UP / DOWN / FLAT otherwise. */
  label: 'NEW' | 'NONE' | 'UP' | 'DOWN' | 'FLAT'
}

/** GBR-DR-02: value, comparison, difference and % change; rates show only the difference in points. */
export function compareValues(current: number, previous: number, kind: ChangeKind = 'count'): Change {
  const difference = current - previous
  if (current === 0 && previous === 0) return { difference: 0, percent: null, label: 'NONE' }
  if (previous === 0 && kind !== 'rate') return { difference, percent: null, label: 'NEW' }
  const percent = kind === 'rate' ? null : (difference / Math.abs(previous)) * 100
  return { difference, percent, label: difference > 0 ? 'UP' : difference < 0 ? 'DOWN' : 'FLAT' }
}

/** Defect rate in % (1 decimal), or null when the group is below the minimum sample size (GBR-DR-04: show the count only). */
export function visibleRate(defects: number, lenses: number, minSample: number): number | null {
  if (lenses <= 0 || lenses < minSample) return null
  return Math.round((defects / lenses) * 1000) / 10
}

/** Alert table (GBR-DR-04): rate ≥ alert threshold and at least the minimum lenses (per quarter, server side). */
export const isAlert = (defects: number, lenses: number, alertPercent: number, minLenses: number) =>
  lenses >= minLenses && lenses > 0 && (defects / lenses) * 100 >= alertPercent

/** Pareto rows (file 00 §7: one axis): sorted by count, highest first, with the cumulative share in %. */
export function paretoRows<T extends { count: number }>(rows: readonly T[]): (T & { cumulativePercent: number })[] {
  const total = rows.reduce((sum, row) => sum + row.count, 0)
  let running = 0
  return [...rows].sort((a, b) => b.count - a.count).map(row => {
    running += row.count
    return { ...row, cumulativePercent: total ? Math.round((running / total) * 1000) / 10 : 0 }
  })
}

/**
 * Power ranges by SPH (GBR-DR-07). PENDING: GBR-DR-07 says "the ranges are system parameters" but DB V11 has no such key;
 * kept here as constants until BE adds them (question to BE). Myopia light 0.00…−2.00, moderate −2.25…−6.00, high
 * −6.25…−10.00, very high beyond −10.00; hyperopia +0.25…+3.00, high hyperopia beyond +3.00.
 */
export const POWER_RANGES = ['MYOPIA_LIGHT', 'MYOPIA_MODERATE', 'MYOPIA_HIGH', 'MYOPIA_VERY_HIGH', 'HYPEROPIA', 'HYPEROPIA_HIGH'] as const
export type PowerRange = (typeof POWER_RANGES)[number]
export function powerRange(sph: number): PowerRange {
  if (sph > 3) return 'HYPEROPIA_HIGH'
  if (sph > 0) return 'HYPEROPIA'
  if (sph >= -2) return 'MYOPIA_LIGHT'
  if (sph >= -6) return 'MYOPIA_MODERATE'
  if (sph >= -10) return 'MYOPIA_HIGH'
  return 'MYOPIA_VERY_HIGH'
}
/** High cylinder thresholds (GBR-DR-07): CYL beyond −2.00, −3.00, −4.00. PENDING: system parameters (see POWER_RANGES). */
export const HIGH_CYL_LIMITS = [-2, -3, -4] as const
/** Tint densities of the RX technical screen (UC-DR-04). PENDING: system parameters. */
export const TINT_DENSITIES = [35, 50, 75, 80] as const
export const TINT_TYPES = ['SOLID', 'GRADIENT'] as const
export const PRISM_BASES = ['BI', 'BO', 'BU', 'BD'] as const
export const SPECIAL_COATINGS = ['MIRROR', 'BLUE_RELAX_PHOTOCHROMIC', 'POLARIZED'] as const
