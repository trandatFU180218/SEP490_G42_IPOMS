import database from '@/data/mock-data.json'
import { ORDER_CHANGE_ALLOWED_STATUSES, ORDER_CHANGE_REASON_MAX } from '@/constants/orderRules'
import type { LensCatalogItem, OrderChangeRequest, OrderChangeRequestResponse, OrderEye, RxOrderResponse, SaveRxOrderRequest } from '@/types/order'
import { MockApiError, type MockActor } from './mockShared'

// TODO(BE-V11): no DB V11 table for Request Order Change (gap B1); this mock stays until the team decides.
/**
 * Request Order Change on `npm run dev:mock` (file 00 §2, replaces Recall UC-DE-03): the dealer sends the edited order;
 * the server keeps the proposal and the changed fields (old → new) and leaves the order unchanged until CS decides.
 * Stored in localStorage, shared by the seeded orders (mockProduction) and the form orders (mockRxOrder).
 */
const KEY = 'ipoms.mock.order-change-requests'
const lenses = (database.catalog as unknown as { lenses: LensCatalogItem[] }).lenses

/** proposal = the edited order sent by the requester; null on the sample requests of seeded orders (Lab flag only). */
type Stored = OrderChangeRequestResponse & { orderId: number; proposal?: SaveRxOrderRequest | null }

/**
 * Sample requests behind the Lab flag "changeRequest: PENDING" of seeded orders 107 (Received) and 116 (Ready for production),
 * so CS can decide them (UC-CS-02 replaced by Review Order Change Request). No proposal: accepting only clears the Lab lock.
 */
const SEED: Stored[] = [
  { id: 1, orderId: 107, status: 'PENDING', reason: 'Khách đổi độ cầu mắt phải sau khi đo lại.', requestedBy: 'Dealer Head Office', requestedAt: '2026-11-13T09:20:00+07:00',
    changedFields: [{ field: 'items.1.R.sph', oldValue: '-2.25', newValue: '-2.50' }], decisionReason: null, decidedAt: null, proposal: null },
  { id: 2, orderId: 116, status: 'PENDING', reason: 'Đổi ngày hẹn trả theo lịch khách.', requestedBy: 'Nguyễn Thanh Hà', requestedAt: '2026-11-13T15:05:00+07:00',
    changedFields: [{ field: 'expectedDate', oldValue: '2026-11-20', newValue: '2026-11-22' }], decisionReason: null, decidedAt: null, proposal: null },
]

function read(): Stored[] {
  try {
    const saved = localStorage.getItem(KEY)
    return saved ? JSON.parse(saved) as Stored[] : structuredClone(SEED)
  } catch { return structuredClone(SEED) }
}
function save(rows: Stored[]) {
  try { localStorage.setItem(KEY, JSON.stringify(rows)) } catch { throw new MockApiError(507, 'MOCK_STORAGE_FULL', 'Unable to save in this browser.') }
}
/** The change request of the order waiting for CS (one at most). */
export const pendingChangeOf = (orderId: number) => read().find(row => row.orderId === orderId && row.status === 'PENDING') ?? null
export const hasPendingChange = (orderId: number) => !!pendingChangeOf(orderId)

/**
 * CS decides a change request (file 00 §2). Accept → ACCEPTED (the caller applies the proposal); reject → REJECTED with the
 * reason (required, ≤ 255). 409 when the request is no longer pending (MSG-CS-04). Returns the request with its proposal.
 */
export function decideChangeRequest(orderId: number, requestId: number, accepted: boolean, reason: string | undefined) {
  const rows = read()
  const row = rows.find(item => item.id === requestId && item.orderId === orderId)
  if (!row) throw new MockApiError(404, 'NOT_FOUND', 'The change request does not exist.')
  if (row.status !== 'PENDING') throw new MockApiError(409, 'ORDER_STATE_CHANGED', 'The change request has already been decided. The screen has been refreshed.')
  const text = (reason ?? '').trim()
  if (!accepted && !text) throw new MockApiError(400, 'VALIDATION_FAILED', 'The reason field is required.', [{ field: 'reason', message: 'Required.' }])
  if (text.length > ORDER_CHANGE_REASON_MAX) throw new MockApiError(400, 'VALIDATION_FAILED', `Exceeds the maximum length of ${ORDER_CHANGE_REASON_MAX} characters.`, [{ field: 'reason', message: 'Too long.' }])
  Object.assign(row, { status: accepted ? 'ACCEPTED' : 'REJECTED', decisionReason: accepted ? null : text, decidedAt: new Date().toISOString() })
  save(rows)
  return row
}

