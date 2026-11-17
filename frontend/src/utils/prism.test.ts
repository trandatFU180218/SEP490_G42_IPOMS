import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { PRISM_BASE_CODES, formatPrism, hasPrism, prismBases } from './prism'

describe('prism with four base directions (order_eye V12)', () => {
  test('lists the set bases in B.I, B.O, B.U, B.D order', () => {
    assert.deepEqual(prismBases({ prismBaseUp: 0.5, prismBaseIn: 1 }).map(base => base.label), ['B.I', 'B.U'])
    assert.equal(formatPrism({ prism: 1.12, prismBaseIn: 1, prismBaseUp: 0.5 }), 'B.I 1.00 · B.U 0.50')
  })
  test('falls back to the total, then to "-"', () => {
    assert.equal(formatPrism({ prism: 2 }), '2.00')
    assert.equal(formatPrism({}), '-')
    assert.equal(hasPrism({ prismBaseDown: null, prism: null }), false)
    assert.equal(hasPrism({ prismBaseDown: 0.75 }), true)
  })
  test('one statistics code per direction', () => {
    assert.deepEqual(prismBases({ prismBaseOut: 1, prismBaseDown: 0.5 }).map(base => PRISM_BASE_CODES[base.key]), ['BO', 'BD'])
  })
})
