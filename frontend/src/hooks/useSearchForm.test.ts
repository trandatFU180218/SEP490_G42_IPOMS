import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { toSortParam } from './useSearchForm'

describe('list sort parameter (GBR-CM-21)', () => {
  test('sends the server property and the direction as Spring Data expects', () => {
    assert.equal(toSortParam({ key: 'requestedAt', direction: 'asc' }), 'requestedAt,asc')
    assert.equal(toSortParam({ key: 'dealer.name', direction: 'desc' }), 'dealer.name,desc')
  })
})
