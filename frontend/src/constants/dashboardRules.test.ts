import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { compareValues, comparisonRange, dashboardRangeError, isAlert, lensGroupOfValue, paretoRows, periodRange, powerRange, visibleRate } from './dashboardRules'

describe('Dashboard periods (GBR-DR-02, DN A23)', () => {
  test('presets end today; 6 months is the current half year', () => {
    assert.deepEqual(periodRange('MONTH', '2026-11-16'), { from: '2026-11-01', to: '2026-11-16' })
    assert.deepEqual(periodRange('QUARTER', '2026-11-16'), { from: '2026-10-01', to: '2026-11-16' })
    assert.deepEqual(periodRange('HALF_YEAR', '2026-11-16'), { from: '2026-07-01', to: '2026-11-16' })
    assert.deepEqual(periodRange('HALF_YEAR', '2026-03-02'), { from: '2026-01-01', to: '2026-03-02' })
    assert.deepEqual(periodRange('YEAR', '2026-11-16'), { from: '2026-01-01', to: '2026-11-16' })
  })
  test('previous period has the same length; last year keeps the dates', () => {
    assert.deepEqual(comparisonRange({ from: '2026-11-01', to: '2026-11-16' }, 'PREVIOUS'), { from: '2026-10-16', to: '2026-10-31' })
    assert.deepEqual(comparisonRange({ from: '2026-03-01', to: '2026-03-01' }, 'PREVIOUS'), { from: '2026-02-28', to: '2026-02-28' })
    assert.deepEqual(comparisonRange({ from: '2024-02-29', to: '2024-03-10' }, 'LAST_YEAR'), { from: '2023-02-28', to: '2023-03-10' })
  })
  test('custom range: both dates, from ≤ to (MSG-CM-39)', () => {
    assert.equal(dashboardRangeError({ from: '2026-11-02', to: '2026-11-01' }), 'dashboard.validation.fromAfterTo')
    assert.equal(dashboardRangeError({ from: '2026-11-01' }), 'dashboard.validation.rangeRequired')
    assert.equal(dashboardRangeError({ from: '2026-11-01', to: '2026-11-01' }), null)
  })
})

describe('Comparison and thresholds (GBR-DR-02, GBR-DR-04)', () => {
  test('% change, New, – and rates in points', () => {
    assert.deepEqual(compareValues(120, 100), { difference: 20, percent: 20, label: 'UP' })
    assert.deepEqual(compareValues(80, -100), { difference: 180, percent: 180, label: 'UP' })
    assert.deepEqual(compareValues(5, 0), { difference: 5, percent: null, label: 'NEW' })
    assert.deepEqual(compareValues(0, 0), { difference: 0, percent: null, label: 'NONE' })
    assert.deepEqual(compareValues(4.5, 6, 'rate'), { difference: -1.5, percent: null, label: 'DOWN' })
  })
  test('small groups hide the rate; alerts need the threshold and the minimum lenses', () => {
    assert.equal(visibleRate(1, 9, 10), null)
    assert.equal(visibleRate(1, 12, 10), 8.3)
    assert.equal(isAlert(2, 20, 10, 15), true)
    assert.equal(isAlert(2, 14, 10, 15), false)
    assert.equal(isAlert(1, 20, 10, 15), false)
  })
  test('pareto: highest first with the cumulative share', () => {
    assert.deepEqual(paretoRows([{ count: 1 }, { count: 3 }]).map(row => row.cumulativePercent), [75, 100])
  })
  test('lens type PAL is shown as FF PRO; other attributes and unknown types keep their value', () => {
    assert.deepEqual(['PAL', 'SV', 'BF', 'NEW'].map(value => lensGroupOfValue('LENS_TYPE', value)), ['FF_PRO', 'SV', 'BF', undefined])
    assert.equal(lensGroupOfValue('DESIGN', 'PAL'), undefined)
  })
  test('power ranges (GBR-DR-07)', () => {
    assert.deepEqual([0, -2, -2.25, -6, -6.25, -10, -10.25, 0.25, 3, 3.25].map(powerRange),
      ['MYOPIA_LIGHT', 'MYOPIA_LIGHT', 'MYOPIA_MODERATE', 'MYOPIA_MODERATE', 'MYOPIA_HIGH', 'MYOPIA_HIGH', 'MYOPIA_VERY_HIGH', 'HYPEROPIA', 'HYPEROPIA', 'HYPEROPIA_HIGH'])
  })
})
