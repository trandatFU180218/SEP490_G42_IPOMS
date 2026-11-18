import { HIGH_CYL_LIMITS, POWER_RANGES, powerRange, type DashboardLensGroup, type DashboardTab, type DateRange, type ProductAttribute } from '@/constants/dashboardRules'
import { YIELD_STAGE_CODES } from '@/constants/productionStatsRules'
import { systemParamNumber } from '@/constants/systemParams'
import { PRISM_BASE_CODES, formatPrism, prismBases, type PrismValues } from '@/utils/prism'
import type {
  Compared, DashboardBlanksResponse, DashboardMeta, DashboardOverviewResponse, DashboardProductsResponse, DashboardRxTechnicalResponse,
  DashboardSourceRow, NamedCount,
} from '@/types/dashboard'
import type { ProductionFigures, ProductionStatisticsResponse } from '@/types/report'
import { MockApiError, page, requireRole, type MockActor } from './mockShared'

/**
 * Dashboard demo dataset (file 00 §7, decision 16/11): a separate, FAKE data set generated from a fixed seed, so the figures
 * are the same on every reload and never match the order / JOB lists of the other mocks. Drill-down opens records of this
 * set only. One record = one order line of a pair (2 lenses) delivered on `date`.
 * GET /dashboard/{overview|products|blanks|rx-technical|sources}: DIRECTOR all; LAB_LEADER blanks, rx-technical and
 * their sources (decision 16/11, GBR-DR-01 per-account grant PENDING); others 403.
 */

interface MockRecord {
  id: number; date: string; orderCode: string; jobNo: string; dealerCode: string; group: DashboardLensGroup
  design: string; index: string; material: string; color: string; feature: string; coating: string
  pricePair: number; warrantyOrder: boolean
  sph: [number, number]; cyl: [number, number]; axis: [number | null, number | null]; add: number | null
  /** order_eye prism (V12): total + base components; one eye may combine a horizontal and a vertical direction. */
  prism: (PrismValues & { prism: number }) | null; tint: { type: 'SOLID' | 'GRADIENT'; density: number } | null
  mirror: boolean; overSpec: boolean; surcharge: boolean; smartThinOver: boolean
  defect: { eye: 'R' | 'L'; group: number; stage: string; disposition: 'REWORK' | 'REMAKE' } | null
  warranty: { result: 'APPROVED_FREE' | 'CHARGEABLE' | 'REJECTED'; labError: boolean } | null
  blank: { code: string; family: string; base: number; dia: number; add: number | null; brand: string } | null
}

/** mulberry32: small deterministic PRNG (fixed seed → fixed demo data). */
function random(seed: number) {
  let state = seed
  return () => { state |= 0; state = (state + 0x6d2b79f5) | 0; let t = Math.imul(state ^ (state >>> 15), 1 | state); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296 }
}
const FIRST_DATE = '2025-01-01'
const LAST_DATE = '2026-12-31'
/** Blank codes start being recorded on JOBs from this day (MSG-DR-02 demo). */
const FIRST_BLANK_DATE = '2025-03-01'
const DEFECT_GROUPS = ['Thiết kế', 'Sai thiết kế', 'Nhập sai đơn', 'Sai phôi', 'Mài (Surface)', 'Cứng (Hard coat)', 'Chống phản quang (AR)', 'Khác']
const STAGES = ['Surface (QC1)', 'Hard Coat', 'AR Coat', 'In tròng (QC2)']
const DESIGNS: Record<DashboardLensGroup, string[]> = { FF_PRO: ['FF Pro Wide', 'FF Pro Easy', 'FF Pro Office'], SV: ['Clear SV', 'Smart Thin', 'Kids Control'], BF: ['Flat-top 28'] }
const INDEXES = ['1.50', '1.56', '1.60', '1.67', '1.74']
const MATERIALS: Record<string, string> = { '1.50': 'CR-39', '1.56': 'Organic', '1.60': 'MR-8', '1.67': 'MR-7', '1.74': 'MR-174' }
const PRICE: Record<string, number> = { '1.50': 380_000, '1.56': 520_000, '1.60': 780_000, '1.67': 1_150_000, '1.74': 1_650_000 }
const COATINGS = ['Coat One', 'Super HMC', 'Blue Cut', 'Clean Pro']
const BRANDS = ['Sample Optical', 'Demo Lens Co', 'Alpha Blanks']
const pick = <T,>(rand: () => number, rows: readonly T[]) => rows[Math.floor(rand() * rows.length)]
const quarter = (value: number) => Math.round(value * 4) / 4

