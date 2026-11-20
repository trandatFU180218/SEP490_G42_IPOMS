import type { DealerResponse, PageResponse } from '@/types/api'
import type { DealerDetailResponse, DealerSummaryResponse } from '@/types/dealer'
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
    loginLocked: row.loginLocked ?? (row.status !== 'ACTIVE'),
    maxDiscountPercent: row.maxDiscountPercent ?? systemParamNumber('MAX_DISCOUNT_PERCENT'),
    businessLicenseUrl: row.businessLicenseUrl ?? null, version: row.version ?? 0,
    salesAssignments: row.salesAssignments ?? [], history: row.history ?? [],
  }
}
