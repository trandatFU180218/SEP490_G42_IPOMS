import { useTranslation } from 'react-i18next'
import type { DataTableColumn } from '@/components/common/DataTable'
import { LAB_ORDER_STATUS, type LabOrderSummaryResponse } from '@/types/production'
import { useLabOrderList } from '@/domains/production/hooks/useLabOrders'
import { LabOrderListView } from '@/domains/production/components/LabOrderListView'
import { LabOrderStatusChip } from '@/domains/production/components/LabOrderStatusChip'
import { RESTORE_ENABLED } from '@/domains/production/constants/labLeaderPolicy'
import { RestoreOrderButton } from '@/domains/production/components/RestoreOrderButton'
import { DateTime } from '@/components/common/DateTime'

const CANCELLED_STATUSES = [LAB_ORDER_STATUS.CANCELLED]

/** Cancelled Orders Log (SC-20). The Restore column only shows with RESTORE_ENABLED (labLeaderPolicy.ts). */
export function CancelledOrdersTable({ onFeedback }: { onFeedback: (message: string) => void }) {
  const { t } = useTranslation('production')
  const list = useLabOrderList(CANCELLED_STATUSES, { sort: 'cancelledAt,desc' })
  const columns: DataTableColumn<LabOrderSummaryResponse>[] = [
    { key: 'orderCode', header: t('columns.orderCode'), cell: order => <span className="font-medium">{order.orderCode}</span> },
    { key: 'previousStatus', header: t('columns.previousStatus'), cell: order => order.cancellation ? <LabOrderStatusChip status={order.cancellation.previousStatus} /> : '-' },
    {
      key: 'reason', header: t('columns.reason'), className: 'max-w-80', cell: order => order.cancellation ? <div className="min-w-48 whitespace-normal">
        {order.cancellation.reasonCategory && <p className="text-xs font-medium text-muted-foreground">{t(`reasonCategories.${order.cancellation.reasonCategory}`, { defaultValue: order.cancellation.reasonCategory })}</p>}
        <p className="break-words">{order.cancellation.reason}</p>
      </div> : '-',
    },
    { key: 'cancelledBy', header: t('columns.cancelledBy'), cell: order => order.cancellation?.cancelledBy ?? '-' },
    { key: 'cancelledAt', header: t('columns.cancelledAt'), cell: order => <DateTime value={order.cancellation?.cancelledAt} /> },
    ...(RESTORE_ENABLED ? [{
      key: 'actions',
      header: t('columns.actions'),
      cell: (order: LabOrderSummaryResponse) => order.cancellation?.restorable === false
        ? <span className="text-xs text-muted-foreground">{t('cancelled.notRestorable')}</span>
        : <RestoreOrderButton order={order} onSuccess={onFeedback} />,
    }] : []),
  ]
  return <LabOrderListView list={list} columns={columns} emptyText={t('cancelled.empty')} />
}
