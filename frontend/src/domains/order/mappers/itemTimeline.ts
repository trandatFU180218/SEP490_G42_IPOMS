import type { OrderStageProgress } from '@/types/order'

export interface ItemStageStep { stageId: number; stageNo: number; stageName: string; state: 'done' | 'current' | 'todo' }

/**
 * The production steps of one lens pair, from the order's stages (FE-03, Dealer / Branch). Empty before release or when the
 * pair has no JOB. With several rows for the pair, a stage is done only when all finished and "current" once any started.
 */
export function itemTimeline(stages: OrderStageProgress[] | null | undefined, itemId: number): ItemStageStep[] {
  return [...(stages ?? [])]
    .sort((a, b) => a.stageNo - b.stageNo)
    .flatMap(({ stageId, stageNo, stageName, jobs }) => {
      const statuses = (jobs ?? []).filter(job => job.itemId === itemId).map(job => job.status)
      if (!statuses.length) return []
      const state = statuses.every(status => status === 'FINISHED') ? 'done'
        : statuses.every(status => status === 'NOT_STARTED') ? 'todo' : 'current'
      return [{ stageId, stageNo, stageName, state } satisfies ItemStageStep]
    })
}
