import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { orderDueDate } from './creditRules'
import { addFactoryDays, factoryDate, factoryDateTime, factoryDaysBetween, factoryYearMonth, parseFactoryDateTime } from './dateRules'
import { waitingHours } from './approvalRules'
import { formatDate, formatDateTime } from '@/utils/format'

// scripts/test.mjs runs with TZ=UTC, so a pass here does not depend on the machine being in Vietnam.
describe('factory time (DATETIME without zone = Vietnam time)', () => {
  test('factoryDateTime writes Vietnam time without zone, as the backend LocalDateTime', () => {
    assert.equal(factoryDateTime(new Date('2026-11-15T02:05:09Z')), '2026-11-15T09:05:09')
    // 17:30Z is already the next day in Vietnam.
    assert.equal(factoryDateTime(new Date('2026-11-14T17:30:00Z')), '2026-11-15T00:30:00')
    // Round trip: the string is read back to the same instant.
    assert.equal(parseFactoryDateTime(factoryDateTime(new Date('2026-11-15T02:05:09Z'))).toISOString(), '2026-11-15T02:05:09.000Z')
  })
  test('waiting hours of a DATETIME without zone do not depend on the browser zone', () => {
    assert.equal(waitingHours('2026-11-15T09:00:00', Date.parse('2026-11-15T05:00:00Z')), 3)
  })
  test('screens show the DATETIME / DATE of the mock as Vietnam time (no shift under TZ=UTC)', () => {
    const shown = formatDateTime('2026-11-15T00:30:00')
    assert.ok(shown.includes('15/11/2026') && shown.includes('00:30'), shown)
    assert.equal(formatDate('2026-11-15'), '15/11/2026')
    assert.equal(formatDate('2026-11-15T00:30:00'), '15/11/2026')
  })
  test('a DATETIME without zone is read as UTC+7', () => {
    assert.equal(parseFactoryDateTime('2026-11-13T00:30:00').toISOString(), '2026-11-12T17:30:00.000Z')
    assert.equal(parseFactoryDateTime('2026-11-13 23:59:59').toISOString(), '2026-11-13T16:59:59.000Z')
  })
  test('the factory day around Vietnam midnight', () => {
    assert.equal(factoryDate('2026-11-13T00:30:00'), '2026-11-13')
    assert.equal(factoryDate('2026-11-13T23:59:59'), '2026-11-13')
    // A UTC instant: 16:59:59Z is still the 13th in Vietnam, 17:00Z is already the 14th.
    assert.equal(factoryDate('2026-11-13T16:59:59Z'), '2026-11-13')
    assert.equal(factoryDate('2026-11-13T17:00:00Z'), '2026-11-14')
    assert.equal(factoryDate(new Date('2026-11-13T17:00:00Z')), '2026-11-14')
    assert.equal(factoryDate('2026-11-13'), '2026-11-13')
  })
  test('calendar arithmetic across month and year ends', () => {
    assert.equal(addFactoryDays('2026-11-13', 30), '2026-12-13')
    assert.equal(addFactoryDays('2026-12-15', 30), '2027-01-14')
    assert.equal(addFactoryDays('2028-02-28', 1), '2028-02-29')
    assert.equal(factoryDaysBetween('2026-12-13', '2026-12-14'), 1)
    assert.equal(factoryYearMonth('2026-11-30T23:30:00'), '2611')
    assert.equal(factoryYearMonth('2026-11-30T17:30:00Z'), '2612')
  })
})

describe('orderDueDate (delivered_date + payment_term_days, calendar days)', () => {
  test('the due date the backend sends wins', () => {
    assert.equal(orderDueDate({ dueDate: '2026-12-20', deliveredDate: '2026-11-13', paymentTermDays: 30 }), '2026-12-20')
  })
  test('otherwise delivered date + the term frozen on the order, weekends included', () => {
    assert.equal(orderDueDate({ deliveredDate: '2026-11-13', paymentTermDays: 30 }), '2026-12-13')
    assert.equal(orderDueDate({ deliveredDate: '2026-11-13', paymentTermDays: 1 }), '2026-11-14')
  })
  test('no term on the order uses DEFAULT_PAYMENT_TERM_DAYS (30)', () => {
    assert.equal(orderDueDate({ deliveredDate: '2026-11-13', paymentTermDays: null }), '2026-12-13')
  })
  test('overdue starts at Vietnam midnight after the due date, not at UTC midnight', () => {
    const due = orderDueDate({ deliveredDate: '2026-11-13', paymentTermDays: 30 })
    assert.equal(factoryDaysBetween(due, factoryDate('2026-12-13T23:59:59')), 0)
    assert.equal(factoryDaysBetween(due, factoryDate('2026-12-14T00:00:00')), 1)
    assert.equal(factoryDaysBetween(due, factoryDate(new Date('2026-12-13T16:59:59Z'))), 0)
    assert.equal(factoryDaysBetween(due, factoryDate(new Date('2026-12-13T17:00:00Z'))), 1)
  })
})
