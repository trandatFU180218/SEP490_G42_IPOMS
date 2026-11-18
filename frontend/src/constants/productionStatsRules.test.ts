import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { MAIN_STAGE_CODES, defectRate, firstPassYield, statsComparisonRange, statsPeriodRange, timeVsStandard } from './productionStatsRules'

describe('Production statistics periods (AC-13, GBR-AC-12)', () => {
  test('presets are the last complete period; default month = previous month', () => {
    assert.deepEqual(statsPeriodRange('MONTH', '2026-11-16'), { from: '2026-10-01', to: '2026-10-31' })
    assert.deepEqual(statsPeriodRange('MONTH', '2026-01-05'), { from: '2025-12-01', to: '2025-12-31' })
    assert.deepEqual(statsPeriodRange('DAY', '2026-03-01'), { from: '2026-02-28', to: '2026-02-28' })
    // 16/11/2026 is a Monday: last week = 09/11 – 15/11.
    assert.deepEqual(statsPeriodRange('WEEK', '2026-11-16'), { from: '2026-11-09', to: '2026-11-15' })
    assert.deepEqual(statsPeriodRange('WEEK', '2026-11-22'), { from: '2026-11-09', to: '2026-11-15' })
    assert.deepEqual(statsPeriodRange('QUARTER', '2026-11-16'), { from: '2026-07-01', to: '2026-09-30' })
    assert.deepEqual(statsPeriodRange('QUARTER', '2026-02-10'), { from: '2025-10-01', to: '2025-12-31' })
    assert.deepEqual(statsPeriodRange('YEAR', '2026-11-16'), { from: '2025-01-01', to: '2025-12-31' })
  })
  test('previous period follows the calendar for presets, the same length for a custom range', () => {
    assert.deepEqual(statsComparisonRange({ from: '2026-10-01', to: '2026-10-31' }, 'MONTH', 'PREVIOUS'), { from: '2026-09-01', to: '2026-09-30' })
    assert.deepEqual(statsComparisonRange({ from: '2026-03-01', to: '2026-03-31' }, 'MONTH', 'PREVIOUS'), { from: '2026-02-01', to: '2026-02-28' })
    assert.deepEqual(statsComparisonRange({ from: '2026-01-01', to: '2026-03-31' }, 'QUARTER', 'PREVIOUS'), { from: '2025-10-01', to: '2025-12-31' })
    assert.deepEqual(statsComparisonRange({ from: '2025-01-01', to: '2025-12-31' }, 'YEAR', 'PREVIOUS'), { from: '2024-01-01', to: '2024-12-31' })
    assert.deepEqual(statsComparisonRange({ from: '2026-11-09', to: '2026-11-15' }, 'WEEK', 'PREVIOUS'), { from: '2026-11-02', to: '2026-11-08' })
    assert.deepEqual(statsComparisonRange({ from: '2026-11-01', to: '2026-11-10' }, 'CUSTOM', 'PREVIOUS'), { from: '2026-10-22', to: '2026-10-31' })
    assert.deepEqual(statsComparisonRange({ from: '2026-10-01', to: '2026-10-31' }, 'MONTH', 'LAST_YEAR'), { from: '2025-10-01', to: '2025-10-31' })
  })
  test('yield and time against standard', () => {
    assert.equal(firstPassYield(45, 50), 90)
    assert.equal(firstPassYield(0, 0), null)
    assert.equal(timeVsStandard(90, 100), 90)
    assert.equal(timeVsStandard(10, 0), null)
  })
  test('5 stages, QC is not a stage; defect rate = NG of every execution / (finished lenses + NG)', () => {
    assert.deepEqual([...MAIN_STAGE_CODES], ['PREPARATION', 'SURFACE', 'HARD_COAT', 'AR_COAT', 'PRINTING_PACKING'])
    assert.equal(defectRate(2, 98), 2)
    assert.equal(defectRate(0, 0), null)
  })
})
