import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { isPriceMissing, lookupTag, parseBlankDecimal } from './catalogPolicy'

describe('Lens & Blank Lookup (UC-DR-09, GBR-DR-12)', () => {
  test('"No price" wins over "Not for sale"; a sellable lens has no tag', () => {
    assert.equal(lookupTag({ unavailableReasons: [] }), null)
    assert.equal(lookupTag({ unavailableReasons: ['NO_BLANK'] }), 'NOT_FOR_SALE')
    assert.equal(lookupTag({ unavailableReasons: ['NO_PRICE'] }), 'NO_PRICE')
    assert.equal(lookupTag({ unavailableReasons: ['NO_PRICE', 'NO_BLANK'] }), 'NO_PRICE')
  })
  test('base / ADD filters accept DECIMAL(4,2) only', () => {
    assert.equal(parseBlankDecimal(''), undefined)
    assert.equal(parseBlankDecimal('4'), 4)
    assert.equal(parseBlankDecimal('2,25'), 2.25)
    assert.equal(parseBlankDecimal('1.255'), undefined)
    assert.equal(parseBlankDecimal('-1'), undefined)
    assert.equal(parseBlankDecimal('100'), undefined)
  })
})

describe('Missing prices of a price list (UC-SA-07, 08)', () => {
  test('a lens product needs the pair and the piece price, a service only the pair price', () => {
    assert.equal(isPriceMissing({ lensProductId: 1, pair: '1.200.000', piece: '' }), true)
    assert.equal(isPriceMissing({ lensProductId: 1, pair: '1.200.000', piece: '650000' }), false)
    assert.equal(isPriceMissing({ lensProductId: null, pair: '50000', piece: '' }), false)
    assert.equal(isPriceMissing({ lensProductId: null, pair: '0', piece: '' }), true)
  })
})
