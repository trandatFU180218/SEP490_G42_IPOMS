import { Button } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate } from 'react-router'
import { OrderCodeLabel } from '@/components/common/OrderCodeLabel'
import type { DataTableColumn } from '@/components/common/DataTable'
import { RowActions, type RowMenuAction } from '@/components/common/RowActions'
import { ROUTES } from '@/constants/routes'
import { LAB_ORDER_STATUS, type LabOrderSummaryResponse } from '@/types/production'
import { formatDate } from '@/utils/format'
import { SHOW_CUSTOMER_NAME, canCancel } from '@/domains/production/constants/labLeaderPolicy'
import { useLabOrderList } from '@/domains/production/hooks/useLabOrders'
import { CancelOrderDialog } from '@/domains/production/components/CancelOrderButton'
import { CannotProduceDialog } from '@/domains/production/components/CannotProduceDialog'
import { CannotProduceLabel } from '@/domains/production/components/CannotProduceLabel'
import { ChangeRequestChip } from '@/domains/production/components/ChangeRequestBanner'
import { ExpectedDateBadge } from '@/domains/production/components/ExpectedDateBadge'
import { LabOrderListView } from '@/domains/production/components/LabOrderListView'
import { LabOrderStatusChip } from '@/domains/production/components/LabOrderStatusChip'
import { WaitingBlankDialog } from '@/domains/production/components/WaitingBlankDialog'

const QUEUE_STATUSES = [LAB_ORDER_STATUS.RECEIVED, LAB_ORDER_STATUS.WAITING_BLANK]

/** A1: Received and Waiting Blank orders; orders still flagged On Hold are excluded by the server. */
export function ReviewQueueTable({ onFeedback }: { onFeedback: (message: string) => void }) {
  const { t } = useTranslation('production')
  const navigate = useNavigate()
  const list = useLabOrderList(QUEUE_STATUSES, { onHold: false })
  const [waitingTarget, setWaitingTarget] = useState<LabOrderSummaryResponse | null>(null)
  const [cannotTarget, setCannotTarget] = useState<LabOrderSummaryResponse | null>(null)
  const [cancelTarget, setCancelTarget] = useState<LabOrderSummaryResponse | null>(null)
  const openSetup = (order: LabOrderSummaryResponse) => navigate(generatePath(ROUTES.PRODUCTION_ORDER_SETUP, { orderId: String(order.id) }))

  const columns: DataTableColumn<LabOrderSummaryResponse>[] = [
    { key: 'orderCode', wrap: true, header: t('columns.orderCode'), cell: order => <OrderCodeLabel code={order.orderCode} priority={order.priority} dueDate={order.dueDate} /> },
    // PENDING: chờ DN chốt – xem labLeaderPolicy.ts (SHOW_CUSTOMER_NAME)
    ...(SHOW_CUSTOMER_NAME ? [{ key: 'customer', header: t('columns.customer'), cell: (order: LabOrderSummaryResponse) => order.customerName }] : []),
    { key: 'items', header: t('columns.items'), cell: order => order.itemCount, className: 'text-right' },
    { key: 'dueDate', header: t('columns.dueDate'), cell: order => formatDate(order.dueDate) },
    {
      key: 'status', wrap: true, header: t('columns.status'), cell: order => <div className="table-actions">
        <LabOrderStatusChip status={order.status} />
        {order.status === LAB_ORDER_STATUS.WAITING_BLANK && <ExpectedDateBadge date={order.expectedBlankDate} />}
        <CannotProduceLabel report={order.cannotProduce} />
        <ChangeRequestChip state={order.changeRequestState} />
      </div>,
    },
    {
      // One primary action on the row; the other decisions sit in the "⋯" menu so the column never overflows.
      key: 'actions', header: t('columns.actions'), cell: order => {
        const waiting = order.status === LAB_ORDER_STATUS.WAITING_BLANK
        // A flagged order waits for CS (reject or clarify); Lab cannot continue the review meanwhile.
        const reviewable = !order.cannotProduce
        const menu: RowMenuAction[] = [
          ...(reviewable ? [
            { id: 'waiting', label: t(waiting ? 'actions.updateExpectedDate' : 'actions.waitingBlank'), onAction: () => setWaitingTarget(order) },
            { id: 'cannot', label: t('actions.cannotProduce'), onAction: () => setCannotTarget(order) },
          ] : []),
          // PENDING: chờ DN chốt – xem labLeaderPolicy.ts (B2: CANCEL_ENABLED, CANCELLABLE_STATUSES)
          ...(canCancel(order.status) ? [{ id: 'cancel', label: t('cancel.action'), danger: true, onAction: () => setCancelTarget(order) }] : []),
        ]
        return <RowActions menu={menu} menuLabel={t('actions.more', { code: order.orderCode })}>
          {reviewable && <Button size="sm" variant="primary" onPress={() => openSetup(order)}>
            {t(waiting ? 'actions.resumeReview' : 'actions.setup')}
          </Button>}
        </RowActions>
      },
    },
  ]

  return <>
    <LabOrderListView list={list} columns={columns} emptyText={t('queue.empty')} />
    <WaitingBlankDialog order={waitingTarget} onClose={() => setWaitingTarget(null)} onSuccess={onFeedback} />
    <CannotProduceDialog order={cannotTarget} onClose={() => setCannotTarget(null)} onSuccess={onFeedback} />
    <CancelOrderDialog order={cancelTarget} onClose={() => setCancelTarget(null)} onSuccess={onFeedback} />
  </>
}
