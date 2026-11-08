import type { ProductionStageResponse } from '@/types/production'

/**
 * Confirmed production route rules (A2). Stage codes match production_stage.stage_code.
 * Tinting is part of SURFACE, not a separate stage. QC1 closes SURFACE; PRINTING_PACKING runs printing → QC2 → packing.
 */
export const STAGE_CODE = {
  PREPARATION: 'PREPARATION',
  SURFACE: 'SURFACE',
  HARD_COAT: 'HARD_COAT',
  AR_COAT: 'AR_COAT',
  PRINTING_PACKING: 'PRINTING_PACKING',
} as const

/** Coatings whose route skips the AR stage. */
const SKIP_AR_COATINGS = ['coat one']

export function skipsArCoat(coatingName: string): boolean {
  return SKIP_AR_COATINGS.includes(coatingName.trim().toLowerCase())
}

/** Suggested stage ids for a coating, ordered by seqNo. */
export function suggestRoute(stages: readonly ProductionStageResponse[], coatingName: string): number[] {
  return sortStages(stages)
    .filter(stage => !(stage.stageCode === STAGE_CODE.AR_COAT && skipsArCoat(coatingName)))
    .map(stage => stage.id)
}

export function sortStages(stages: readonly ProductionStageResponse[]): ProductionStageResponse[] {
  return [...stages].sort((a, b) => a.seqNo - b.seqNo)
}

/** Keeps the selected ids in production order. */
export function orderStageIds(stages: readonly ProductionStageResponse[], ids: readonly number[]): number[] {
  return sortStages(stages).filter(stage => ids.includes(stage.id)).map(stage => stage.id)
}

export function sameRoute(a: readonly number[], b: readonly number[]): boolean {
  return a.length === b.length && a.every((id, index) => id === b[index])
}
