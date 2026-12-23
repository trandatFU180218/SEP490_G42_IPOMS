import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import type { LabOrderStatus } from '@/types/production'
import { canCancel, labWorkspaceTabs } from './labLeaderPolicy'

const STATUSES: LabOrderStatus[] = ['RECEIVED', 'WAITING_BLANK', 'READY_FOR_PRODUCTION', 'IN_PROCESS']

describe('Cancelled orders are final (Report 3, Table 2.7, GBR-CM-10)', () => {
  test('cancelling a whole order is a backlog function: the Lab Leader is offered no Cancel button', () => {
    for (const status of STATUSES) assert.equal(canCancel(status), false, status)
  })

  test('the cancelled orders log stays on the Lab workspace; the released list only served the Cancel button', () => {
    assert.deepEqual(labWorkspaceTabs(), ['queue', 'cancelled'])
  })
})
