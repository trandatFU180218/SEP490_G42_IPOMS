import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { getOrderFieldErrors, isOnStep } from './orderValidation.mjs'

describe('isOnStep (DB V11 order_eye CHECK)', () => {
  test('0.25 steps, negative and positive', () => {
    for (const value of [0, -0, 0.25, -0.25, -1.75, 1.75, -0.5, -10.25, 12, -20, 0.1 + 0.15]) assert.equal(isOnStep(value, 0.25), true, String(value))
  })
  test('off the 0.25 grid', () => {
    for (const value of [0.1, -0.1, -1.8, -1.76, 1.3, -0.125, 0.249, -0.2501]) assert.equal(isOnStep(value, 0.25), false, String(value))
  })
  test('PD in 0.5 steps', () => {
    for (const value of [62, 62.5, 31.5, 0]) assert.equal(isOnStep(value, 0.5), true, String(value))
    for (const value of [62.3, 62.25, 31.75, 62.55]) assert.equal(isOnStep(value, 0.5), false, String(value))
  })
})

describe('getOrderFieldErrors: SPH / CYL / ADD / PD steps and AXIS', () => {
  const errorsOf = (eye: Record<string, string>) => getOrderFieldErrors(Object.fromEntries(Object.entries(eye).map(([key, value]) => [`r_${key}`, value])))

  test('valid values give no eye error', () => {
    const errors = errorsOf({ sph: '-1.75', cyl: '-0.25', axis: '90', add: '+2.00', pd_far: '31.5', pd_near: '30' })
    for (const key of ['r_sph', 'r_cyl', 'r_axis', 'r_add', 'r_pd_far', 'r_pd_near']) assert.equal(errors[key], undefined, key)
  })
  test('off-step values are refused with the step message', () => {
    const errors = errorsOf({ sph: '-1.80', cyl: '-0.30', add: '+1.10', pd_far: '31.3', pd_near: '30.25' })
    assert.match(errors.r_sph, /0\.25/)
    assert.match(errors.r_cyl, /0\.25/)
    assert.match(errors.r_add, /0\.25/)
    assert.match(errors.r_pd_far, /0\.5/)
    assert.match(errors.r_pd_near, /0\.5/)
  })
  test('the format message wins over the step message', () => {
    assert.doesNotMatch(errorsOf({ sph: '-1.8' }).r_sph, /bước/)
  })
  test('AXIS must stay empty when CYL is 0 or empty', () => {
    assert.ok(errorsOf({ cyl: '0', axis: '90' }).r_axis)
    assert.ok(errorsOf({ cyl: '0.00', axis: '90' }).r_axis)
    assert.ok(errorsOf({ axis: '90' }).r_axis)
    assert.equal(errorsOf({ cyl: '-0.25', axis: '180' }).r_axis, undefined)
  })
})
