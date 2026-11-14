import type { PageResponse } from '@/types/api'
import type { OrderFilter, RxOrderSummaryResponse } from '@/types/order'
import { LAB_ORDER_STATUS, type LabOrderFilter, type LabOrderStatus, type LabOrderSummaryResponse, type PackingOrderFilter, type PackingOrderResponse } from '@/types/production'

/**
 * GET /rx-orders has one DTO (RxOrderSummaryResponse). The Lab Leader and packing screens keep their own row shapes;
 * these mappers convert, so a backend change touches the DTO and this file only (docs/api-wiring-guide.md).
 */
export const labOrderFilter = ({ statusCodes, ...filter }: LabOrderFilter): OrderFilter => ({ ...filter, statusCodes: statusCodes?.join(',') })
export const packingOrderFilter = (filter: PackingOrderFilter): OrderFilter => ({ ...filter, statusCodes: LAB_ORDER_STATUS.IN_PROCESS })

export const toLabOrderSummary = (row: RxOrderSummaryResponse): LabOrderSummaryResponse => ({
  id: row.id,
  orderCode: row.orderCode ?? '',
  status: row.status as LabOrderStatus,
  customerName: row.customerName ?? '',
  priority: row.priority ?? '',
  dueDate: row.dueDate ?? null,
  itemCount: row.itemCount ?? 0,
  onHold: row.onHold ?? (row.holdCredit || row.holdDiscount),
  expectedBlankDate: row.expectedBlankDate ?? null,
  waitingBlankNote: row.waitingBlankNote ?? null,
  cannotProduce: row.cannotProduce ?? null,
  changeRequestState: row.changeRequestState ?? null,
  cancellation: row.cancellation ?? null,
})

export const toPackingOrder = (row: RxOrderSummaryResponse): PackingOrderResponse => ({
  id: row.id,
  orderCode: row.orderCode ?? '',
  status: row.status as LabOrderStatus,
  priority: row.priority ?? '',
  dueDate: row.dueDate ?? null,
  jobCount: row.jobCount ?? 0,
  finishedJobCount: row.finishedJobCount ?? 0,
  canMarkReady: row.canMarkReady ?? false,
})

export const mapPage = <A, B>(page: PageResponse<A>, map: (row: A) => B): PageResponse<B> => ({ ...page, content: page.content.map(map) })
