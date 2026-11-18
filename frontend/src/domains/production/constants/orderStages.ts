import { OPTIONAL_STAGE_CODE, REQUIRED_STAGE_CODES, suggestArCoat } from '@/constants/productionRules'
import type { ProductionStageResponse } from '@/types/production'

export { OPTIONAL_STAGE_CODE, REQUIRED_STAGE_CODES }

/**
 * Production stage codes: the 5 stages of production_stage (DB V11), codes as the BE ProductionStageResponse derives them.
 * Tinting is a step of SURFACE; QC1 ends SURFACE and QC2 sits in PRINTING_PACKING (production_step.is_qc_step), so QC is
 * never a stage. Packing is the order's Ready to delivery (UC-WK-05).
 */
export const STAGE_CODE = {
  PREPARATION: 'PREPARATION',
  SURFACE: 'SURFACE',
  HARD_COAT: 'HARD_COAT',
  AR_COAT: 'AR_COAT',
  PRINTING_PACKING: 'PRINTING_PACKING',
} as const

export const isRequiredStage = (stage: ProductionStageResponse) => REQUIRED_STAGE_CODES.includes(stage.stageCode)

/**
 * Suggested stages of the order (rx_order_stage, GBR-LL-10): 1, 2, 3, 5 always; stage 4 AR Coat when the lens line has a
 * coating with AR (coating.has_ar_coat, read only on the FE; Coat One = 0). Ordered by seqNo.
 */
export function suggestOrderStages(stages: readonly ProductionStageResponse[], items: readonly { hasArCoat: boolean }[]): number[] {
  const withAr = suggestArCoat(items)
  return sortStages(stages)
    .filter(stage => isRequiredStage(stage) || (stage.stageCode === OPTIONAL_STAGE_CODE && withAr))
    .map(stage => stage.id)
}

export function sortStages(stages: readonly ProductionStageResponse[]): ProductionStageResponse[] {
  return [...stages].sort((a, b) => a.seqNo - b.seqNo)
}

/** Keeps the selected ids in production order and always adds the required stages (they cannot be removed). */
export function orderStageIds(stages: readonly ProductionStageResponse[], ids: readonly number[]): number[] {
  return sortStages(stages).filter(stage => isRequiredStage(stage) || ids.includes(stage.id)).map(stage => stage.id)
}

export function sameStages(a: readonly number[], b: readonly number[]): boolean {
  return a.length === b.length && a.every((id, index) => id === b[index])
}
