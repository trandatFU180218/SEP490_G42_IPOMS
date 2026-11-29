import assert from 'node:assert/strict'
import { describe, it } from 'node:test'
import type { OrderStageJobStatus, OrderStageProgress } from '@/types/order'
import { itemTimeline } from './itemTimeline'

/** A stage as a Dealer / Branch receives it: only the stage and, per lens pair, its status. */
const stage = (stageNo: number, stageName: string, rows: [number, OrderStageJobStatus][]) =>
  ({ stageId: stageNo * 10, stageNo, stageName, jobs: rows.map(([itemId, status]) => ({ itemId, status })) }) as unknown as OrderStageProgress

describe('itemTimeline (FE-03: progress of one lens pair)', () => {
  it('returns only the rows of the requested pair, ordered by stage number', () => {
    const stages = [stage(2, 'Surface', [[55, 'IN_PROCESS'], [56, 'FINISHED']]), stage(1, 'Preparation', [[55, 'FINISHED'], [56, 'FINISHED']])]

    assert.deepEqual(itemTimeline(stages, 55), [
      { stageId: 10, stageNo: 1, stageName: 'Preparation', state: 'done' },
      { stageId: 20, stageNo: 2, stageName: 'Surface', state: 'current' },
    ])
  })

  it('shows a stage that has not started as not yet reached', () => {
    assert.equal(itemTimeline([stage(1, 'Preparation', [[55, 'NOT_STARTED']])], 55)[0].state, 'todo')
  })

  it('shows a pair with several JOB rows as done only when every row finished', () => {
    const oneStillRunning = [stage(1, 'Preparation', [[55, 'FINISHED'], [55, 'IN_PROCESS']])]
    const oneNotStarted = [stage(1, 'Preparation', [[55, 'FINISHED'], [55, 'NOT_STARTED']])]

    assert.equal(itemTimeline(oneStillRunning, 55)[0].state, 'current')
    assert.equal(itemTimeline(oneNotStarted, 55)[0].state, 'current')
  })

  it('returns nothing before release or for a pair without a JOB', () => {
    assert.deepEqual(itemTimeline(undefined, 55), [])
    assert.deepEqual(itemTimeline(null, 55), [])
    assert.deepEqual(itemTimeline([], 55), [])
    assert.deepEqual(itemTimeline([stage(1, 'Preparation', [[56, 'FINISHED']])], 55), [])
  })
})
