import assert from 'node:assert/strict'
import { describe, it } from 'node:test'
import type { RxOrderDetailDto } from '@/types/api/order'
import type { SaveRxOrderRequest } from '@/types/order'
import { splitServiceIds } from '../components/rxOrderFormState'
import { toFormService } from './catalogMapper'
import { fromDetailDto, toSubmitRequestDto } from './orderMapper'

/** Services of the catalog: 1 per pair, 2 per piece, 3 once per order (urgent fee). */
const catalog = [{ id: 1, priceUnit: 'PAIR' as const }, { id: 2, priceUnit: 'PIECE' as const }, { id: 3, priceUnit: 'ORDER' as const }]

const row = (additionalServiceId: number, serviceName: string) => ({ additionalServiceId, serviceCode: `S${additionalServiceId}`, serviceName, unitPrice: 10000, quantity: 1 })

describe('order services: ORDER apart from PAIR / PIECE (BE develop 090af1ce)', () => {
  it('splits the chosen ids: ORDER to orderServiceIds, the others to the lens line', () => {
    assert.deepEqual(splitServiceIds([1, 3, 2], catalog), { lineServiceIds: [1, 2], orderServiceIds: [3] })
    assert.deepEqual(splitServiceIds([1, 2], catalog), { lineServiceIds: [1, 2], orderServiceIds: [] })
  })

  it('keeps an id missing from the catalog on the line (the backend checks it)', () => {
    assert.deepEqual(splitServiceIds([9], catalog), { lineServiceIds: [9], orderServiceIds: [] })
  })

  it('sends orderServiceIds on submit and keeps ORDER ids off items[].serviceIds', () => {
    const body = { items: [{ lensId: 7, frame: null, eyes: [{ side: 'R', quantity: 1, sph: -1, cyl: 0 }] }], additionalServiceIds: [1], orderServiceIds: [3] } as unknown as SaveRxOrderRequest
    const dto = toSubmitRequestDto(body, { creditApprovalConfirmed: false })
    assert.deepEqual(dto.orderServiceIds, [3])
    assert.deepEqual((dto.items ?? []).map(item => item.serviceIds), [[1]])
  })

  it('reads both order-level and line services on the detail, once each', () => {
    const dto = {
      id: 1, items: [
        { id: 11, lensId: 7, eyes: [], services: [row(1, 'Pair'), row(2, 'Piece')] },
        { id: 12, lensId: 7, eyes: [], services: [row(1, 'Pair')] },
      ],
      additionalServices: [row(3, 'Urgent')],
    } as unknown as RxOrderDetailDto
    assert.deepEqual(fromDetailDto(dto).additionalServices.map(entry => entry.additionalServiceId), [3, 1, 2])
  })
})

describe('toFormService: tint service from BE tintType (develop 415d61e9)', () => {
  const base = { id: 5, name: 'Tint', serviceGroupId: 1, serviceGroupName: 'Tint', retailPrice: 50000, priceUnit: 'PAIR' as const }
  it('marks a service with a tint type as a tint service, any other as not', () => {
    assert.equal(toFormService({ ...base, tintType: 'SOLID' }).tinting, true)
    assert.equal(toFormService({ ...base, tintType: null }).tinting, false)
    assert.equal(toFormService(base).tinting, false)
  })
})
