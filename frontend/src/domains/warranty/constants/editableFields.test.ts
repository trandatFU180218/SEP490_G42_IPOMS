import assert from 'node:assert/strict'
import { test } from 'node:test'
import { canUpdateRequestInfo, editableFields } from './warrantyPolicy'

const submitted = { requestStatus: 'SUBMITTED', processingStatus: null, qc: null, ticketId: 1 } as const
const awaitingQc = { requestStatus: 'ACCEPTED', processingStatus: 'AWAITING_QC', qc: null, ticketId: 1 } as const

test('saved evidence can never be removed, only added to', () => {
  for (const request of [submitted, awaitingQc]) {
    const fields = editableFields(request, 'REQUESTER')
    assert.equal('removeMedia' in fields, false)
    assert.equal(fields.addMedia, true)
  }
})

test('the requester corrects a submitted claim and only supplements an accepted one', () => {
  assert.deepEqual(editableFields(submitted, 'REQUESTER'), { item: true, eyes: true, group: true, description: true, appendNote: false, addMedia: true })
  assert.deepEqual(editableFields(awaitingQc, 'REQUESTER'), { item: false, eyes: false, group: false, description: false, appendNote: true, addMedia: true })
})

test('CS only appends a note, without photos, and needs a ticket', () => {
  const noteOnly = { item: false, eyes: false, group: false, description: false, appendNote: true, addMedia: false }
  assert.deepEqual(editableFields(submitted, 'CS'), noteOnly)
  assert.deepEqual(editableFields(awaitingQc, 'CS'), noteOnly)
  assert.equal(canUpdateRequestInfo({ ...submitted, ticketId: null }, 'CS'), false)
  assert.equal(canUpdateRequestInfo({ ...submitted, requestStatus: 'CANCELLED' }, 'CS'), false)
})
