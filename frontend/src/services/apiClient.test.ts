import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { ApiError, apiErrorKeys, errorBodyOf } from './apiClient'

describe('API error handling (backend ErrorResponse)', () => {
  test('own code first, then the HTTP status', () => {
    assert.deepEqual(apiErrorKeys({ code: 'OPTIMISTIC_LOCK', status: 409 }), ['errors.OPTIMISTIC_LOCK', 'errors.STALE_DATA'])
    assert.deepEqual(apiErrorKeys({ code: 'JOB_NUMBER_IN_USE', status: 409 }), ['errors.JOB_NUMBER_IN_USE', 'errors.STALE_DATA'])
    assert.deepEqual(apiErrorKeys({ code: 'RESOURCE_NOT_FOUND', status: 404 }), ['errors.RESOURCE_NOT_FOUND', 'errors.RESOURCE_NOT_FOUND'])
    assert.deepEqual(apiErrorKeys({ code: 'HTTP_ERROR', status: 403 }), ['errors.HTTP_ERROR', 'errors.FORBIDDEN'])
    assert.deepEqual(apiErrorKeys({ code: 'HTTP_ERROR', status: 401 }), ['errors.HTTP_ERROR', 'errors.UNAUTHORIZED'])
    assert.deepEqual(apiErrorKeys({ code: 'HTTP_ERROR', status: 503 }), ['errors.HTTP_ERROR', 'errors.INTERNAL_ERROR'])
    assert.deepEqual(apiErrorKeys({ code: 'NETWORK_ERROR', status: 0 }), ['errors.NETWORK_ERROR'])
  })
  test('field messages of a validation / duplicate error', () => {
    const error = new ApiError('Duplicate', 409, 'DUPLICATE_RESOURCE', [{ field: 'email', message: 'Email already used.' }])
    assert.equal(error.fieldError('email'), 'Email already used.')
    assert.equal(error.fieldError('taxCode'), undefined)
  })
  test('error body of a file download (Blob) is read as JSON', async () => {
    const blob = new Blob([JSON.stringify({ status: 422, code: 'EXPORT_NO_DATA', message: 'No data' })], { type: 'application/json' })
    assert.equal((await errorBodyOf(blob))?.code, 'EXPORT_NO_DATA')
    assert.equal(await errorBodyOf(new Blob(['not json'])), undefined)
    assert.equal((await errorBodyOf({ code: 'STALE_DATA' }))?.code, 'STALE_DATA')
  })
})
