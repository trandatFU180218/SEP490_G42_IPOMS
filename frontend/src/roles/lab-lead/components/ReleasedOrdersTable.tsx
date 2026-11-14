import { useTranslation } from 'react-i18next'
import { OrderCodeLabel } from '@/components/common/OrderCodeLabel'
import type { DataTableColumn } from '@/components/common/DataTable'
import { LAB_ORDER_STATUS, type LabOrderSummaryResponse } from '@/types/production'
import { formatDate } from '@/utils/format'
import { SHOW_CUSTOMER_NAME } from '@/domains/production/constants/labLeaderPolicy'
import { useLabOrderList } from '@/domains/production/hooks/useLabOrders'
import { CancelOrderButton } from '@/domains/production/components/CancelOrderButton'
import { LabOrderListView } from '@/domains/production/components/LabOrderListView'
import { LabOrderStatusChip } from '@/domains/production/components/LabOrderStatusChip'

const RELEASED_STATUSES = [LAB_ORDER_STATUS.READY_FOR_PRODUCTION, LAB_ORDER_STATUS.IN_PROCESS]

/** B2: released orders that can still be cancelled. Production monitoring itself is out of scope here. */
// PENDING: chờ DN chốt – xem labLeaderPolicy.ts (B2: CANCELLABLE_STATUSES)
export function ReleasedOrdersTable({ onFeedback }: { onFeedback: (message: string) => void }) {
  const { t } = useTranslation('production')
  const list = useLabOrderList(RELEASED_STATUSES)
  const columns: DataTableColumn<LabOrderSummaryResponse>[] = [
    { key: 'orderCode', wrap: true, header: t('columns.orderCode'), cell: order => <OrderCodeLabel code={order.orderCode} priority={order.priority} dueDate={order.dueDate} /> },
    // PENDING: chờ DN chốt – xem labLeaderPolicy.ts (SHOW_CUSTOMER_NAME)
    ...(SHOW_CUSTOMER_NAME ? [{ key: 'customer', header: t('columns.customer'), cell: (order: LabOrderSummaryResponse) => order.customerName }] : []),
    { key: 'items', header: t('columns.items'), cell: order => order.itemCount, className: 'text-right' },
    { key: 'dueDate', header: t('columns.dueDate'), cell: order => formatDate(order.dueDate) },
    { key: 'status', header: t('columns.status'), cell: order => <LabOrderStatusChip status={order.status} /> },
    { key: 'actions', header: t('columns.actions'), cell: order => <CancelOrderButton order={order} onSuccess={onFeedback} /> },
  ]
  return <LabOrderListView list={list} columns={columns} emptyText={t('released.empty')} />
}