function build(): MockRecord[] {
  const rand = random(20261116)
  const records: MockRecord[] = []
  const day = new Date(`${FIRST_DATE}T00:00:00Z`); const end = new Date(`${LAST_DATE}T00:00:00Z`)
  const monthSeq: Record<string, number> = {}
  while (day <= end) {
    const date = day.toISOString().slice(0, 10)
    const weekday = day.getUTCDay()
    // Seasonal volume: more lines in Q4, fewer on Sundays.
    const volume = weekday === 0 ? 3 : 8 + Math.round(rand() * 5) + (day.getUTCMonth() >= 9 ? 2 : 0)
    for (let n = 0; n < volume; n++) {
      const roll = rand(); const group: DashboardLensGroup = roll < 0.35 ? 'FF_PRO' : roll < 0.85 ? 'SV' : 'BF'
      const design = pick(rand, DESIGNS[group]); const index = design === 'Smart Thin' ? pick(rand, ['1.67', '1.74']) : pick(rand, INDEXES)
      const feature = rand() < 0.12 ? 'Đổi màu' : rand() < 0.05 ? 'Phân cực' : 'Không'
      const color = feature === 'Phân cực' ? pick(rand, ['Xám', 'Nâu']) : rand() < 0.1 ? pick(rand, ['Xám', 'Nâu']) : 'Trong'
      const myopia = rand() < 0.82
      const sphOf = () => quarter(myopia ? -(rand() ** 1.6) * 12 : rand() * 5.5)
      const cylOf = () => (rand() < 0.35 ? 0 : -quarter(rand() ** 1.8 * 5))
      const cyl: [number, number] = [cylOf(), cylOf()]
      const add = group === 'SV' ? null : quarter(0.75 + rand() * 2.75)
      const month = date.slice(0, 7); monthSeq[month] = (monthSeq[month] ?? 0) + 1
      const dealer = `4100${1 + Math.floor(rand() * 8)}`
      // Hot spot for the alert table: FF Pro Wide × 1.74 and Smart Thin × 1.74 fail more often.
      const defectChance = (design === 'FF Pro Wide' && index === '1.74') || (design === 'Smart Thin' && index === '1.74') ? 0.24 : group === 'BF' ? 0.07 : 0.045
      const defect = rand() < defectChance ? { eye: rand() < 0.5 ? 'R' as const : 'L' as const, group: 1 + Math.floor((rand() ** 1.7) * 8),
        stage: pick(rand, STAGES), disposition: rand() < 0.6 ? 'REWORK' as const : 'REMAKE' as const } : null
      const warrantyRoll = rand()
      const warranty = warrantyRoll < 0.012 ? { result: pick(rand, ['APPROVED_FREE', 'APPROVED_FREE', 'CHARGEABLE', 'REJECTED'] as const), labError: rand() < 0.5 } : null
      const blankType = group === 'SV' ? 'SV' : group === 'BF' ? 'FT' : 'PAL'
      const base = group === 'SV' ? pick(rand, [0.5, 2, 4, 6, 8]) : pick(rand, [2, 4, 6])
      const dia = pick(rand, [60, 65, 70, 70, 70])
      records.push({
        id: records.length + 1, date, orderCode: `${dealer}-${date.slice(2, 4)}${date.slice(5, 7)}-${String(monthSeq[month]).padStart(3, '0')}`,
        jobNo: `J${date.slice(2, 4)}${date.slice(5, 7)}${String(monthSeq[month]).padStart(4, '0')}`, dealerCode: dealer, group, design, index,
        material: MATERIALS[index], color, feature, coating: pick(rand, COATINGS), pricePair: Math.round(PRICE[index] * (group === 'SV' ? 1 : 2.1) * (0.55 + rand() * 0.1) / 1000) * 1000,
        warrantyOrder: rand() < 0.02, sph: [sphOf(), sphOf()], cyl, axis: [cyl[0] ? 1 + Math.floor(rand() * 180) : null, cyl[1] ? 1 + Math.floor(rand() * 180) : null], add,
        prism: rand() < 0.05 ? prismOf(rand) : null,
        tint: rand() < 0.08 ? { type: rand() < 0.6 ? 'SOLID' : 'GRADIENT', density: pick(rand, [35, 50, 75, 80]) } : null,
        mirror: rand() < 0.03, overSpec: rand() < 0.03, surcharge: false, smartThinOver: design === 'Smart Thin' && rand() < 0.2,
        defect, warranty,
        blank: date >= FIRST_BLANK_DATE ? { code: `BL-${index.replace('.', '')}-${blankType}-B${base}${add ? `-A${Math.round(add * 100)}` : ''}-${dia}`, family: `${index} ${blankType}`,
          base, dia, add, brand: pick(rand, BRANDS) } : null,
      })
      const last = records[records.length - 1]; last.surcharge = last.overSpec && rand() < 0.67
    }
    day.setUTCDate(day.getUTCDate() + 1)
  }
  return records
}
let cache: MockRecord[] | null = null
const records = () => (cache ??= build())

