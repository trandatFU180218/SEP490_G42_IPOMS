import assert from 'node:assert/strict'
import { describe, it } from 'node:test'
import type { WarrantyRequestDetailDto } from '@/types/warranty'
import { toWarrantyDetail } from './warrantyMapper'

const dto = (extra: Record<string, unknown>) => ({ id: 1, eye: 'R', ...extra }) as unknown as WarrantyRequestDetailDto

describe('toWarrantyDetail: physical lens request (BE physicalLensReason / physicalLensRequestedAt)', () => {
  it('builds the request from the flat BE fields; the BE does not send who asked', () => {
    const detail = toWarrantyDetail(dto({ physicalLensReason: 'Need the lens', physicalLensRequestedAt: '2026-12-05T09:00:00' }))
    assert.deepEqual(detail.physicalLensRequest, { reason: 'Need the lens', requestedBy: null, requestedAt: '2026-12-05T09:00:00' })
  })

  it('is null when the physical lens was never asked for', () => {
    assert.equal(toWarrantyDetail(dto({ physicalLensReason: null, physicalLensRequestedAt: null })).physicalLensRequest, null)
  })
})
