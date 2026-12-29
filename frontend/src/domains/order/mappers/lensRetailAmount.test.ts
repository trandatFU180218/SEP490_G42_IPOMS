import assert from 'node:assert/strict'
import { test } from 'node:test'
import { lensPriceMissing, lensRetailAmount } from '../components/rxOrderFormState'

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

// MSG-CM-21 (UC-DE-01): BE trả 422 LENS_COMBINATION_NOT_AVAILABLE khi thiếu loại giá mà đơn cần; form chặn gửi trước.
test('R và L lệch số lượng mà tròng thiếu giá chiếc: bị chặn (trước đây tính tròng lẻ 0 đ rồi vẫn cho gửi)', () => {
  const noPiece = { unitPricePair: 800_000, unitPriceSingle: null }
  assert.equal(lensPriceMissing(noPiece, { R: '2', L: '1' }), true)
  assert.equal(lensPriceMissing(noPiece, { R: '1', L: '0' }), true)
  assert.equal(lensPriceMissing(noPiece, { R: '1', L: '1' }), false)
  assert.equal(lensRetailAmount(noPiece, { R: '2', L: '1' }), 800_000)
})

test('có cặp mà tròng thiếu giá cặp: bị chặn; chỉ một mắt thì chỉ cần giá chiếc', () => {
  const noPair = { unitPricePair: null, unitPriceSingle: 450_000 }
  assert.equal(lensPriceMissing(noPair, { R: '1', L: '1' }), true)
  assert.equal(lensPriceMissing(noPair, { R: '0', L: '1' }), false)
})

test('đủ giá hoặc chưa chọn tròng: không chặn', () => {
  assert.equal(lensPriceMissing(lens, { R: '3', L: '1' }), false)
  assert.equal(lensPriceMissing(undefined, { R: '1', L: '0' }), false)
})
