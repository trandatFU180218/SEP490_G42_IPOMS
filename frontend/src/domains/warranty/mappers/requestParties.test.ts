import assert from 'node:assert/strict'
import { test } from 'node:test'
import { requestParties } from './requestParties'

const request = { dealerName: 'Dealer A', branchName: 'Branch 1', submittedBy: 'branch_a1' }

test('CS sees the dealer, the branch and who submitted the request', () => {
  assert.deepEqual(requestParties(request, false), { dealer: 'Dealer A · Branch 1', submitter: 'branch_a1' })
})

test('a head office request shows the dealer only', () => {
  assert.equal(requestParties({ ...request, branchName: null }, false).dealer, 'Dealer A')
})

test('factory roles get neither the dealer nor the submitter, whose account name identifies the dealer', () => {
  assert.deepEqual(requestParties(request, true), { dealer: null, submitter: null })
})

test('no dealer row when the server sends no dealer name', () => {
  assert.equal(requestParties({ ...request, dealerName: null }, false).dealer, null)
})
