import type { JobStageResponse } from './production'

/** Period of the worker statistics (DN A23: day / month / quarter / year, or a custom range up to 12 months). */
export interface WorkerStatisticsFilter {
  /** yyyy-MM-dd, inclusive. */
  from: string
  to: string
}

export interface StageStatisticsRow {
  stage: JobStageResponse
  /** Lenses completed at this stage (OK + NG). */
  output: number
  ngQty: number
}

export interface WorkerStatisticsRow {
  employeeId: number
  employeeCode: string
  name: string
  /** Lenses completed (OK + NG) over all stages. */
  output: number
  okQty: number
  ngQty: number
  /** Confirmed defect reports naming this worker as responsible (GBR-QC-07). Lab Leader / Director only. */
  attributedDefects: number
  /** attributedDefects / output, 0–1; null when there is no output. */
  defectRate: number | null
  /** Average minutes per lens over completed stages. */
  avgMinutesPerLens: number | null
  /** Stages finished in under half the standard time (file 00 §3). */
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
