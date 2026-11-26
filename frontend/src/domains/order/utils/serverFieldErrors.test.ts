import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { mapServerOrderErrors } from './serverFieldErrors'

describe('BE 400 VALIDATION_FAILED of an RX order → form fields (develop PR #22)', () => {
  test('header fields and the branch', () => {
    const mapped = mapServerOrderErrors([
      { field: 'requestedDate', message: 'The requested date is required.' },
      { field: 'branchId', message: 'Please select a receiving branch.' },
      { field: 'customerPhone', message: 'Bad phone.' },
    ], [0])
    assert.deepEqual(mapped.header, { delivery_date: 'The requested date is required.', customer_phone: 'Bad phone.' })
    assert.equal(mapped.branch, 'Please select a receiving branch.')
    assert.deepEqual(mapped.other, [])
  })

  test('item and eye fields land on the form line of the request item (lines without a lens are not sent)', () => {
    // Form lines 0 and 2 have a lens: request item 1 is form line 2.
    const mapped = mapServerOrderErrors([
      { field: 'items[1].tintDensity', message: 'Tint density is required.' },
      { field: 'items[1].eyes[0].sph', message: 'R SPH step.' },
      { field: 'items[0].eyes[1].addPower', message: 'L ADD.' },
    ], [0, 2])
    assert.deepEqual(mapped.items, { 2: { tinting_density: 'Tint density is required.', r_sph: 'R SPH step.' }, 0: { l_add: 'L ADD.' } })
  })

  test('a field the form has no place for is kept apart', () => {
    const mapped = mapServerOrderErrors([{ field: 'items[0].lensProductId', message: 'Lens not available.' }], [0])
    assert.deepEqual(mapped.items, {})
    assert.deepEqual(mapped.other, ['Lens not available.'])
  })
})
