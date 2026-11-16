import { OPTIONAL_STAGE_CODE, REQUIRED_STAGE_CODES, hasMixedCoatings, suggestArCoat } from '@/constants/productionRules'
import type { ProductionStageResponse } from '@/types/production'

export { OPTIONAL_STAGE_CODE, REQUIRED_STAGE_CODES, hasMixedCoatings }

/**
 * Production stage codes (production_stage, A2). Tinting is part of SURFACE, not a separate stage. QC1 closes SURFACE;
 * PRINTING_PACKING runs printing → QC2 → packing.
 * TODO(CHECK): develop 2c472b6 seeds 8 stages (QC1, PRINTING, QC2, PACKING separate); FE rules and mock still use 5.
 */
export const STAGE_CODE = {
  PREPARATION: 'PREPARATION',
  SURFACE: 'SURFACE',
  QC1: 'QC1',
  HARD_COAT: 'HARD_COAT',
  AR_COAT: 'AR_COAT',
  PRINTING: 'PRINTING',
  QC2: 'QC2',
  PACKING: 'PACKING',
  PRINTING_PACKING: 'PRINTING_PACKING',
} as const

export const isRequiredStage = (stage: ProductionStageResponse) => REQUIRED_STAGE_CODES.includes(stage.stageCode)

/**
 * Suggested stages of the order (rx_order_stage, GBR-LL-10): stages 1, 2, 3, 5 always; stage 4 AR Coat when at least one
 * lens line has a coating with AR (coating.has_ar_coat, read only on the FE). Ordered by seqNo.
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
