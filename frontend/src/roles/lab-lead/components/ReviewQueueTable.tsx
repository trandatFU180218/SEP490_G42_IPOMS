import { Button } from '@heroui/react'
import { Ban, CalendarClock, ClipboardCheck, CirclePause, Play } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate } from 'react-router'
import { OrderCodeLabel } from '@/components/common/OrderCodeLabel'
import type { DataTableColumn } from '@/components/common/DataTable'
import { ROUTES } from '@/constants/routes'
import { LAB_ORDER_STATUS, type LabOrderSummaryResponse } from '@/types/production'
import { formatDate } from '@/utils/format'
import { SHOW_CUSTOMER_NAME } from '@/domains/production/constants/labLeaderPolicy'
import { useLabOrderList } from '@/domains/production/hooks/useLabOrders'
import { CancelOrderButton } from '@/domains/production/components/CancelOrderButton'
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
  const openSetup = (order: LabOrderSummaryResponse) => navigate(generatePath(ROUTES.PRODUCTION_ORDER_SETUP, { orderId: String(order.id) }))

  const columns: DataTableColumn<LabOrderSummaryResponse>[] = [
    { key: 'orderCode', header: t('columns.orderCode'), cell: order => <OrderCodeLabel code={order.orderCode} priority={order.priority} dueDate={order.dueDate} /> },
    // PENDING: chờ DN chốt – xem labLeaderPolicy.ts (SHOW_CUSTOMER_NAME)
    ...(SHOW_CUSTOMER_NAME ? [{ key: 'customer', header: t('columns.customer'), cell: (order: LabOrderSummaryResponse) => order.customerName }] : []),
    { key: 'items', header: t('columns.items'), cell: order => order.itemCount, className: 'text-right' },
    { key: 'dueDate', header: t('columns.dueDate'), cell: order => formatDate(order.dueDate) },
    {
      key: 'status', header: t('columns.status'), cell: order => <div className="table-actions">
        <LabOrderStatusChip status={order.status} />
        {order.status === LAB_ORDER_STATUS.WAITING_BLANK && <ExpectedDateBadge date={order.expectedBlankDate} />}
        <CannotProduceLabel report={order.cannotProduce} />
        <ChangeRequestChip state={order.changeRequestState} />
      </div>,
    },
    {
      key: 'actions', header: t('columns.actions'), cell: order => {
        const waiting = order.status === LAB_ORDER_STATUS.WAITING_BLANK
        // A flagged order waits for CS (reject or clarify); Lab cannot continue the review meanwhile.
        const reviewable = !order.cannotProduce
        return <div className="flex items-center gap-2">
          {reviewable && <Button size="sm" variant="primary" onPress={() => openSetup(order)}>
            {waiting ? <Play size={14} aria-hidden="true" /> : <ClipboardCheck size={14} aria-hidden="true" />}{t(waiting ? 'actions.resumeReview' : 'actions.setup')}
          </Button>}
          {reviewable && <Button size="sm" variant="outline" onPress={() => setWaitingTarget(order)}>
            {waiting ? <CalendarClock size={14} aria-hidden="true" /> : <CirclePause size={14} aria-hidden="true" />}{t(waiting ? 'actions.updateExpectedDate' : 'actions.waitingBlank')}
          </Button>}
          {reviewable && <Button size="sm" variant="outline" onPress={() => setCannotTarget(order)}><Ban size={14} aria-hidden="true" />{t('actions.cannotProduce')}</Button>}
          <CancelOrderButton order={order} onSuccess={onFeedback} />
        </div>
      },
    },
  ]

  return <>
    <LabOrderListView list={list} columns={columns} emptyText={t('queue.empty')} />
    <WaitingBlankDialog order={waitingTarget} onClose={() => setWaitingTarget(null)} onSuccess={onFeedback} />
    <CannotProduceDialog order={cannotTarget} onClose={() => setCannotTarget(null)} onSuccess={onFeedback} />
  </>
}
