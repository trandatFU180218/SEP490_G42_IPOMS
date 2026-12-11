import assert from 'node:assert/strict'
import { test } from 'node:test'
import type { ProcessLogResponse } from '@/types/production'
import { responsibleFromLog } from './stageLog'

const log = (id: number, stageId: number, employeeId: number, eye?: 'R' | 'L' | 'BOTH') =>
  ({ id, stage: { id: stageId }, worker: { employeeId }, eye }) as unknown as ProcessLogResponse

test('responsible worker follows the eye reported after a one-eye Rework', () => {
  // Newest first: the Rework run of the right eye (worker 9), then the original run of both eyes (worker 8).
  const logs = [log(2, 2, 9, 'R'), log(1, 2, 8, 'BOTH')]
  assert.equal(responsibleFromLog(logs, 2, 'L'), 8)
  assert.equal(responsibleFromLog(logs, 2, 'R'), 9)
  assert.equal(responsibleFromLog(logs, 2, 'BOTH'), 9)
  assert.equal(responsibleFromLog(logs, 2), 9)
  // Older servers send no eye: every run counts, as before.
  assert.equal(responsibleFromLog([log(3, 2, 7)], 2, 'L'), 7)
  assert.equal(responsibleFromLog(logs, 3, 'L'), null)
})