const productName = (row: MockRecord) => `${row.design} ${row.index} ${row.coating}`
const lensesOf = (rows: MockRecord[]) => rows.length * 2
const defectsOf = (rows: MockRecord[]) => rows.filter(row => row.defect || row.warranty?.labError).length
const sum = (rows: MockRecord[], value: (row: MockRecord) => number) => rows.reduce((total, row) => total + value(row), 0)
const compared = (current: number, previous: number): Compared => ({ current, previous })
const sales = (rows: MockRecord[]) => rows.filter(row => !row.warrantyOrder)
/** Fake prism: one horizontal (B.I / B.O) or vertical (B.U / B.D) direction, sometimes both; total = vector sum. */
function prismOf(rand: () => number): PrismValues & { prism: number } {
  const horizontal = rand() < 0.75 ? pick(rand, [0.5, 1, 1.5, 2, 3]) : null
  const vertical = horizontal === null || rand() < 0.25 ? pick(rand, [0.5, 1, 1.5, 2]) : null
  const inward = rand() < 0.6; const up = rand() < 0.5
  return {
    prism: Math.round(Math.hypot(horizontal ?? 0, vertical ?? 0) * 4) / 4,
    prismBaseIn: inward ? horizontal : null, prismBaseOut: inward ? null : horizontal, prismBaseUp: up ? vertical : null, prismBaseDown: up ? null : vertical,
  }
}
/** One count per base direction (B.I / B.O / B.U / B.D, utils/prism): an order with two directions counts in both. */
function prismByBase(rows: MockRecord[]): NamedCount[] {
  return Object.values(PRISM_BASE_CODES).map(code => ({ key: code, name: code,
    count: rows.filter(row => row.prism && prismBases(row.prism).some(base => PRISM_BASE_CODES[base.key] === code)).length })).filter(row => row.count > 0)
}
const countBy = <K extends string>(rows: MockRecord[], key: (row: MockRecord) => K | null, name: (key: K) => string = key => key): NamedCount[] => {
  const counts = new Map<K, number>()
  for (const row of rows) { const value = key(row); if (value !== null) counts.set(value, (counts.get(value) ?? 0) + 1) }
  return [...counts.entries()].map(([key, count]) => ({ key, name: name(key), count })).sort((a, b) => a.key.localeCompare(b.key, 'vi', { numeric: true }))
}
const ATTRIBUTE: Record<ProductAttribute, (row: MockRecord) => string> = {
  LENS_TYPE: row => ({ FF_PRO: 'FF PRO', SV: 'SV', BF: 'BF' })[row.group], DESIGN: row => row.design, INDEX: row => row.index, MATERIAL: row => row.material,
  COLOR: row => row.color, FEATURE: row => row.feature, COATING: row => row.coating,
}

function filtered(range: DateRange, params: URLSearchParams) {
  const group = params.get('lensGroup')
  return records().filter(row => row.date >= range.from && row.date <= range.to && (!group || row.group === group))
}
function ranges(params: URLSearchParams) {
  const required = (name: string) => {
    const value = params.get(name)
    if (!value || !/^\d{4}-\d{2}-\d{2}$/.test(value)) throw new MockApiError(400, 'VALIDATION_FAILED', 'Invalid period.', [{ field: name, message: 'yyyy-MM-dd' }])
    return value
  }
  const period = { from: required('from'), to: required('to') }; const comparison = { from: required('compareFrom'), to: required('compareTo') }
  if (period.from > period.to || comparison.from > comparison.to) throw new MockApiError(400, 'VALIDATION_FAILED', 'The start date cannot be later than the end date.', [{ field: 'from', message: 'MSG-CM-39' }])
  return { period, comparison }
}
function meta(period: DateRange, comparison: DateRange, previous: MockRecord[]): DashboardMeta {
  return { period, comparison, comparisonHasData: previous.length > 0, thresholds: {
    defectTargetPercent: systemParamNumber('DEFECT_RATE_TARGET_PERCENT'), alertPercent: systemParamNumber('DASHBOARD_ALERT_PERCENT'),
    alertMinLenses: systemParamNumber('DASHBOARD_ALERT_MIN_LENSES'), minSample: systemParamNumber('DASHBOARD_MIN_SAMPLE') } }
}
/** Months of the trend: the last 12 months up to the end of the period. */
function trendMonths(to: string) {
  const [year, month] = to.split('-').map(Number)
  return Array.from({ length: 12 }, (_, offset) => { const date = new Date(Date.UTC(year, month - 12 + offset, 1)); return date.toISOString().slice(0, 7) })
}

function overview(params: URLSearchParams): DashboardOverviewResponse {
  const { period, comparison } = ranges(params)
  const current = filtered(period, params); const previous = filtered(comparison, params)
  const months = trendMonths(period.to); const all = records().filter(row => !params.get('lensGroup') || row.group === params.get('lensGroup'))
  const byMonth = (month: string) => all.filter(row => row.date.startsWith(month) && row.date <= period.to)
  const minLenses = systemParamNumber('DASHBOARD_ALERT_MIN_LENSES'); const alertPercent = systemParamNumber('DASHBOARD_ALERT_PERCENT')
  const combos = new Map<string, MockRecord[]>()
  for (const row of current) combos.set(`${row.design}|${row.index}`, [...(combos.get(`${row.design}|${row.index}`) ?? []), row])
  const designRevenue = new Map<string, number>()
  for (const row of sales(current)) designRevenue.set(row.design, (designRevenue.get(row.design) ?? 0) + row.pricePair)
  return {
    ...meta(period, comparison, previous),
    tiles: {
      lensesProduced: compared(lensesOf(current), lensesOf(previous)),
      revenue: compared(sum(sales(current), row => row.pricePair), sum(sales(previous), row => row.pricePair)),
      pairsDelivered: compared(sales(current).length, sales(previous).length),
      warrantyCases: compared(current.filter(row => row.warranty).length, previous.filter(row => row.warranty).length),
      defectiveLenses: compared(defectsOf(current), defectsOf(previous)),
    },
    warrantyByResult: countBy(current, row => row.warranty?.result ?? null),
    defectTrend: months.map(month => ({ month, lenses: lensesOf(byMonth(month)), defects: defectsOf(byMonth(month)) })),
    outputByGroup: months.map(month => {
      const rows = byMonth(month)
      return { month, FF_PRO: lensesOf(rows.filter(row => row.group === 'FF_PRO')), SV: lensesOf(rows.filter(row => row.group === 'SV')), BF: lensesOf(rows.filter(row => row.group === 'BF')) }
    }),
    defectGroups: countBy(current, row => (row.defect ? `G${row.defect.group}` : null), key => DEFECT_GROUPS[Number(key.slice(1)) - 1]),
    revenueByDesign: [...designRevenue.entries()].map(([design, revenue]) => ({ design, revenue })).sort((a, b) => b.revenue - a.revenue),
    alerts: [...combos.entries()].map(([key, rows]) => ({ design: key.split('|')[0], index: key.split('|')[1], lenses: lensesOf(rows), defects: defectsOf(rows) }))
      .filter(row => row.lenses >= minLenses && (row.defects / row.lenses) * 100 >= alertPercent).sort((a, b) => b.defects / b.lenses - a.defects / a.lenses),
  }
}

