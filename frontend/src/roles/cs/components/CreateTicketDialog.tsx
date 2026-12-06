import { Button } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate } from 'react-router'
import { AppModal } from '@/components/common/AppModal'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { SearchField } from '@/components/common/SearchField'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useDebounce } from '@/hooks/useDebounce'
import { isConflictError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import { ORDER_STATUS } from '@/types/order'
import { formatDate } from '@/utils/format'
import { useOrders } from '@/domains/order/hooks/useOrders'
import { useCreateWarrantyTicket } from '@/domains/warranty/hooks/useWarrantyTickets'

/**
 * UC-CS-04 Create Warranty Ticket for an older order (new deliveries get one automatically). Lists Success Delivery
 * orders; an order that already has a ticket returns MSG-CS-06 and its ticket is searched in the list.
 */
export function CreateTicketDialog({
  open,
  onClose,
  onExisting,
}: {
  open: boolean
  onClose: () => void
  onExisting: (orderCode: string) => void
}) {
  const { t } = useTranslation('warranty')
  return (
    <AppModal size="lg" open={open} onClose={onClose} title={t('ticket.createTitle')}>
      {open && <CreateTicketForm onClose={onClose} onExisting={onExisting} />}
    </AppModal>
  )
}

function CreateTicketForm({ onClose, onExisting }: { onClose: () => void; onExisting: (orderCode: string) => void }) {
  const { t } = useTranslation('warranty')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const navigate = useNavigate()
  const [keyword, setKeyword] = useState('')
  const debounced = useDebounce(keyword)
  const orders = useOrders({ statusCodes: ORDER_STATUS.SUCCESS_DELIVERY, keyword: debounced || undefined, page: 0, size: 10 })
  const create = useCreateWarrantyTicket()
  const [selected, setSelected] = useState<{ id: number; orderCode: string } | null>(null)

  const save = () => {
    if (!selected) return
    create.mutate(selected.id, {
      onSuccess: ticket => {
        showFeedback({ key: `warranty-ticket-${ticket.id}-${Date.now()}`, status: 'success', message: t('saved') })
        navigate(generatePath(ROUTES.WARRANTY_TICKET_DETAIL, { ticketId: String(ticket.id) }))
      },
      onError: error => {
        if (!isConflictError(error)) return
        showFeedback({ key: `warranty-ticket-conflict-${Date.now()}`, status: 'danger', message: errorMessage(error) })
        if (error.code === 'WARRANTY_TICKET_EXISTS') {
          onExisting(selected.orderCode)
          onClose()
        }
      },
    })
  }

  return (
    <div className="grid gap-4">
      <p className="text-sm text-muted-foreground">{t('ticket.createHint')}</p>
      <SearchField
        label={t('ticket.searchOrder')}
        maxLength={60}
        value={keyword}
        onChange={event => {
          setKeyword(event.target.value)
          setSelected(null)
        }}
      />
      {orders.error && <FeedbackNotice status="danger" message={errorMessage(orders.error)} eventKey={orders.errorUpdatedAt} />}
      {create.error && !isConflictError(create.error) && (
        <FeedbackNotice status="danger" message={errorMessage(create.error)} eventKey={create.failureCount} />
      )}
      <fieldset className="grid max-h-72 gap-2 overflow-y-auto">
        <legend className="sr-only">{t('ticket.searchOrder')}</legend>
        {orders.isLoading && <p className="text-sm text-muted-foreground">{t('loading')}</p>}
        {orders.data?.content.length === 0 && <p className="text-sm text-muted-foreground">{t('ticket.noOrders')}</p>}
        {orders.data?.content.map(order => (
          <label
            key={order.id}
            className={`flex cursor-pointer gap-3 rounded-md border p-3 ${selected?.id === order.id ? 'border-brand bg-brand/5' : 'border-border'}`}
          >
            <input
              type="radio"
              name="ticket-order"
              className="mt-1"
              checked={selected?.id === order.id}
              onChange={() => setSelected({ id: order.id, orderCode: order.orderCode ?? '' })}
            />
            <span className="grid text-sm">
              <span className="font-medium">{order.orderCode}</span>
              <span className="text-xs text-muted-foreground">
                {order.dealerName} · {formatDate(order.submittedAt)}
              </span>
            </span>
          </label>
        ))}
      </fieldset>
      <p className="text-xs text-muted-foreground">{t('ticket.validityNote')}</p>
      <div className="flex justify-end gap-3">
        <Button variant="outline" onPress={onClose} isDisabled={create.isPending}>
          {tc('cancel')}
        </Button>
        <Button variant="primary" onPress={save} isDisabled={!selected} isPending={create.isPending}>
          {t('ticket.create')}
        </Button>
      </div>
    </div>
  )
}
