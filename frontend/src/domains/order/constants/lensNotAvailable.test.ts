import assert from 'node:assert/strict'
import { test } from 'node:test'
import type { LensProductResponse } from '@/types/api'
import { toLensCatalogItem } from '../mappers/catalogMapper'
import { anyLensNotAvailable, lensNotAvailable, type LensChoice } from './rxOrderRules'

// GBR-SA-01: a lens the server marks NO_BLANK (no blank in the current conversion table) stays on the order form with
// "This item is not available" and blocks the submission; choosing a lens with a blank unblocks it.

const dto = (id: number, coatingName: string, unavailableReasons?: string[] | null): LensProductResponse => ({
  id, daisyCode: `D${id}`, nameDaisy: `Lens ${id}`, brandId: 1, brandName: 'Brand', lensTypeId: 1, lensTypeName: 'Đơn tròng',
  lensDesignId: 1, lensDesignName: 'Standard', visionZoneId: null, visionZoneName: null, refractiveIndexId: 1,
  refractiveIndexName: '1.56', lensMaterialId: 1, lensMaterialName: 'Plastic', coatingId: 1, coatingName, lensColorId: null,
  lensColorName: null, colorFeatureId: null, colorFeatureName: null, retailPricePair: 800_000, retailPricePiece: 450_000,
  ...(unavailableReasons !== undefined ? { unavailableReasons } : {}),
})

const lenses = [dto(1, 'HMC', ['NO_BLANK']), dto(2, 'SHMC', [])].map(toLensCatalogItem)
const choose = (coatingName: string): { choice: LensChoice } => ({
  choice: { lensTypeName: 'Đơn tròng', designName: 'Standard', visualPriorityName: '', refractiveIndex: '1.56',
    materialName: 'Plastic', coatingName, polarxName: '', colorName: '' },
})

test('the NO_BLANK reason of the server marks the lens not available', () => {
  assert.equal(lensNotAvailable(lenses[0]), true)
  assert.equal(lensNotAvailable(lenses[1]), false)
  assert.equal(lensNotAvailable(toLensCatalogItem(dto(3, 'HMC'))), false)
  assert.equal(lensNotAvailable(toLensCatalogItem(dto(4, 'HMC', null))), false)
  assert.equal(lensNotAvailable(undefined), false)
})

test('the lens without blank stays selectable and blocks the submission', () => {
  assert.equal(anyLensNotAvailable(lenses, [choose('HMC')]), true)
})

test('switching to a lens with a blank unblocks the submission', () => {
  assert.equal(anyLensNotAvailable(lenses, [choose('SHMC')]), false)
})

test('one lens line without blank blocks an order with several lines', () => {
  assert.equal(anyLensNotAvailable(lenses, [choose('SHMC'), choose('HMC')]), true)
  assert.equal(anyLensNotAvailable(lenses, [choose('SHMC'), choose('SHMC')]), false)
})

test('a line whose lens is not chosen yet does not count as not available', () => {
  assert.equal(anyLensNotAvailable(lenses, [{ choice: {} }]), false)
})