const attributeOf = (params: URLSearchParams, name: string, fallback: ProductAttribute): ProductAttribute => {
  const value = params.get(name) as ProductAttribute | null
  return value && value in ATTRIBUTE ? value : fallback
}
function products(params: URLSearchParams): DashboardProductsResponse {
  const { period, comparison } = ranges(params)
  const current = filtered(period, params); const previous = filtered(comparison, params)
  const attribute = attributeOf(params, 'attribute', 'DESIGN'); const x = attributeOf(params, 'heatX', 'INDEX'); const y = attributeOf(params, 'heatY', 'COATING')
  const values = [...new Set([...current, ...previous].map(ATTRIBUTE[attribute]))].sort()
  const rows = values.map(value => {
    const now = current.filter(row => ATTRIBUTE[attribute](row) === value); const before = previous.filter(row => ATTRIBUTE[attribute](row) === value)
    return { value, lensesSold: compared(lensesOf(now), lensesOf(before)), revenue: sum(sales(now), row => row.pricePair), pairs: sales(now).length,
      lenses: lensesOf(now), defects: defectsOf(now), warrantyCases: now.filter(row => row.warranty).length }
  }).sort((a, b) => b.lensesSold.current - a.lensesSold.current)
  const xValues = [...new Set(current.map(ATTRIBUTE[x]))].sort(); const yValues = [...new Set(current.map(ATTRIBUTE[y]))].sort()
  const cells = xValues.flatMap(xv => yValues.map(yv => {
    const inCell = current.filter(row => ATTRIBUTE[x](row) === xv && ATTRIBUTE[y](row) === yv)
    return { x: xv, y: yv, lenses: lensesOf(inCell), defects: defectsOf(inCell) }
  }))
  return { ...meta(period, comparison, previous), attribute, rows, heat: { x, y, xValues, yValues, cells } }
}

/** Blanks of a record: 2 lenses + 1 new blank per Remake (GBR-DR-06 bản 15). */
const blanksOf = (rows: MockRecord[]) => sum(rows.filter(row => row.blank), row => 2 + (row.defect?.disposition === 'REMAKE' ? 1 : 0))
const remakesOf = (rows: MockRecord[]) => rows.filter(row => row.blank && row.defect?.disposition === 'REMAKE').length
function blanks(params: URLSearchParams): DashboardBlanksResponse {
  const { period, comparison } = ranges(params)
  const current = filtered(period, params); const previous = filtered(comparison, params)
  const coded = current.filter(row => row.blank)
  const weighted = (key: (row: MockRecord) => string): NamedCount[] => {
    const counts = new Map<string, number>()
    for (const row of coded) counts.set(key(row), (counts.get(key(row)) ?? 0) + 2 + (row.defect?.disposition === 'REMAKE' ? 1 : 0))
    return [...counts.entries()].map(([name, count]) => ({ key: name, name, count })).sort((a, b) => a.key.localeCompare(b.key, 'en', { numeric: true }))
  }
  const indexBase = new Map<string, number>()
  for (const row of coded) { const key = `${row.index}|${row.blank?.base}`; indexBase.set(key, (indexBase.get(key) ?? 0) + 2 + (row.defect?.disposition === 'REMAKE' ? 1 : 0)) }
  const families = [...new Set(coded.map(row => row.blank?.family as string))].sort()
  return {
    ...meta(period, comparison, previous), firstBlankDate: FIRST_BLANK_DATE,
    tiles: { blanksUsed: compared(blanksOf(current), blanksOf(previous)), remakeBlanks: compared(remakesOf(current), remakesOf(previous)) },
    indexBase: [...indexBase.entries()].map(([key, count]) => ({ index: key.split('|')[0], base: key.split('|')[1], count })),
    byDia: weighted(row => String(row.blank?.dia)), byAdd: weighted(row => (row.blank?.add == null ? 'SV' : `+${row.blank.add.toFixed(2)}`)), byBrand: weighted(row => row.blank?.brand ?? '-'),
    lossByFamily: families.map(family => { const rows = coded.filter(row => row.blank?.family === family); return { family, used: blanksOf(rows), remake: remakesOf(rows) } }),
  }
}

