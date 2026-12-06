import assert from 'node:assert/strict'
import { test } from 'node:test'
import { editableFields } from './warrantyPolicy'

const submitted = { requestStatus: 'SUBMITTED', processingStatus: null, qc: null } as const
const awaitingQc = { requestStatus: 'ACCEPTED', processingStatus: 'AWAITING_QC', qc: null } as const

test('saved evidence can never be removed, only added to', () => {
  for (const request of [submitted, awaitingQc]) {
    const fields = editableFields(request)
    assert.equal('removeMedia' in fields, false)
    assert.equal(fields.addMedia, true)
  }
})

test('a submitted claim can still be corrected, an accepted one only supplemented', () => {
  assert.deepEqual(editableFields(submitted), { item: true, eyes: true, group: true, description: true, appendNote: false, addMedia: true })
  assert.deepEqual(editableFields(awaitingQc), { item: false, eyes: false, group: false, description: false, appendNote: true, addMedia: true })
})
