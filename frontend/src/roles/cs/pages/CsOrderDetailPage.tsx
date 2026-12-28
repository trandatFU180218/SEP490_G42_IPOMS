import { Button } from '@heroui/react'
import { Printer } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate } from 'react-router'
import { isFreeWarrantyOrder } from '@/constants/orderCode'
import { DISPATCH_STATUSES, RECALL_ALLOWED_STATUSES, canCsWithdrawReturned } from '@/constants/orderRules'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { notify } from '@/services/feedbackStore'
import type { OrderDeliveryResponse, RxOrderResponse } from '@/types/order'
import { DeliveryResultDialog, DispatchDialog } from '@/domains/delivery/components/DeliveryDialogs'
import { CsOrderDialog, type CsDialog } from '@/domains/order/components/CsOrderDialogs'
import { WithdrawOrderDialog } from '@/domains/order/components/WithdrawOrderDialog'
import { OrderDetailPage } from '@/domains/order/pages/OrderDetailPage'
import { useCreateWarrantyTicket } from '@/domains/warranty/hooks/useWarrantyTickets'

/**
 * CS / Lab order detail (UC-CS-10): the shared order detail without prices, with the action allowed by the status:
 * Pending → Received / Return (UC-CS-01); recall request waiting → approve / decline (UC-CS-02); Received with
 * Cannot produce or Waiting blank → Reject (UC-CS-12); Ready to delivery / pairs not sent → On delivering (UC-CS-08);
 * delivery without result → Record result (UC-CS-03); Success delivery → create / view the warranty ticket (UC-CS-04/05);
 * a returned "-BH" warranty order → Withdraw, with the return reason above (UC-CS-14 step 8.1).
 */
export function CsOrderDetailPage() {
  return (
    <OrderDetailPage
      renderActions={order => <CsOrderActions order={order} />}
      renderDeliveryAction={(order, delivery) => <RecordResultButton order={order} delivery={delivery} />}
    />
  )
}

function CsOrderActions({ order }: { order: RxOrderResponse }) {
  const { t } = useTranslation('orders')
  const navigate = useNavigate()
  const errorMessage = useApiErrorMessage()
  const [dialog, setDialog] = useState<CsDialog | null>(null)
  const [dispatching, setDispatching] = useState(false)
  const [withdrawing, setWithdrawing] = useState(false)
  const createTicket = useCreateWarrantyTicket()
  const pending = order.recallRequests?.find(request => request.status === 'PENDING')
  const canSend = DISPATCH_STATUSES.includes(order.status) && (order.itemProgress ?? []).some(item => item.readyToSend)
  const ticketPath = (id: number) => generatePath(ROUTES.WARRANTY_TICKET_DETAIL, { ticketId: String(id) })

  // One primary action at most: the next step of the order.
  const actions = pending ? (
    // GBR-DE-01: once production has started the recall can only be declined (MSG-DE-02).
    <>
      {RECALL_ALLOWED_STATUSES.includes(order.status) && (
        <Button variant="primary" onPress={() => setDialog({ kind: 'approveRecall', request: pending })}>
          {t('cs.actions.approveRecall')}
        </Button>
      )}
      <Button variant="outline" onPress={() => setDialog({ kind: 'declineRecall', request: pending })}>
        {t('cs.actions.declineRecall')}
      </Button>
    </>
  ) : canCsWithdrawReturned(order) ? (
    // Director rejected the discount, the Accountant the credit, or CS accepted a recall: the request stays Chargeable.
    <Button variant="danger" onPress={() => setWithdrawing(true)}>
      {t('withdraw.action')}
    </Button>
  ) : order.status === 'PENDING' ? (
    <>
      {/* A free "-BH" order cannot be returned (file 00 §5, 03/12/2026). */}
      {!isFreeWarrantyOrder(order) && (
        <Button variant="outline" onPress={() => setDialog({ kind: 'return' })}>
          {t('cs.actions.return')}
        </Button>
      )}
      <Button variant="primary" className="button--success" onPress={() => setDialog({ kind: 'receive' })}>
        {t('cs.actions.receive')}
      </Button>
    </>
  ) : // A free "-BH" order is cancelled by the Lab Leader, not rejected by CS; BE also refuses an order on hold (credit / discount).
    ((order.status === 'RECEIVED' && order.cannotProduce) || order.status === 'WAITING_BLANK') &&
    !isFreeWarrantyOrder(order) && !order.holdCredit && !order.holdDiscount ? (
    <Button variant="danger" onPress={() => setDialog({ kind: 'reject' })}>
      {t('cs.actions.reject')}
    </Button>
  ) : canSend ? (
    <Button variant="primary" onPress={() => setDispatching(true)}>
      {t('cs.actions.dispatch')}
    </Button>
  ) : order.status === 'SUCCESS_DELIVERY' && !order.warrantyTicketId ? (
    <Button
      variant="primary"
      isPending={createTicket.isPending}
      onPress={() =>
        createTicket.mutate(order.id, {
          onSuccess: ticket => {
            notify('success', t('cs.saved'))
            navigate(ticketPath(ticket.id))
          },
          onError: error => notify('danger', errorMessage(error)),
        })
      }
    >
      {t('cs.actions.createTicket')}
    </Button>
  ) : null

  return (
    <>
      <Button variant="outline" onPress={() => navigate(`${ROUTES.ORDER_PRINT}?ids=${order.id}`)}>
        <Printer size={15} aria-hidden="true" />
        {t('cs.actions.print')}
      </Button>
      {order.warrantyTicketId && (
        <Button variant="outline" onPress={() => navigate(ticketPath(order.warrantyTicketId as number))}>
          {t('cs.actions.viewTicket')}
        </Button>
      )}
      {actions}
      {dialog && <CsOrderDialog order={order} dialog={dialog} onClose={() => setDialog(null)} />}
      {dispatching && <DispatchDialog order={order} onClose={() => setDispatching(false)} />}
      <WithdrawOrderDialog order={order} open={withdrawing} onClose={() => setWithdrawing(false)} />
    </>
  )
}

/** "Record delivery result" under a delivery that has no result yet (UC-CS-03). */
function RecordResultButton({ order, delivery }: { order: RxOrderResponse; delivery: OrderDeliveryResponse }) {
  const { t } = useTranslation('orders')
  const [open, setOpen] = useState(false)
  if (delivery.status !== 'ON_DELIVERING' || !delivery.id) return null
  return (
    <div>
      <Button size="sm" variant="primary" onPress={() => setOpen(true)}>
        {t('cs.actions.recordResult')}
      </Button>
      {open && <DeliveryResultDialog order={order} delivery={delivery} onClose={() => setOpen(false)} />}
    </div>
  )
}
