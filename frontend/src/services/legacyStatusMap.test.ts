import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { legacyToV11, v11ParamsToLegacy } from './legacyStatusMap'

/** backend OrderStatusCode (before DB V11) → the V11 code the FE shows. */
const LEGACY_CODES: Record<string, string> = {
  DRAFT: 'DRAFT', WAITING: 'PENDING', PENDING: 'PENDING', RETURN: 'RETURNED', RECEIVED: 'RECEIVED', WAITING_BLANK: 'WAITING_BLANK',
  WAITING_FOR_PROCESS: 'READY_FOR_PRODUCTION', IN_PROCESS: 'IN_PROCESS', READY_TO_DELIVERY: 'READY_TO_DELIVERY', ON_DELIVERING: 'ON_DELIVERING',
  SUCCESS_DELIVERY: 'SUCCESS_DELIVERY', FAIL_DELIVERY: 'FAIL_DELIVERY', REJECT: 'REJECTED',
}
const filterCodes = (codes: string) => (v11ParamsToLegacy('/rx-orders', { statusCodes: codes }) as { statusCodes: string }).statusCodes.split(',')

describe('legacyToV11 (reading responses)', () => {
  test('every legacy code maps as in the table', () => {
    for (const [legacy, v11] of Object.entries(LEGACY_CODES)) assert.equal(legacyToV11({ status: legacy }).status, v11, legacy)
  })
  test('status fields at any depth, other fields untouched', () => {
    const page = { content: [{ status: 'RETURN', type: 'REJECT', history: [{ fromStatus: 'WAITING', toStatus: 'REJECT', note: 'RETURN' }] }], totalElements: 1 }
    assert.deepEqual(legacyToV11(page), { content: [{ status: 'RETURNED', type: 'REJECT', history: [{ fromStatus: 'PENDING', toStatus: 'REJECTED', note: 'RETURN' }] }], totalElements: 1 })
  })
  test('V11 codes, null and primitives pass unchanged', () => {
    assert.deepEqual(legacyToV11({ status: 'CANCELLED', orderStatus: null }), { status: 'CANCELLED', orderStatus: null })
    assert.equal(legacyToV11('REJECT'), 'REJECT')
  })
})

describe('v11ParamsToLegacy (filters sent to the old backend)', () => {
  test('a V11 filter asks for every legacy code that reads as it (no order missed)', () => {
    for (const [legacy, v11] of Object.entries(LEGACY_CODES)) assert.ok(filterCodes(v11).includes(legacy), `${v11} misses ${legacy}`)
  })
  test('and for no other code (no extra order)', () => {
    for (const v11 of new Set(Object.values(LEGACY_CODES))) {
      for (const legacy of filterCodes(v11)) assert.equal(LEGACY_CODES[legacy], v11, `${v11} also asks ${legacy}`)
    }
  })
  test('PENDING asks for WAITING and PENDING; lists are merged without duplicates', () => {
    assert.deepEqual(filterCodes('PENDING'), ['WAITING', 'PENDING'])
    assert.deepEqual(filterCodes('PENDING,RETURNED,PENDING'), ['WAITING', 'PENDING', 'RETURN'])
    assert.deepEqual(v11ParamsToLegacy('/rx-orders', { statusCodes: ['REJECTED', 'IN_PROCESS'] }), { statusCodes: 'REJECT,IN_PROCESS' })
  })
  test('a single status that needs two codes moves into statusCodes', () => {
    assert.deepEqual(v11ParamsToLegacy('/rx-orders', { status: 'RETURNED', page: 0 }), { status: 'RETURN', page: 0 })
    assert.deepEqual(v11ParamsToLegacy('/rx-orders', { status: 'PENDING' }), { statusCodes: 'WAITING,PENDING' })
  })
  test('V11-only codes pass unchanged (the old backend has no such orders)', () => {
    assert.deepEqual(filterCodes('CANCELLED,WARRANTY_IN_PROGRESS'), ['CANCELLED', 'WARRANTY_IN_PROGRESS'])
  })
  test('only order URLs are touched', () => {
    const params = { status: 'REJECTED' }
    assert.equal(v11ParamsToLegacy('/approval-requests', params), params)
    assert.equal(v11ParamsToLegacy('/rx-orders-export', params), params)
    assert.deepEqual(v11ParamsToLegacy('rx-orders/12/history', params), { status: 'REJECT' })
    assert.equal(v11ParamsToLegacy('/rx-orders', undefined), undefined)
  })
})
