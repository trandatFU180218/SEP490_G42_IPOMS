import type { JobStageResponse } from './production'

/** Period of the worker statistics (DN A23: day / month / quarter / year, or a custom range up to 12 months). */
export interface WorkerStatisticsFilter {
  /** yyyy-MM-dd, inclusive. */
  from: string
  to: string
}

export interface StageStatisticsRow {
  stage: JobStageResponse
  /** Output (lenses) of FINISHED records at this stage, every group (same rule as the worker row). */
  output: number
  ngQty: number
}

export interface WorkerStatisticsRow {
  employeeId: number
  employeeCode: string
  name: string
  /**
   * "Sản lượng (tròng)": lenses of the JOB for each FINISHED stage record, at every stage = originalQty + reworkQty +
   * remakeQty. Same rule as Production Statistics (BE WorkerOutputRules).
   */
  output: number
  /** Gốc: first run of the stage on the lens. */
  originalQty: number
  /** Rework: the stage done again on the same lens after a Rework decision. */
  reworkQty: number
  /** Remake: JOB on a new blank (REMAKE, WARRANTY_REMAKE). */
  remakeQty: number
  /** ng_qty of every record, STOPPED ones included (eyes reported defective). */
  ngQty: number
  /** "Lỗi quy cho thợ": defect reports naming this worker as responsible, reported in the period (GBR-QC-07). */
  attributedDefects: number
  /** attributedDefects / output, 0–1; null when there is no output. */
  defectRate: number | null
  /** Average minutes per finished stage record. */
  avgMinutesPerLens: number | null
  /** "Làm nhanh bất thường": FINISHED records flagged at completion (under half the standard time, UC-WK-02 step 12.1). */
  fastFlagCount: number
}

/** UC-LL-11 View Worker Statistics. Targets and evaluation (UC-LL-09) are backlog, so there is no target column. */
export interface WorkerStatisticsResponse {
  from: string
  to: string
  totalOutput: number
  totalNg: number
  totalAttributedDefects: number
  avgMinutesPerLens: number | null
  stages: StageStatisticsRow[]
  workers: WorkerStatisticsRow[]
}

// ---- Production Statistics (AC-13 bản 15, Accountant + Director; GBR-AC-12) -------------------------------------------

/** GET /reports/production-statistics. Dates yyyy-MM-dd, inclusive; from ≤ to (MSG-CM-39 → 400). */
export interface ProductionStatisticsFilter {
  from: string
  to: string
  compareFrom: string
  compareTo: string
  /** Production stage (production_stage.id, 5 stages; QC1 / QC2 are QC steps, not stages). */
  stageId?: number
  employeeId?: number
}

/** UC-AC-12 export: the viewed filter plus the period / comparison type written in the file metadata. */
export interface ProductionStatisticsExportFilter extends ProductionStatisticsFilter {
  periodType?: 'DAY' | 'WEEK' | 'MONTH' | 'QUARTER' | 'YEAR' | 'CUSTOM'
  comparisonType?: 'PREVIOUS' | 'LAST_YEAR'
}

/** Output unit of a stage (GBR-AC-12): lenses, or batches for the batch stages Hard Coat / AR Coat. */
export type ProductionUnit = 'LENS' | 'BATCH'

/** Counts of one period; the screen derives yield, time against standard and the % change from them. */
export interface ProductionFigures {
  /**
   * "Sản lượng (tròng)": lenses of the JOB for each FINISHED record, at every stage (batch stages too) = original + rework +
   * remakes. STOPPED records are never output. Same rule as Worker Statistics (BE WorkerOutputRules).
   */
  lenses: number
  /** Batches completed at batch stages. */
  batches: number
  /** Gốc: first run of the stage on the lens. */
  original: number
  /** Rework: the stage done again on the same lens after a Rework decision. */
  rework: number
  /** Remake: JOB on a new blank (REMAKE, WARRANTY_REMAKE). */
  remakes: number
  /** Lenses inspected at the first QC after the work (Surface → QC1, Printing → QC2) and those that passed first time. */
  qcInspected: number
  qcPassedFirst: number
  /** Sum of actual and standard minutes of the finished stage records. */
  actualMinutes: number
  standardMinutes: number
  /** "Làm nhanh bất thường": FINISHED records flagged at completion (UC-WK-02 step 12.1). */
  fastScans: number
  /** NG of every execution, STOPPED ones included (ng_qty = eyes the worker reported, BOTH = 2; chốt 17/11). */
  ngQty: number
  /** "Lỗi quy cho thợ": defect reports naming the worker (and stage) as responsible, reported in the period. */
  attributedDefects: number
  /** original + rework (Remake not included): the base of the defect rate. */
  finishedLenses: number
  /** "Tròng sản xuất" = lenses that passed QC2 (qc_inspection QC2 PASS). */
  produced: number
}

/** QC productivity of one inspector from qc_inspection (one row per lens and checkpoint). */
export interface QcFigures { qc1: number; qc2: number; passed: number; failed: number }

export interface QcInspectorStatistics {
  employeeId: number
  employeeCode: string
  name: string
  current: QcFigures
  previous: QcFigures
}

export interface ProductionStageStatistics {
  stage: JobStageResponse
  unit: ProductionUnit
  current: ProductionFigures
  previous: ProductionFigures
}

export interface ProductionEmployeeStatistics {
  employeeId: number
  employeeCode: string
  name: string
  current: ProductionFigures
  previous: ProductionFigures
  stages: ProductionStageStatistics[]
}

export interface ProductionStatisticsResponse {
  period: { from: string; to: string }
  comparison: { from: string; to: string }
  comparisonHasData: boolean
  totals: { current: ProductionFigures; previous: ProductionFigures }
  employees: ProductionEmployeeStatistics[]
  /** QC inspectors (qc_inspection.inspected_by): inspections per checkpoint and result. TODO(BE-MISSING). */
  qcInspectors: QcInspectorStatistics[]
}

/** Figure clicked for the source records (AC-13 step 6.1). */
export type ProductionMetric = 'output' | 'original' | 'rework' | 'remakes' | 'yield' | 'time' | 'fast' | 'ng' | 'produced'

export interface ProductionSourceFilter {
  from: string
  to: string
  metric: ProductionMetric
  employeeId?: number
  stageId?: number
  page?: number
  size?: number
}

/** One stage record behind a figure: JOB, order, stage, employee, start / finish, quantity and QC result. */
export interface ProductionSourceRow {
  id: number
  jobNo: string
  orderCode: string
  stage: JobStageResponse
  employeeName: string
  startedAt: string
  finishedAt: string
  /** Lenses of the record (a batch record lists each JOB of the batch). */
  quantity: number
  /** Batch code for Hard Coat / AR Coat records. */
  batchCode: string | null
  /** First QC result after this work; null when no QC follows the stage. */
  qcResult: 'PASS' | 'FAIL' | null
  /** stage_execution.status: STOPPED when the worker reported a defect (ngQty = reported eyes). */
  status?: 'FINISHED' | 'STOPPED'
  ngQty?: number
  remake: boolean
  /** Output group of the record (BE WorkerOutputRules). */
  outputGroup: 'ORIGINAL' | 'REWORK' | 'REMAKE'
  fast: boolean
  actualMinutes: number
  standardMinutes: number | null
}