const eyes = (rows: MockRecord[]) => rows.flatMap(row => [0, 1].map(eye => ({ row, sph: row.sph[eye], cyl: row.cyl[eye] })))
function rxTechnical(params: URLSearchParams): DashboardRxTechnicalResponse {
  const { period, comparison } = ranges(params)
  const current = filtered(period, params); const previous = filtered(comparison, params)
  const both = (count: (rows: MockRecord[]) => number) => compared(count(current), count(previous))
  return {
    ...meta(period, comparison, previous),
    orders: both(rows => new Set(rows.map(row => row.orderCode)).size), eyes: both(rows => rows.length * 2),
    powerByIndex: INDEXES.map(index => {
      const list = eyes(current.filter(row => row.index === index))
      return { index, eyes: list.length, ranges: Object.fromEntries(POWER_RANGES.map(range => [range, list.filter(eye => powerRange(eye.sph) === range).length])) as Record<(typeof POWER_RANGES)[number], number> }
    }),
    highCyl: INDEXES.map(index => {
      const list = eyes(current.filter(row => row.index === index))
      const [beyond2, beyond3, beyond4] = HIGH_CYL_LIMITS.map(limit => list.filter(eye => eye.cyl < limit).length)
      return { index, eyes: list.length, beyond2, beyond3, beyond4 }
    }),
    overSpec: { orders: both(rows => rows.filter(row => row.overSpec).length), surchargeOrders: both(rows => rows.filter(row => row.surcharge).length) },
    smartThin: { orders: both(rows => rows.filter(row => row.design === 'Smart Thin').length), overLimit: both(rows => rows.filter(row => row.smartThinOver).length) },
    prism: { orders: both(rows => rows.filter(row => row.prism).length), byPower: countBy(current, row => (row.prism ? row.prism.prism.toFixed(2) : null)),
      byBase: prismByBase(current) },
    tint: { orders: both(rows => rows.filter(row => row.tint).length), byType: countBy(current, row => row.tint?.type ?? null),
      byDensity: countBy(current, row => (row.tint ? `${row.tint.density}%` : null)) },
    specialCoatings: [
      { key: 'MIRROR', name: 'MIRROR', orders: both(rows => rows.filter(row => row.mirror).length) },
      { key: 'BLUE_RELAX_PHOTOCHROMIC', name: 'BLUE_RELAX_PHOTOCHROMIC', orders: both(rows => rows.filter(row => row.feature === 'Đổi màu' && row.coating === 'Blue Cut').length) },
      { key: 'POLARIZED', name: 'POLARIZED', orders: both(rows => rows.filter(row => row.feature === 'Phân cực').length) },
    ],
  }
}

/** Records behind a clicked figure (drill-down), same filters as the screen. */
function sources(params: URLSearchParams, actor: MockActor) {
  const screen = params.get('screen') as DashboardTab; const metric = params.get('metric') ?? ''; const key = params.get('key') ?? ''
  const from = params.get('from') ?? FIRST_DATE; const to = params.get('to') ?? LAST_DATE
  let rows = filtered({ from, to }, params)
  const attribute = attributeOf(params, 'attribute', 'DESIGN'); const x = attributeOf(params, 'heatX', 'INDEX'); const y = attributeOf(params, 'heatY', 'COATING')
  const test: Record<string, (row: MockRecord) => boolean> = {
    lenses: () => true, revenue: row => !row.warrantyOrder, warranty: row => !!row.warranty, defects: row => !!row.defect || !!row.warranty?.labError,
    month: row => row.date.startsWith(key.split('|')[0]) && (!key.split('|')[1] || row.group === key.split('|')[1]),
    defectMonth: row => row.date.startsWith(key) && (!!row.defect || !!row.warranty?.labError),
    defectGroup: row => `G${row.defect?.group}` === key, design: row => row.design === key && !row.warrantyOrder,
    alert: row => `${row.design}|${row.index}` === key && (!!row.defect || !!row.warranty?.labError),
    row: row => ATTRIBUTE[attribute](row) === key && (!!row.defect || !!row.warranty?.labError),
    cell: row => `${ATTRIBUTE[x](row)}|${ATTRIBUTE[y](row)}` === key && (!!row.defect || !!row.warranty?.labError),
    blanks: row => !!row.blank, remake: row => !!row.blank && row.defect?.disposition === 'REMAKE',
    indexBase: row => !!row.blank && `${row.index}|${row.blank.base}` === key, dia: row => String(row.blank?.dia) === key,
    add: row => !!row.blank && (row.blank.add == null ? 'SV' : `+${row.blank.add.toFixed(2)}`) === key, brand: row => row.blank?.brand === key,
    family: row => row.blank?.family === key,
    index: row => row.index === key, power: row => row.index === key.split('|')[0] && row.sph.some(value => powerRange(value) === key.split('|')[1]),
    cyl: row => row.index === key.split('|')[0] && row.cyl.some(value => value < Number(key.split('|')[1])),
    overSpec: row => row.overSpec, smartThin: row => row.design === 'Smart Thin', smartThinOver: row => row.smartThinOver,
    prism: row => !!row.prism && (!key || prismBases(row.prism).some(base => PRISM_BASE_CODES[base.key] === key) || row.prism.prism.toFixed(2) === key),
    tint: row => !!row.tint && (!key || row.tint.type === key || `${row.tint.density}%` === key),
    MIRROR: row => row.mirror, BLUE_RELAX_PHOTOCHROMIC: row => row.feature === 'Đổi màu' && row.coating === 'Blue Cut', POLARIZED: row => row.feature === 'Phân cực',
  }
  if (!test[metric]) throw new MockApiError(400, 'BAD_REQUEST', 'Unknown figure.')
  if (screen === 'blanks') rows = rows.filter(row => row.blank)
  rows = rows.filter(test[metric])
  const director = actor.roles.includes('DIRECTOR')
  const result: DashboardSourceRow[] = rows.map(row => {
    const eye = row.defect?.eye ?? null; const side = eye === 'L' ? 1 : 0
    return { id: row.id, date: row.date, orderCode: row.orderCode, jobNo: row.jobNo, dealerCode: row.dealerCode, product: productName(row), eye,
      sph: row.sph[side], cyl: row.cyl[side], axis: row.axis[side], add: row.add, prism: row.prism ? formatPrism(row.prism) : null,
      services: [row.tint ? `Nhuộm ${row.tint.type === 'SOLID' ? 'đều' : 'chuyển'} ${row.tint.density}%` : '', row.mirror ? 'Tráng gương' : ''].filter(Boolean),
      blankCode: row.blank?.code ?? null, index: row.index, base: row.blank?.base ?? null, dia: row.blank?.dia ?? null, brand: row.blank?.brand ?? null,
      defectGroup: row.defect ? DEFECT_GROUPS[row.defect.group - 1] : row.warranty?.labError ? 'Bảo hành (lỗi Lab)' : null, detectionStage: row.defect?.stage ?? null,
      disposition: row.defect?.disposition ?? null, amount: director && !row.warrantyOrder ? row.pricePair : null }
  }).sort((a, b) => b.date.localeCompare(a.date))
  return page(result, params)
}

