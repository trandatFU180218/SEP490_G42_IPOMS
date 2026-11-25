import type { ApprovalRequestResponse } from '@/types/finance'

export interface ApprovalRequestDto {
  id: number
  requestCode: string
  type: ApprovalRequestResponse['type']
  status: ApprovalRequestResponse['status']
  target: {
    dealerId: number
    dealerCode: string
    dealerName: string
    orderId: number | null
    orderCode: string | null
    holdDiscount: boolean
    holdCredit: boolean
  }
  requestedValue: number
  permittedValue: number
  currentDiscountPct: number | null
  requestedBy: { id: number; username: string } | null
  requestedAt: string
  reason: string | null
  decidedBy: { id: number; username: string } | null
  decidedAt: string | null
  decisionNote: string | null
  /** develop 9bb6fe7: why the system closed the request. */
  closedReason?: string | null
  version: number
  orderDetail: { wholesaleTotal: number } | null
  dealerDetail: { discountPercent: number } | null
  warrantyDetail?: ApprovalRequestResponse['warranty']
}

export function toApprovalRequest(row: ApprovalRequestDto | ApprovalRequestResponse): ApprovalRequestResponse {
  if (!('target' in row)) return row
  const { target } = row
  return {
    id: row.id, version: row.version, requestCode: row.requestCode, type: row.type, status: row.status,
    dealerId: target.dealerId, dealerCode: target.dealerCode, dealerName: target.dealerName,
    requestedBy: row.requestedBy?.username ?? '', requestedAt: row.requestedAt, reason: row.reason,
    salesName: row.requestedBy?.username, decidedBy: row.decidedBy?.username ?? null,
    decidedAt: row.decidedAt, decisionNote: row.decisionNote, closedReason: row.closedReason ?? null,
    currentDiscount: row.currentDiscountPct ?? row.dealerDetail?.discountPercent ?? null,
    maxDiscount: row.permittedValue,
    requestedDiscount: row.type === 'WARRANTY_PRICE' ? null : row.requestedValue,
    order: target.orderId == null ? null : {
      orderId: target.orderId, orderCode: target.orderCode ?? '',
      total: row.orderDetail?.wholesaleTotal ?? 0, holdDiscount: target.holdDiscount, holdCredit: target.holdCredit,
    },
    warranty: row.warrantyDetail ?? null,
  }
}
