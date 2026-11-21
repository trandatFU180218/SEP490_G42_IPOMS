import { factoryDateTime } from '@/constants/dateRules'
import database from '@/data/mock-data.json'
import { RECALL_ALLOWED_STATUSES, RECALL_REASON_MAX } from '@/constants/orderRules'
import type { CreateRecallRequest, RecallRequestResponse, RxOrderResponse } from '@/types/order'
import type { RecallInfoResponse } from '@/types/production'
import { MockApiError, type MockActor } from './mockShared'

/**
 * Recall requests on `npm run dev:mock` (UC-DE-03, decided 03/11; DB recall_request). One store for the seeded orders
 * (mockProduction) and the form orders (mockRxOrder); the Lab reads the pending one (setup locked, JOB start blocked).
 * Seed: data/mock-data.json → recallRequests.
 */
const KEY = 'ipoms.mock.recall-requests.v1'
type Stored = RecallRequestResponse & { orderId: number }
const SEED = (database as unknown as { recallRequests: Stored[] }).recallRequests

function read(): Stored[] {
  try { const raw = localStorage.getItem(KEY); return raw ? JSON.parse(raw) as Stored[] : [...SEED] } catch { return [...SEED] }
}

export function recallRequestsOf(orderId: number): RecallRequestResponse[] {
  return read().filter(row => row.orderId === orderId).sort((a, b) => b.requestedAt.localeCompare(a.requestedAt)).map(({ orderId: _orderId, ...row }) => row)
}

/** Pending recall of an order, for the Lab (setup lock, JOB start). */
export function pendingRecallOf(orderId: number): RecallInfoResponse | null {
  const row = read().find(item => item.orderId === orderId && item.status === 'PENDING')
  return row ? { status: row.status, reason: row.reason, requestedBy: row.requestedBy, requestedAt: row.requestedAt } : null
}

/** POST /rx-orders/{id}/recall-requests. `order` is the order as the actor may see it (scope already checked). */
export function createRecallRequest(order: Pick<RxOrderResponse, 'id' | 'orderCode' | 'status'>, body: CreateRecallRequest, actor: MockActor): RecallRequestResponse {
  const reason = (body?.reason ?? '').trim()
  if (!reason) throw new MockApiError(400, 'VALIDATION_FAILED', 'The recall reason is required.', [{ field: 'reason', message: 'Required.' }])
  if (reason.length > RECALL_REASON_MAX) throw new MockApiError(400, 'VALIDATION_FAILED', `Exceeds the maximum length of ${RECALL_REASON_MAX} characters.`, [{ field: 'reason', message: 'Too long.' }])
  // GBR-DE-01 / MSG-DE-02: production started (or another status) → the state changed for the caller.
  if (!RECALL_ALLOWED_STATUSES.includes(order.status)) throw new MockApiError(409, 'ORDER_STATE_CHANGED', `Order ${order.orderCode} is already in process and can no longer be recalled.`)
  const rows = read()
  if (rows.some(row => row.orderId === order.id && row.status === 'PENDING')) throw new MockApiError(409, 'RECALL_PENDING', `Order ${order.orderCode} already has a recall request in progress.`)
  const request: Stored = {
    id: Math.max(0, ...rows.map(row => row.id)) + 1, orderId: order.id, status: 'PENDING', reason, requestedBy: actor.name,
    requestedAt: factoryDateTime(), decidedBy: null, decidedAt: null, decisionNote: null,
  }
  try { localStorage.setItem(KEY, JSON.stringify([...rows, request])) } catch { throw new MockApiError(507, 'MOCK_STORAGE_FULL', 'Unable to save in this browser.') }
  const { orderId: _orderId, ...response } = request
  return response
}

export const hasPendingRecall = (orderId: number) => !!pendingRecallOf(orderId)

/**
 * UC-CS-02: CS approves (the caller returns the order for clarification, GBR-DE-03) or declines with the reason (required,
 * ≤ 255, decision_note). 409 when the request is no longer pending (MSG-CS-04).
 */
export function decideRecallRequest(orderId: number, requestId: number, approved: boolean, note: string | undefined, by: string): RecallRequestResponse {
  const rows = read()
  const row = rows.find(item => item.id === requestId && item.orderId === orderId)
  if (!row) throw new MockApiError(404, 'RESOURCE_NOT_FOUND', 'The recall request does not exist.')
  if (row.status !== 'PENDING') throw new MockApiError(409, 'ORDER_STATE_CHANGED', 'The recall request has already been decided. The screen has been refreshed.')
  const text = (note ?? '').trim()
  if (!approved && !text) throw new MockApiError(400, 'VALIDATION_FAILED', 'The reason field is required.', [{ field: 'note', message: 'Required.' }])
  if (text.length > RECALL_REASON_MAX) throw new MockApiError(400, 'VALIDATION_FAILED', `Exceeds the maximum length of ${RECALL_REASON_MAX} characters.`, [{ field: 'note', message: 'Too long.' }])
  Object.assign(row, { status: approved ? 'APPROVED' : 'DECLINED', decidedBy: by, decidedAt: factoryDateTime(), decisionNote: text || null })
  try { localStorage.setItem(KEY, JSON.stringify(rows)) } catch { throw new MockApiError(507, 'MOCK_STORAGE_FULL', 'Unable to save in this browser.') }
  const { orderId: _orderId, ...response } = row
  return response
}

/** Order of a recall request (BE 3abe8a3 decides a request by its id only: POST /rx-orders/recall-requests/{id}/decide). */
export function recallOrderIdOf(requestId: number): number | null {
  return read().find(item => item.id === requestId)?.orderId ?? null
}