// ---- Production Statistics (AC-13 bản 15, GBR-AC-12): a separate FAKE set of stage records -----------------------------

interface StageDef { id: number; code: string; name: string; seqNo: number; standard: number; batch: boolean; workers: number[] }
/** The 5 production stages of DB V11 (ids = production_stage.id); QC1 / QC2 are QC steps of stages 2 / 5 and give the yield. */
const STAT_STAGES: StageDef[] = [
  { id: 1, code: 'PREPARATION', name: 'Preparation', seqNo: 1, standard: 10, batch: false, workers: [201, 202] },
  { id: 2, code: 'SURFACE', name: 'Surface', seqNo: 2, standard: 40, batch: false, workers: [203, 204, 205] },
  { id: 3, code: 'HARD_COAT', name: 'Hard Coat', seqNo: 3, standard: 120, batch: true, workers: [206] },
  { id: 4, code: 'AR_COAT', name: 'AR Coat', seqNo: 4, standard: 180, batch: true, workers: [206, 207] },
  { id: 5, code: 'PRINTING_PACKING', name: 'Printing & Packing', seqNo: 5, standard: 15, batch: false, workers: [208, 209] },
]
/** QC inspectors of the fake set (qc_inspection.inspected_by). */
const STAT_QC: Record<number, [string, string]> = { 301: ['QC301', 'Lê Thị Kiểm Định'], 302: ['QC302', 'Ngô Văn Định'] }
const STAT_WORKERS: Record<number, [string, string]> = {
  201: ['WK201', 'Nguyễn Văn Bình'], 202: ['WK202', 'Trần Thị Cúc'], 203: ['WK203', 'Lê Văn Dũng'], 204: ['WK204', 'Phạm Thị Hoa'],
  205: ['WK205', 'Hoàng Văn Khải'], 206: ['WK206', 'Vũ Thị Lan'], 207: ['WK207', 'Đặng Văn Minh'], 208: ['WK208', 'Bùi Thị Ngọc'], 209: ['WK209', 'Đỗ Văn Phúc'],
}
interface StageRecord {
  id: number; date: string; jobNo: string; orderCode: string; stage: StageDef; employeeId: number; startedAt: string; finishedAt: string
  quantity: number; batchCode: string | null; qcResult: 'PASS' | 'FAIL' | null; remake: boolean; fast: boolean; actual: number
  /** stage_execution.status: STOPPED when the worker reported a defect (ng = reported eyes), then the stage runs again. */
  status: 'FINISHED' | 'STOPPED'; ng: number
  /** qc_inspection of the lenses after this stage (QC1 after Surface, QC2 after printing). */
  qcBy: number | null; checkpoint: 'QC1' | 'QC2' | null
}
const pad2 = (value: number) => String(value).padStart(2, '0')
const clock = (minutes: number) => `${pad2(Math.floor(minutes / 60) % 24)}:${pad2(Math.round(minutes) % 60)}`

