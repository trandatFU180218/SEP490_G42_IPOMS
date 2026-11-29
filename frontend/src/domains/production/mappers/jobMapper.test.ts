import assert from 'node:assert/strict'
import { describe, it } from 'node:test'
import { toJobDetail, type JobDetailDto } from './jobMapper'

const dto = (order: string[], extra: object = {}) => ({
  id: 1,
  eyes: order,
  prescription: order.map(eye => ({ eye })),
  lenses: order.map(eye => ({ eye })),
  orderStageIds: [1],
  ...extra,
}) as unknown as JobDetailDto

describe('toJobDetail eye order (GBR-CM-01)', () => {
  it('puts R before L when the server sends L first', () => {
    const job = toJobDetail(dto(['L', 'R']))
    assert.deepEqual(job.eyes, ['R', 'L'])
    assert.deepEqual(job.prescription.map(row => row.eye), ['R', 'L'])
    assert.deepEqual(job.lenses?.map(lens => lens.eye), ['R', 'L'])
  })

  it('keeps a single-eye JOB and accepts a response without lenses', () => {
    const job = toJobDetail(dto(['L'], { lenses: undefined }))
    assert.deepEqual(job.eyes, ['L'])
    assert.deepEqual(job.prescription.map(row => row.eye), ['L'])
    assert.equal(job.lenses, undefined)
  })
})
