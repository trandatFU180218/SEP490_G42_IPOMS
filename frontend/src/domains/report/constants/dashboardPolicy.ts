/** Dashboard rules of this domain: the pure functions live in constants/dashboardRules.ts (tested there). */
export * from '@/constants/dashboardRules'

/**
 * Categorical slots of the lens groups (validated reference palette, slots 1–3: blue, orange, aqua; fixed order, never
 * cycled). Text never wears these colours; the legend and the table carry the names.
 */
export const LENS_GROUP_COLOR = { FF_PRO: '#2a78d6', SV: '#eb6834', BF: '#1baf7a' } as const
/** Single series (sequential blue 450) and the recessive target line. */
export const SERIES_COLOR = '#2a78d6'
export const TARGET_COLOR = '#52514e'
/** Sequential blue ramp (100 → 650) for heat maps: magnitude only, light → dark. */
export const HEAT_RAMP = ['#cde2fb', '#9ec5f4', '#6da7ec', '#3987e5', '#256abf', '#184f95'] as const
/** Export of every chart / table (UC-DR-05) is Đợt 2: disabled button with a tooltip. */
export const DASHBOARD_EXPORT_ENABLED = false
/** Recessive axes and grid (thin, muted, no axis line), the same on every dashboard chart. */
export const AXIS = { tick: { fontSize: 12, fill: 'var(--muted-foreground)' }, tickLine: false, axisLine: false } as const
export const GRID = { stroke: 'var(--border)', vertical: false } as const
export const TOOLTIP = {
  cursor: { fill: 'var(--background)' },
  contentStyle: { borderRadius: 8, border: '1px solid var(--border)', fontSize: 12, boxShadow: 'none' },
  labelStyle: { color: 'var(--foreground)', fontWeight: 600 },
  itemStyle: { color: 'var(--foreground)' },
} as const

/** "2026-11" → "11/2026" (GBR-CM-22 order: month / year). */
export const monthLabel = (month: string) => `${month.slice(5, 7)}/${month.slice(0, 4)}`