function buildStageRecords(): StageRecord[] {
  const rand = random(20261117)
  const rows: StageRecord[] = []
  const day = new Date(`${FIRST_DATE}T00:00:00Z`); const end = new Date(`${LAST_DATE}T00:00:00Z`)
  let job = 0
  while (day <= end) {
    const date = day.toISOString().slice(0, 10)
    if (day.getUTCDay() !== 0) {
      const jobs = 9 + Math.round(rand() * 6) + (day.getUTCMonth() >= 9 ? 2 : 0)
      for (let n = 0; n < jobs; n++) {
        job++
        const remake = rand() < 0.04
        const jobNo = `LW-${500000 + job}`
        const orderCode = `4100${1 + (job % 8)}-${date.slice(2, 4)}${date.slice(5, 7)}-${pad2(job % 97)}`
        const withAr = rand() < 0.7
        let minute = 7 * 60 + 30 + Math.round(rand() * 120)
        for (const stage of STAT_STAGES) {
          if (stage.code === 'AR_COAT' && !withAr) continue
          const employeeId = pick(rand, stage.workers)
          const fast = rand() < 0.03
          const actual = Math.max(1, Math.round(stage.standard * (fast ? 0.3 + rand() * 0.15 : 0.75 + rand() * 0.55)))
          // Batch stages: one batch per stage, worker and half day.
          const batchCode = stage.batch ? `${stage.code === 'HARD_COAT' ? 'HC' : 'AR'}-${date.replace(/-/g, '')}-${employeeId}-${minute < 12 * 60 ? 'S' : 'C'}` : null
          // A worker report stops the execution (STOPPED, NG = reported eyes); the stage then runs again and finishes.
          if (!stage.batch && rand() < (employeeId === 204 ? 0.06 : 0.02)) {
            const stoppedAfter = Math.max(1, Math.round(actual * 0.4))
            rows.push({ id: rows.length + 1, date, jobNo, orderCode, stage, employeeId, startedAt: `${date}T${clock(minute)}:00`,
              finishedAt: `${date}T${clock(minute + stoppedAfter)}:00`, quantity: 2, batchCode, qcResult: null, remake, fast: false, actual: stoppedAfter,
              status: 'STOPPED', ng: rand() < 0.3 ? 2 : 1, qcBy: null, checkpoint: null })
            minute += stoppedAfter + 20
          }
          // Surface → QC1 and printing → QC2; one Surface worker fails more often (yield demo).
          const failChance = stage.code === 'SURFACE' ? (employeeId === 205 ? 0.11 : 0.05) : stage.code === 'PRINTING_PACKING' ? 0.02 : 0
          const qcResult = YIELD_STAGE_CODES.includes(stage.code) ? (rand() < failChance ? 'FAIL' as const : 'PASS' as const) : null
          rows.push({ id: rows.length + 1, date, jobNo, orderCode, stage, employeeId, startedAt: `${date}T${clock(minute)}:00`,
            finishedAt: `${date}T${clock(minute + actual)}:00`, quantity: 2, batchCode, qcResult, remake, fast, actual, status: 'FINISHED', ng: 0,
            qcBy: qcResult ? pick(rand, [301, 302]) : null, checkpoint: qcResult ? (stage.code === 'SURFACE' ? 'QC1' : 'QC2') : null })
          minute += actual + 5
        }
      }
    }
    day.setUTCDate(day.getUTCDate() + 1)
  }
  return rows
}
let stageCache: StageRecord[] | undefined
const stageRecords = () => (stageCache ??= buildStageRecords())
const total = (rows: StageRecord[], value: (row: StageRecord) => number) => rows.reduce((result, row) => result + value(row), 0)

/** KPI (chốt 17/11): output, time and fast scans from FINISHED executions only; NG from every execution, STOPPED included. */
function figuresOf(rows: StageRecord[]): ProductionFigures {
  const finished = rows.filter(row => row.status === 'FINISHED')
  const done = finished.filter(row => !row.remake)
  return {
    lenses: total(done.filter(row => !row.stage.batch), row => row.quantity),
    batches: new Set(done.filter(row => row.stage.batch).map(row => `${row.stage.id}:${row.batchCode}`)).size,
    remakes: total(finished.filter(row => row.remake), row => row.quantity),
    qcInspected: total(finished.filter(row => row.qcResult), row => row.quantity),
    qcPassedFirst: total(finished.filter(row => row.qcResult === 'PASS'), row => row.quantity),
    actualMinutes: total(finished, row => row.actual), standardMinutes: total(finished, row => row.stage.standard),
    fastScans: finished.filter(row => row.fast).length,
    ngQty: total(rows, row => row.ng),
    finishedLenses: total(done, row => row.quantity),
    // "Tròng sản xuất": lenses that passed QC2.
    produced: total(finished.filter(row => row.checkpoint === 'QC2' && row.qcResult === 'PASS'), row => row.quantity),
  }
}

/** QC productivity from the qc_inspection rows (one per lens and checkpoint) of the period, by inspector. */
function qcFiguresOf(rows: StageRecord[]) {
  const inspected = rows.filter(row => row.qcBy !== null)
  return {
    qc1: total(inspected.filter(row => row.checkpoint === 'QC1'), row => row.quantity), qc2: total(inspected.filter(row => row.checkpoint === 'QC2'), row => row.quantity),
    passed: total(inspected.filter(row => row.qcResult === 'PASS'), row => row.quantity), failed: total(inspected.filter(row => row.qcResult === 'FAIL'), row => row.quantity),
  }
}
const stageRefOf = (stage: StageDef) => ({ id: stage.id, stageCode: stage.code, stageName: stage.name, seqNo: stage.seqNo })

