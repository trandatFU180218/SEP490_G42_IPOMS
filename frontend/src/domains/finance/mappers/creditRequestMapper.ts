import type { CreditRequestPageResponse, CreditRequestResponse, CreditSnapshot, HoldReason } from '@/types/finance'

/** CreditRequestResponse of the BE (develop 3abe8a3, CreditRequestController). */
export interface CreditRequestDto {
  id: number
  requestCode: string
  type: CreditRequestResponse['type']
  status: CreditRequestResponse['status']
  dealer: { id: number; code: string; name: string }
  heldOrder: {
    id: number; code: string; total: number; holdCredit: boolean; holdDiscount: boolean; status: string
    holdReasons: string[]; branchName: string | null; submittedAt: string | null; pairCount: number
  } | null
  proposedLimit: number | null
  approvedLimit: number | null
  snapshot: CreditSnapshot
  current: CreditSnapshot | null
  pendingPayments: number | null
  reason: string | null
  requestedBy: { id: number; username: string } | null
  requestedAt: string
  decidedBy: { id: number; username: string } | null
  decidedAt: string | null
  decisionNote: string | null
  /** develop 9cb3aa6…8d681ef: why the system closed the request (order changed, dealer locked…). */
  closedReason?: string | null
  salesName: string | null
  dealerOverdue: boolean
  version: number
  /** Approve of RAISE_LIMIT only: orders the new limit released (MSG-AC-42). */
  releasedOrderCodes?: string[] | null
  /** Detail only: files of the request; url = GET /credit-requests/{id}/attachments/{fileId} (needs the token). */
  attachments?: { id: number; fileName: string; mimeType: string | null; fileSize: number | null; uploadedAt: string | null; url: string }[]
}

type CreditRequestPageDto = Omit<CreditRequestPageResponse, 'content'> & { content: (CreditRequestDto | CreditRequestResponse)[] }

const isDto = (row: CreditRequestDto | CreditRequestResponse): row is CreditRequestDto => 'dealer' in row

/** Hold reasons the FE shows: only the credit limit holds an order (file 00 §6); DISCOUNT stays on holdDiscount. */
const toHoldReasons = (reasons: string[]): HoldReason[] => reasons.filter((reason): reason is HoldReason => reason === 'OVER_LIMIT')

/** CreditRequestResponse of the BE → the screen (closedReason since develop 8d681ef). The mock already sends the FE shape. */
export function toCreditRequest(row: CreditRequestDto | CreditRequestResponse): CreditRequestResponse {
  if (!isDto(row)) return row
  const order = row.heldOrder
  return {
    id: row.id,
    requestCode: row.requestCode,
    type: row.type,
    status: row.status,
    dealerId: row.dealer.id,
    dealerCode: row.dealer.code,
    dealerName: row.dealer.name,
    requestedBy: row.requestedBy?.username ?? '',
    requestedAt: row.requestedAt,
    reason: row.reason,
    decidedBy: row.decidedBy?.username ?? null,
    decidedAt: row.decidedAt,
    decisionNote: row.decisionNote,
    closedReason: row.closedReason ?? null,
    snapshot: row.snapshot,
    proposedLimit: row.proposedLimit,
    approvedLimit: row.approvedLimit,
    heldOrder: order ? {
      orderId: order.id, orderCode: order.code, total: order.total, holdReasons: toHoldReasons(order.holdReasons),
      branchName: order.branchName, submittedAt: order.submittedAt, pairCount: order.pairCount, holdCredit: order.holdCredit, holdDiscount: order.holdDiscount,
    } : null,
    salesName: row.salesName,
    dealerOverdue: row.dealerOverdue,
    version: row.version,
    releasedOrderCodes: row.releasedOrderCodes ?? null,
    attachments: (row.attachments ?? []).map(file => ({ id: file.id, name: file.fileName, mimeType: file.mimeType })),
  }
}

export const toCreditRequestPage = (page: CreditRequestPageDto): CreditRequestPageResponse =>
  ({ ...page, content: page.content.map(toCreditRequest), pendingByType: page.pendingByType ?? [] })
