import { useTranslation } from 'react-i18next'
import type { DataTableColumn } from '@/components/common/DataTable'
import { LAB_ORDER_STATUS, type LabOrderSummaryResponse } from '@/types/production'
import { formatDate } from '@/utils/format'
import { useLabOrderList } from '@/domains/production/hooks/useLabOrders'
import { CancelOrderButton } from '@/domains/production/components/CancelOrderButton'
import { LabOrderListView } from '@/domains/production/components/LabOrderListView'
import { LabOrderStatusChip } from '@/domains/production/components/LabOrderStatusChip'

const RELEASED_STATUSES = [LAB_ORDER_STATUS.WAITING_FOR_PROCESS, LAB_ORDER_STATUS.IN_PROCESS]

/** B2: released orders that can still be cancelled. Production monitoring itself is out of scope here. */
// PENDING: chờ DN chốt – xem labLeaderPolicy.ts (B2: CANCELLABLE_STATUSES)
export function ReleasedOrdersTable({ onFeedback }: { onFeedback: (message: string) => void }) {
  const { t } = useTranslation('production')
  const list = useLabOrderList(RELEASED_STATUSES)
  const columns: DataTableColumn<LabOrderSummaryResponse>[] = [
    { key: 'orderCode', header: t('columns.orderCode'), cell: order => <span className="font-medium">{order.orderCode}</span> },
    { key: 'dealer', header: t('columns.dealer'), cell: order => order.branchName ? `${order.dealerName} · ${order.branchName}` : order.dealerName },
    { key: 'customer', header: t('columns.customer'), cell: order => order.customerName },
    { key: 'items', header: t('columns.items'), cell: order => order.itemCount, className: 'text-right' },
    { key: 'dueDate', header: t('columns.dueDate'), cell: order => formatDate(order.dueDate) },
    { key: 'status', header: t('columns.status'), cell: order => <LabOrderStatusChip status={order.status} /> },
    { key: 'actions', header: t('columns.actions'), cell: order => <CancelOrderButton order={order} onSuccess={onFeedback} /> },
  ]
  return <LabOrderListView list={list} columns={columns} emptyText={t('released.empty')} />
}
