import { HIGH_CYL_LIMITS, POWER_RANGES, powerRange, type DashboardLensGroup, type DashboardTab, type DateRange, type ProductAttribute } from '@/constants/dashboardRules'
import { systemParamNumber } from '@/constants/systemParams'
import type {
  Compared, DashboardBlanksResponse, DashboardMeta, DashboardOverviewResponse, DashboardProductsResponse, DashboardRxTechnicalResponse,
  DashboardSourceRow, NamedCount,
} from '@/types/dashboard'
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
  prism: { power: number; base: 'BI' | 'BO' | 'BU' | 'BD' } | null; tint: { type: 'SOLID' | 'GRADIENT'; density: number } | null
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
        prism: rand() < 0.05 ? { power: pick(rand, [0.5, 1, 1.5, 2, 3]), base: pick(rand, ['BI', 'BO', 'BU', 'BD'] as const) } : null,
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
    prism: { orders: both(rows => rows.filter(row => row.prism).length), byPower: countBy(current, row => (row.prism ? row.prism.power.toFixed(2) : null)),
      byBase: countBy(current, row => row.prism?.base ?? null) },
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
    prism: row => !!row.prism && (!key || row.prism.base === key || row.prism.power.toFixed(2) === key),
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
      sph: row.sph[side], cyl: row.cyl[side], axis: row.axis[side], add: row.add, prism: row.prism ? `${row.prism.power.toFixed(2)} ${row.prism.base}` : null,
      services: [row.tint ? `Nhuộm ${row.tint.type === 'SOLID' ? 'đều' : 'chuyển'} ${row.tint.density}%` : '', row.mirror ? 'Tráng gương' : ''].filter(Boolean),
      blankCode: row.blank?.code ?? null, index: row.index, base: row.blank?.base ?? null, dia: row.blank?.dia ?? null, brand: row.blank?.brand ?? null,
      defectGroup: row.defect ? DEFECT_GROUPS[row.defect.group - 1] : row.warranty?.labError ? 'Bảo hành (lỗi Lab)' : null, detectionStage: row.defect?.stage ?? null,
      disposition: row.defect?.disposition ?? null, amount: director && !row.warrantyOrder ? row.pricePair : null }
  }).sort((a, b) => b.date.localeCompare(a.date))
  return page(result, params)
}

const LAB_TABS = new Set(['blanks', 'rx-technical'])
/** Returns the response data, or undefined when the request is not a dashboard endpoint. */
export function mockAnalytics(method: string | undefined, path: string, params: URLSearchParams, actor: MockActor): unknown {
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
