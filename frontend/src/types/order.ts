import type { PageParams } from './api'

export const ORDER_STATUS = {
  DRAFT: 'DRAFT',
  SUBMITTED: 'SUBMITTED',
  WAITING_LAB: 'WAITING_LAB',
  IN_PRODUCTION: 'IN_PRODUCTION',
  QC: 'QC',
  READY_TO_SHIP: 'READY_TO_SHIP',
  DELIVERED: 'DELIVERED',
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
