import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { applyTile, toSortParam } from './useSearchForm'

describe('list sort parameter (GBR-CM-21)', () => {
  test('sends the server property and the direction as Spring Data expects', () => {
    assert.equal(toSortParam({ key: 'requestedAt', direction: 'asc' }), 'requestedAt,asc')
    assert.equal(toSortParam({ key: 'dealer.name', direction: 'desc' }), 'dealer.name,desc')
  })
})

describe('status tile on a list with filters applied on Search (UC-AC-05 / 08)', () => {
  const applied = { keyword: 'HN', status: 'ALL', from: '2026-11-01', to: '2026-11-30' }
  test('an invalid date range typed but not searched is not sent; the tile adds only its status', () => {
    const draft = { keyword: 'typing…', status: 'ALL', from: '2026-12-10', to: '2026-12-01' }
    const next = applyTile({ draft, applied }, { status: 'PENDING' })
    assert.deepEqual(next.applied, { keyword: 'HN', status: 'PENDING', from: '2026-11-01', to: '2026-11-30' })
  })
  test('the form shows the filters now applied', () => {
    const next = applyTile({ draft: { ...applied, from: '2026-12-10' }, applied }, { status: 'PENDING' })
    assert.deepEqual(next.draft, next.applied)
  })
})