export function changeRequestsOf(orderId: number): OrderChangeRequestResponse[] {
  return read().filter(row => row.orderId === orderId).sort((a, b) => b.requestedAt.localeCompare(a.requestedAt)).map(({ orderId: _orderId, proposal: _proposal, ...row }) => row)
}

const EYE_KEYS: (keyof OrderEye)[] = ['sph', 'cyl', 'axis', 'addPower', 'pdFar', 'pdNear', 'decentration', 'base', 'dia', 'quantity', 'prism']
const text = (value: unknown) => value === null || value === undefined || value === '' ? '-' : String(value)

/** Changed fields between the current order and the proposal, labelled with stable keys (locale: orders.change.fields). */
function diff(order: RxOrderResponse, proposal: OrderChangeRequest['order']) {
  const changes: { field: string; oldValue: string; newValue: string }[] = []
  const add = (field: string, oldValue: unknown, newValue: unknown) => { if (text(oldValue) !== text(newValue)) changes.push({ field, oldValue: text(oldValue), newValue: text(newValue) }) }
  add('customerName', order.customerName, proposal.customerName)
  add('storeStaffName', order.storeStaffName, proposal.storeStaffName)
  add('expectedDate', order.expectedDate, proposal.expectedDate)
  add('note', order.note, proposal.note)
  const count = Math.max(order.items.length, proposal.items.length)
  for (let index = 0; index < count; index++) {
    const before = order.items[index], after = proposal.items[index]
    add(`items.${index + 1}.lens`, before?.lensName, lenses.find(lens => lens.id === after?.lensId)?.nameDaisy)
    for (const side of ['R', 'L'] as const) {
      const old = before?.eyes.find(eye => eye.side === side), next = after?.eyes.find(eye => eye.side === side)
      EYE_KEYS.forEach(key => add(`items.${index + 1}.${side}.${key}`, old?.[key], next?.[key]))
    }
  }
  const services = (ids: number[]) => ids.slice().sort((a, b) => a - b).join(', ')
  add('services', services(order.additionalServices.map(service => service.additionalServiceId)), services(proposal.additionalServiceIds ?? []))
  return changes
}

/** POST /rx-orders/{id}/change-requests. `order` is the current order as the actor may see it (scope already checked). */
export function createChangeRequest(order: RxOrderResponse, body: OrderChangeRequest, actor: MockActor): OrderChangeRequestResponse {
  const reason = (body?.reason ?? '').trim()
  if (!reason) throw new MockApiError(400, 'VALIDATION_FAILED', 'The reason field is required.', [{ field: 'reason', message: 'Required.' }])
  if (reason.length > ORDER_CHANGE_REASON_MAX) throw new MockApiError(400, 'VALIDATION_FAILED', `Exceeds the maximum length of ${ORDER_CHANGE_REASON_MAX} characters.`, [{ field: 'reason', message: 'Too long.' }])
  if (!ORDER_CHANGE_ALLOWED_STATUSES.includes(order.status)) throw new MockApiError(409, 'ORDER_CHANGE_NOT_ALLOWED', `Order ${order.orderCode} can no longer be changed. Please contact CS for support.`)
  const rows = read()
  if (rows.some(row => row.orderId === order.id && row.status === 'PENDING')) throw new MockApiError(409, 'ORDER_CHANGE_PENDING', `Order ${order.orderCode} already has a change request in progress.`)
  const changedFields = diff(order, body.order)
  if (!changedFields.length) throw new MockApiError(400, 'ORDER_CHANGE_EMPTY', 'Nothing has been changed on the order.')
  const request: Stored = {
    id: Math.max(0, ...rows.map(row => row.id)) + 1, orderId: order.id, status: 'PENDING', reason, requestedBy: actor.name,
    requestedAt: new Date().toISOString(), changedFields, decisionReason: null, decidedAt: null, proposal: structuredClone(body.order),
  }
  save([...rows, request])
  const { orderId: _orderId, proposal: _proposal, ...response } = request
  return response
}
