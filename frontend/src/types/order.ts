import type { PageParams } from './api'

/**
 * Order statuses from file 00 §2 (Table 2.7). Codes mirror vn.ipoms.entity.enums.OrderStatusCode;
 * display names live in locales/<lang>/orders.json (status.*). On Hold is a flag on Pending orders,
 * not a status. There is no Storage, Packing or Done status.
 * WARRANTY_IN_PROGRESS and CANCELLED are not seeded on the backend yet (BE adds seed row + constant).
 */
export const ORDER_STATUS = {
  DRAFT: 'DRAFT',
  PENDING: 'PENDING',
  /** Returned for Clarification. */
  RETURN: 'RETURN',
  RECEIVED: 'RECEIVED',
  WAITING_BLANK: 'WAITING_BLANK',
  /** Ready for Production. */
  WAITING_FOR_PROCESS: 'WAITING_FOR_PROCESS',
  IN_PROCESS: 'IN_PROCESS',
  READY_TO_DELIVERY: 'READY_TO_DELIVERY',
  ON_DELIVERING: 'ON_DELIVERING',
  SUCCESS_DELIVERY: 'SUCCESS_DELIVERY',
  FAIL_DELIVERY: 'FAIL_DELIVERY',
  /** Rejected (only CS rejects). */
  REJECT: 'REJECT',
  WARRANTY_IN_PROGRESS: 'WARRANTY_IN_PROGRESS',
  CANCELLED: 'CANCELLED',
} as const

export type OrderStatus = (typeof ORDER_STATUS)[keyof typeof ORDER_STATUS]

export type OrderType = 'STOCK' | 'RX'

export interface OrderResponse {
  id: number
  orderCode: string
  orderType: OrderType
  status: OrderStatus
  dealerId: number
  dealerName: string
  totalAmount: number
  createdAt: string
}

export interface OrderFilter extends PageParams {
  keyword?: string
  status?: OrderStatus
  dealerId?: number
}
