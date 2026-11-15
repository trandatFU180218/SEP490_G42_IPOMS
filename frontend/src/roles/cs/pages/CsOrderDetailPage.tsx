import { Button } from '@heroui/react'
import { Printer } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate } from 'react-router'
import { DISPATCH_STATUSES, ORDER_CHANGE_ACCEPT_STATUSES } from '@/constants/orderRules'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { notify } from '@/services/feedbackStore'
import type { OrderDeliveryResponse, RxOrderResponse } from '@/types/order'
import { DeliveryResultDialog, DispatchDialog } from '@/domains/delivery/components/DeliveryDialogs'
import { CsOrderDialog, type CsDialog } from '@/domains/order/components/CsOrderDialogs'
import { OrderDetailPage } from '@/domains/order/pages/OrderDetailPage'
import { useCreateWarrantyTicket } from '@/domains/warranty/hooks/useWarrantyTickets'

/**
 * CS / Lab order detail (UC-CS-10): the shared order detail without prices, with the action allowed by the status:
 * Pending → Received / Return (UC-CS-01); change request waiting → accept / reject (replaces UC-CS-02); Received with
 * Cannot produce or Waiting blank → Reject (UC-CS-12); Ready to delivery / pairs not sent → On delivering (UC-CS-08);
 * delivery without result → Record result (UC-CS-03); Success delivery → create / view the warranty ticket (UC-CS-04/05).
 */
export function CsOrderDetailPage() {
  return <OrderDetailPage renderActions={order => <CsOrderActions order={order} />}
    renderDeliveryAction={(order, delivery) => <RecordResultButton order={order} delivery={delivery} />} />
}

function CsOrderActions({ order }: { order: RxOrderResponse }) {
  const { t } = useTranslation('orders'); const navigate = useNavigate(); const errorMessage = useApiErrorMessage()
  const [dialog, setDialog] = useState<CsDialog | null>(null)
  const [dispatching, setDispatching] = useState(false)
  const createTicket = useCreateWarrantyTicket()
  const pending = order.changeRequests?.find(request => request.status === 'PENDING')
  const canSend = DISPATCH_STATUSES.includes(order.status) && (order.itemProgress ?? []).some(item => item.readyToSend)
  const ticketPath = (id: number) => generatePath(ROUTES.WARRANTY_TICKET_DETAIL, { ticketId: String(id) })

  // One primary action at most: the next step of the order.
  const actions = pending
    ? <>{ORDER_CHANGE_ACCEPT_STATUSES.includes(order.status) && <Button variant="primary" onPress={() => setDialog({ kind: 'acceptChange', request: pending })}>{t('cs.actions.acceptChange')}</Button>}
      <Button variant="outline" onPress={() => setDialog({ kind: 'rejectChange', request: pending })}>{t('cs.actions.rejectChange')}</Button></>
    : order.status === 'PENDING'
      ? <><Button variant="outline" onPress={() => setDialog({ kind: 'return' })}>{t('cs.actions.return')}</Button>
        <Button variant="primary" onPress={() => setDialog({ kind: 'receive' })}>{t('cs.actions.receive')}</Button></>
      : (order.status === 'RECEIVED' && order.cannotProduce) || order.status === 'WAITING_BLANK'
        ? <Button variant="danger" onPress={() => setDialog({ kind: 'reject' })}>{t('cs.actions.reject')}</Button>
        : canSend ? <Button variant="primary" onPress={() => setDispatching(true)}>{t('cs.actions.dispatch')}</Button>
          : order.status === 'SUCCESS_DELIVERY' && !order.warrantyTicketId
            ? <Button variant="primary" isPending={createTicket.isPending} onPress={() => createTicket.mutate(order.id, {
              onSuccess: ticket => { notify('success', t('cs.saved')); navigate(ticketPath(ticket.id)) },
              onError: error => notify('danger', errorMessage(error)),
            })}>{t('cs.actions.createTicket')}</Button>
            : null

  return <>
    <Button variant="outline" onPress={() => navigate(`${ROUTES.ORDER_PRINT}?ids=${order.id}`)}><Printer size={15} aria-hidden="true" />{t('cs.actions.print')}</Button>
    {order.warrantyTicketId && <Button variant="outline" onPress={() => navigate(ticketPath(order.warrantyTicketId as number))}>{t('cs.actions.viewTicket')}</Button>}
    {actions}
    {dialog && <CsOrderDialog order={order} dialog={dialog} onClose={() => setDialog(null)} />}
    {dispatching && <DispatchDialog order={order} onClose={() => setDispatching(false)} />}
  </>
}

/** "Record delivery result" under a delivery that has no result yet (UC-CS-03). */
function RecordResultButton({ order, delivery }: { order: RxOrderResponse; delivery: OrderDeliveryResponse }) {
  const { t } = useTranslation('orders')
  const [open, setOpen] = useState(false)
  if (delivery.status !== 'ON_DELIVERING' || !delivery.id) return null
  return <div><Button size="sm" variant="primary" onPress={() => setOpen(true)}>{t('cs.actions.recordResult')}</Button>
    {open && <DeliveryResultDialog order={order} delivery={delivery} onClose={() => setOpen(false)} />}</div>
}