function statRows(range: DateRange, params: URLSearchParams) {
  const stageId = params.get('stageId'); const employeeId = params.get('employeeId')
  return stageRecords().filter(row => row.date >= range.from && row.date <= range.to
    && (!stageId || row.stage.id === Number(stageId)) && (!employeeId || row.employeeId === Number(employeeId)))
}

function productionStatistics(params: URLSearchParams): ProductionStatisticsResponse {
  const { period, comparison } = ranges(params)
  const current = statRows(period, params); const previous = statRows(comparison, params)
  const ids = [...new Set([...current, ...previous].map(row => row.employeeId))].sort((a, b) => a - b)
  const employees = ids.map(employeeId => {
    const mine = current.filter(row => row.employeeId === employeeId); const before = previous.filter(row => row.employeeId === employeeId)
    const stages = STAT_STAGES.filter(stage => [...mine, ...before].some(row => row.stage.id === stage.id)).map(stage => ({
      stage: stageRefOf(stage), unit: stage.batch ? 'BATCH' as const : 'LENS' as const,
      current: figuresOf(mine.filter(row => row.stage.id === stage.id)), previous: figuresOf(before.filter(row => row.stage.id === stage.id)),
    }))
    const [employeeCode, name] = STAT_WORKERS[employeeId]
    return { employeeId, employeeCode, name, current: figuresOf(mine), previous: figuresOf(before), stages }
  })
  // QC productivity ignores the employee filter (inspectors are not production workers) but follows the stage filter.
  const stageOnly = new URLSearchParams(params); stageOnly.delete('employeeId')
  const qcNow = statRows(period, stageOnly); const qcBefore = statRows(comparison, stageOnly)
  const qcInspectors = Object.entries(STAT_QC).map(([id, [employeeCode, name]]) => ({ employeeId: Number(id), employeeCode, name,
    current: qcFiguresOf(qcNow.filter(row => row.qcBy === Number(id))), previous: qcFiguresOf(qcBefore.filter(row => row.qcBy === Number(id))) }))
  return { period, comparison, comparisonHasData: previous.length > 0, totals: { current: figuresOf(current), previous: figuresOf(previous) }, employees, qcInspectors }
}

const SOURCE_FILTER: Record<string, (row: StageRecord) => boolean> = {
  output: row => row.status === 'FINISHED' && !row.remake, remakes: row => row.status === 'FINISHED' && row.remake, yield: row => row.qcResult !== null,
  time: row => row.status === 'FINISHED', fast: row => row.fast, ng: row => row.ng > 0, produced: row => row.checkpoint === 'QC2' && row.qcResult === 'PASS',
}
function productionSources(params: URLSearchParams) {
  const metric = params.get('metric') ?? ''
  if (!SOURCE_FILTER[metric]) throw new MockApiError(400, 'VALIDATION_FAILED', 'Unknown figure.', [{ field: 'metric', message: 'output, remakes, yield, time, fast, ng, produced' }])
  const rows = statRows({ from: params.get('from') ?? '', to: params.get('to') ?? '' }, params).filter(SOURCE_FILTER[metric])
    .sort((a, b) => b.finishedAt.localeCompare(a.finishedAt))
  return page(rows.map(row => ({ id: row.id, jobNo: row.jobNo, orderCode: row.orderCode, stage: stageRefOf(row.stage), employeeName: STAT_WORKERS[row.employeeId][1],
    startedAt: row.startedAt, finishedAt: row.finishedAt, quantity: row.quantity, batchCode: row.batchCode, qcResult: row.qcResult, remake: row.remake,
    fast: row.fast, actualMinutes: row.actual, standardMinutes: row.stage.standard, status: row.status, ngQty: row.ng })), params)
}

/** AC-13: Accountant and Director only (GBR-AC-12); others 403. */
function mockProductionStatistics(method: string | undefined, path: string, params: URLSearchParams, actor: MockActor): unknown {
  const match = /^\/reports\/production-statistics(\/sources)?$/.exec(path)
  if (method !== 'GET' || !match) return undefined
  requireRole(actor, 'ACCOUNTANT', 'DIRECTOR')
  return match[1] ? productionSources(params) : productionStatistics(params)
}

const LAB_TABS = new Set(['blanks', 'rx-technical'])
/** Returns the response data, or undefined when the request is not a dashboard / production statistics endpoint. */
export function mockAnalytics(method: string | undefined, path: string, params: URLSearchParams, actor: MockActor): unknown {
  const production = mockProductionStatistics(method, path, params, actor)
  if (production !== undefined) return production
  const match = /^\/dashboard\/(overview|products|blanks|rx-technical|sources)$/.exec(path)
  if (method !== 'GET' || !match) return undefined
  const screen = match[1] === 'sources' ? params.get('screen') ?? '' : match[1]
  // Decision 16/11: role only (no per-account grant yet). Lab Leader: Blanks + RX Technical; the Accountant: none (PENDING).
  if (LAB_TABS.has(screen)) requireRole(actor, 'DIRECTOR', 'LAB_LEADER'); else requireRole(actor, 'DIRECTOR')
  if (match[1] === 'overview') return overview(params)
  if (match[1] === 'products') return products(params)
  if (match[1] === 'blanks') return blanks(params)
  if (match[1] === 'rx-technical') return rxTechnical(params)
  return sources(params, actor)
}
