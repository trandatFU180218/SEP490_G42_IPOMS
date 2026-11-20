/**
 * Director dashboard (UC-DR-01…04; file 00 §7). BE-MISSING: FE proposal of the read-only aggregate endpoints
 * GET /api/v1/dashboard/{overview|products|blanks|rx-technical|sources}. The server computes every figure for the period and
 * the comparison period; the screen only formats, compares (constants/dashboardRules.ts) and hides small samples.
 * Dates yyyy-MM-dd, months yyyy-MM, amounts integer VND (VAT included, after discount), rates computed on the FE from counts.
 */
import type { PageParams } from './api/common'
import type {
  DashboardLensGroup, DashboardTab, DateRange, PowerRange, ProductAttribute,
} from '@/constants/dashboardRules'

export interface DashboardFilter {
  from: string
  to: string
  compareFrom: string
  compareTo: string
  /** Lens type (UC-DR-01); empty = all. */
  lensGroup?: DashboardLensGroup
}

/** A figure of the period and of the comparison period. */
export interface Compared { current: number; previous: number }

/** System parameters applied by the server (GBR-DR-04), sent back so the screen uses the same values. */
export interface DashboardThresholds {
  /** DEFECT_RATE_TARGET_PERCENT (default 5). */
  defectTargetPercent: number
  /** DASHBOARD_ALERT_PERCENT (default 10). */
  alertPercent: number
  /** DASHBOARD_ALERT_MIN_LENSES (default 15 per quarter). */
  alertMinLenses: number
  /** DASHBOARD_MIN_SAMPLE (default 10): below it a rate is not shown. */
  minSample: number
}

export interface DashboardMeta {
  period: DateRange
  comparison: DateRange
  /** false → MSG-DR-01 banner, no % change (UC-DR-01 step 5.1). */
  comparisonHasData: boolean
  thresholds: DashboardThresholds
}

export interface NamedCount { key: string; name: string; count: number }

/** GET /dashboard/overview (UC-DR-01, GBR-DR-03). */
export interface DashboardOverviewResponse extends DashboardMeta {
  tiles: {
    /** Lenses that passed QC2 in the period. */
    lensesProduced: Compared
    /** Order totals of the orders delivered in the period, without "-BH", Rejected, Cancelled. */
    revenue: Compared
    /** Pairs delivered in the period (average price = revenue / pairs). */
    pairsDelivered: Compared
    /** Warranty requests created in the period. */
    warrantyCases: Compared
    /** Lenses with a Rework / Remake (+ warranty caused by a lab error). Rate = defective / produced. */
    defectiveLenses: Compared
  }
  warrantyByResult: NamedCount[]
  /** One row per month of the period (at least the last 12 months for the trend). */
  defectTrend: { month: string; lenses: number; defects: number }[]
  outputByGroup: ({ month: string } & Record<DashboardLensGroup, number>)[]
  /** 8 defect groups (GBR-QC-11), names from master data. */
  defectGroups: NamedCount[]
  revenueByDesign: { design: string; revenue: number }[]
  /** design × index groups (server already applied the alert threshold and the minimum lenses). */
  alerts: { design: string; index: string; lenses: number; defects: number }[]
}

export interface ProductRow {
  value: string
  lensesSold: Compared
  revenue: number
  pairs: number
  lenses: number
  defects: number
  warrantyCases: number
}
export interface HeatCell { x: string; y: string; lenses: number; defects: number }

/** GET /dashboard/products?attribute=&heatX=&heatY= (UC-DR-02, GBR-DR-05). */
export interface DashboardProductsResponse extends DashboardMeta {
  attribute: ProductAttribute
  rows: ProductRow[]
  heat: { x: ProductAttribute; y: ProductAttribute; xValues: string[]; yValues: string[]; cells: HeatCell[] }
}

/** GET /dashboard/blanks (UC-DR-03, GBR-DR-06): blank codes recorded on JOBs; loss = blanks of Remakes (bản 15). */
export interface DashboardBlanksResponse extends DashboardMeta {
  /** First JOB with a blank code (MSG-DR-02 when the period starts earlier); null = none yet. */
  firstBlankDate: string | null
  tiles: { blanksUsed: Compared; remakeBlanks: Compared }
  indexBase: { index: string; base: string; count: number }[]
  byDia: NamedCount[]
  byAdd: NamedCount[]
  byBrand: NamedCount[]
  lossByFamily: { family: string; used: number; remake: number }[]
}

/** GET /dashboard/rx-technical (UC-DR-04, GBR-DR-07): submitted orders (not Draft / Rejected / Cancelled), by eye. */
export interface DashboardRxTechnicalResponse extends DashboardMeta {
  orders: Compared
  eyes: Compared
  powerByIndex: { index: string; eyes: number; ranges: Record<PowerRange, number> }[]
  highCyl: { index: string; eyes: number; beyond2: number; beyond3: number; beyond4: number }[]
  overSpec: { orders: Compared; surchargeOrders: Compared | null }
  smartThin: { orders: Compared; overLimit: Compared }
  /**
   * Prism (order_eye V12: total prism + four base components B.I / B.O / B.U / B.D, several per eye). byBase: one row per
   * direction (key BI / BO / BU / BD); an order with two directions counts in both, so the rows can add up to more than
   * `orders`. byPower: by total prism.
   */
  prism: { orders: Compared; byPower: NamedCount[]; byBase: NamedCount[] }
  tint: { orders: Compared; byType: NamedCount[]; byDensity: NamedCount[] }
  specialCoatings: { key: string; name: string; orders: Compared }[]
}

/** Drill-down (UC-DR-01 6.1, UC-DR-02 8.1, UC-DR-03 5.1, UC-DR-04 5.1): what a figure is calculated from. */
export interface DashboardSourceFilter extends PageParams {
  screen: DashboardTab
  /** Figure clicked, e.g. lenses, revenue, warranty, defects, month, group, defectGroup, design, alert, row, cell, index… */
  metric: string
  /** Value of the clicked mark (month, design, "design|index", attribute value…); empty for a tile. */
  key?: string
  from: string
  to: string
  lensGroup?: DashboardLensGroup
  attribute?: ProductAttribute
  heatX?: ProductAttribute
  heatY?: ProductAttribute
}
export interface DashboardSourceRow {
  id: number
  date: string
  orderCode: string
  jobNo: string | null
  dealerCode: string
  product: string
  eye: 'R' | 'L' | null
  sph: number | null
  cyl: number | null
  axis: number | null
  add: number | null
  /** Prism of the record formatted with utils/prism (e.g. "B.I 1.00 · B.U 0.50"). */
  prism: string | null
  services: string[]
  blankCode: string | null
  /** Blank attributes (UC-DR-03 5.1). */
  index: string | null
  base: number | null
  dia: number | null
  brand: string | null
  defectGroup: string | null
  detectionStage: string | null
  /** REWORK = same lens, REMAKE = new blank (file 00 §1). */
  disposition: 'REWORK' | 'REMAKE' | 'CANCELLED' | null
  /** Order total of a revenue row (Director only). */
  amount: number | null
}
