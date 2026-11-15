import type { ProductionStageResponse } from '@/types/production'

/**
 * Confirmed production route rules (A2). Stage codes match production_stage.stage_code.
 * Tinting is part of SURFACE, not a separate stage. QC1 closes SURFACE; PRINTING_PACKING runs printing → QC2 → packing.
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

/**
 * Suggested stage ids, ordered by seqNo. skipArCoat comes from the coating master data sent by the server
 * (Coat One is hard coat only, GBR-LL-10), so a renamed coating does not change the route.
 */
export function suggestRoute(stages: readonly ProductionStageResponse[], skipArCoat: boolean): number[] {
  return sortStages(stages)
    .filter(stage => !(stage.stageCode === STAGE_CODE.AR_COAT && skipArCoat))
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
