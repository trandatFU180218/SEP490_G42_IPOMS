import type { CreditStatus, DealerAccountStatus, DealerCodeStatus } from '../dealer'

/**
 * Dealer DTOs written to the backend (develop DealerController, vn.ipoms.dto.response.dealer). Fields marked "FE keeps"
 * are not in the backend DTO yet: optional, the mappers (domains/dealer/mappers, domains/order/mappers) fill defaults.
 */

/** GET /api/v1/dealers row and GET /api/v1/dealers/me (DealerResponse.java). */
export interface DealerResponse {
  id: number
  dealerCode: string
  name: string
  /** Shown early when missing; submitting an order requires it (MSG-CM-05). */
  taxCode: string | null
  /** Discount the order form proposes for a Sales order (dealer.default_discount_pct). Null for Dealer and Branch accounts
   * (GBR-CM-08): GET /dealers/me and their own GET /dealers/{id} do not send it. */
  defaultDiscountPct: number | null
  /** Sales in charge (current ACTIVE assignment, BE 5266d7f): code sent with a dealer's own order, name in the header. */
  salesEmployeeCode?: string | null
  // ---- FE keeps (BE THIẾU FIELD): dealer list of the Sales / Accountant / Director (UC-SL-01, UC-SL-05, View Dealer List).
  codeStatus?: DealerCodeStatus
  /** dealer.contact_person / phone (DB V11 NOT NULL). */
  contactPerson?: string
  phone?: string
  branchCount?: number
  status?: DealerAccountStatus
  salesEmployeeId?: number | null
  salesName?: string | null
  /** Debt figures (file 00 §6, GBR-AC-04…07): computed by the server at read time, integer VND.
   * creditLimit / paymentTermDays: not sent to a Branch account (GBR-DE-04). */
  creditLimit?: number | null
  paymentTermDays?: number | null
  currentDebt?: number
  openOrders?: number
  creditUsed?: number
  availableCredit?: number
  prepayment?: number
  pendingPayments?: number
  overdueCount?: number
  overdueAmount?: number
  dueSoonCount?: number
  dueSoonAmount?: number
  creditStatus?: CreditStatus
  /** dealer.created_at (Verify Dealer Code list: oldest first, AC-14). */
  createdAt?: string | null
  /** UC-AC-14: username / time of the code verification; null before init-db 18 or while To verify. */
  verifiedBy?: string | null
  verifiedAt?: string | null
  // ---- FE keeps: order header of GET /dealers/me (GBR-CM-11).
  address?: string | null
}

/**
 * GET /api/v1/dealers/{id}/branches: ACTIVE branches of a dealer for the order form dropdown. Backend class
 * vn.ipoms.dto.response.dealer.BranchResponse (same name as the FE branch detail type, so renamed here; question to BE).
 */
export interface BranchOptionResponse {
  id: number
  /** Label of the dropdown. */
  name: string
  // develop 20d264d (BranchResponse): shown in the order header (UC-DE-01).
  branchCode?: string
  address?: string | null
}
