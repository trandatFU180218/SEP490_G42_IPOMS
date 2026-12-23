import assert from 'node:assert/strict'
import { test } from 'node:test'
import { lensRetailAmount } from '../components/rxOrderFormState'

const lens = { unitPricePair: 800_000, unitPriceSingle: 450_000 }

test('one lens per eye is one pair at the pair price', () => {
  assert.equal(lensRetailAmount(lens, { R: '1', L: '1' }), 800_000)
  assert.equal(lensRetailAmount(lens, { R: '', L: '' }), 800_000)
})

test('extra lenses of one eye are charged at the piece price', () => {
  assert.equal(lensRetailAmount(lens, { R: '2', L: '1' }), 800_000 + 450_000)
  assert.equal(lensRetailAmount(lens, { R: '1', L: '0' }), 450_000)
  assert.equal(lensRetailAmount(lens, { R: '2', L: '2' }), 1_600_000)
})

test('no lens chosen costs nothing', () => {
  assert.equal(lensRetailAmount(undefined, { R: '1', L: '1' }), 0)
})
