import type { DealerResponse, PageResponse } from '@/types/api'
import type { CreditStatusResponse, DebtBreakdown, DealerDetailResponse, DealerSummaryResponse, DebtPaymentRow } from '@/types/dealer'
import { systemParamNumber } from '@/constants/systemParams'

/**
 * GET /dealers row (backend DealerResponse: id, dealerCode, name, taxCode, defaultDiscountPct) → the list row of the
 * Sales / Accountant / Director screens. The debt and account fields are BE THIẾU FIELD: defaults until the backend sends them.
 */
export const toDealerSummary = (row: DealerResponse): DealerSummaryResponse => ({
  id: row.id,
  dealerCode: row.dealerCode,
  codeStatus: row.codeStatus ?? 'VERIFIED',
  dealerName: row.name,
  taxCode: row.taxCode,
  contactPerson: row.contactPerson ?? '',
  phone: row.phone ?? '',
  branchCount: row.branchCount ?? 0,
  status: row.status ?? 'ACTIVE',
  salesEmployeeId: row.salesEmployeeId ?? null,
  salesName: row.salesName ?? null,
  creditLimit: row.creditLimit ?? 0,
  paymentTermDays: row.paymentTermDays ?? null,
  currentDebt: row.currentDebt ?? 0,
  openOrders: row.openOrders ?? 0,
  creditUsed: row.creditUsed ?? 0,
  availableCredit: row.availableCredit ?? 0,
  prepayment: row.prepayment ?? 0,
  pendingPayments: row.pendingPayments ?? 0,
  overdueCount: row.overdueCount ?? 0,
  overdueAmount: row.overdueAmount ?? 0,
  dueSoonCount: row.dueSoonCount,
  dueSoonAmount: row.dueSoonAmount,
  creditStatus: row.creditStatus ?? 'NORMAL',
  createdAt: row.createdAt ?? null,
})

export const toDealerSummaryPage = (page: PageResponse<DealerResponse>): PageResponse<DealerSummaryResponse> => ({ ...page, content: page.content.map(toDealerSummary) })

export type DealerDetailDto = DealerResponse & Partial<DealerDetailResponse>

export function toDealerDetail(row: DealerDetailDto): DealerDetailResponse {
  return {
    ...toDealerSummary({ ...row, name: row.name ?? row.dealerName ?? '' }),
    address: row.address ?? '', email: row.email ?? null, debtNote: row.debtNote ?? null,
    discountPercent: row.defaultDiscountPct ?? row.discountPercent ?? 0, discountNote: row.discountNote ?? null,
    createdAt: row.createdAt ?? null, createdBy: row.createdBy ?? null,
    verifiedBy: row.verifiedBy ?? null, verifiedAt: row.verifiedAt ?? null,
    loginLocked: row.loginLocked ?? (row.status !== 'ACTIVE'),
    maxDiscountPercent: row.maxDiscountPercent ?? systemParamNumber('MAX_DISCOUNT_PERCENT'),
    businessLicenseUrl: row.businessLicenseUrl ?? null, version: row.version ?? 0,
    salesAssignments: row.salesAssignments ?? [], history: row.history ?? [],
    releasedOrderCodes: row.releasedOrderCodes ?? null,
  }
}

/**
 * GET /dealers/{id}/credit-status (CreditStatusResponse, develop 20d264d). The backend keeps prepayment and pending payments at
 * the top level only and sends the allocations of a payment without its id or time: the breakdown takes them from there.
 * Also reads the FE shape the mock returns.
 */
type CreditPaymentDto = Omit<DebtPaymentRow, 'allocations'> & {
  allocated?: number; status?: string
  allocations: { rxOrderId: number; orderCode: string | null; amount: number; paymentRequestId?: number; allocatedAt?: string | null }[]
}
export type CreditStatusDto = Omit<CreditStatusResponse, 'breakdown'> & {
  breakdown?: (Omit<DebtBreakdown, 'payments' | 'pendingPayments' | 'prepayment'> & { payments: CreditPaymentDto[]; pendingPayments?: number; prepayment?: number }) | null
}
export function toCreditStatus(dto: CreditStatusDto): CreditStatusResponse {
  const breakdown = dto.breakdown
  return {
    ...dto,
    breakdown: breakdown ? {
      orders: breakdown.orders ?? [], openOrders: breakdown.openOrders ?? [],
      payments: (breakdown.payments ?? []).map(payment => ({
        requestId: payment.requestId, requestCode: payment.requestCode, receivedDate: payment.receivedDate, amount: payment.amount, unallocated: payment.unallocated,
        allocations: payment.allocations.map(row => ({ paymentRequestId: row.paymentRequestId ?? payment.requestId, rxOrderId: row.rxOrderId, orderCode: row.orderCode,
          amount: row.amount, allocatedAt: row.allocatedAt ?? null })),
      })),
      pendingPayments: breakdown.pendingPayments ?? dto.pendingPayments, prepayment: breakdown.prepayment ?? dto.prepayment,
    } : null,
  }
}
