import { Button } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import type { LabOrderSummaryResponse } from '@/types/production'
import { canCancel } from '../constants/labLeaderPolicy'
import { useCancelOrder } from '../hooks/useLabOrderActions'
import { LabReasonDialog } from './LabReasonDialog'

type CancellableOrder = Pick<LabOrderSummaryResponse, 'id' | 'orderCode' | 'status'>

interface CancelOrderButtonProps {
  order: CancellableOrder
  onSuccess: (message: string) => void
}

interface CancelOrderDialogProps {
  /** Order to cancel; null keeps the dialog closed. */
  order: CancellableOrder | null
  onClose: () => void
  onSuccess: (message: string) => void
}

/** B2 cancel dialog (mandatory reason), for screens that open it from a row menu. */
// PENDING: chờ DN chốt – xem labLeaderPolicy.ts (B2: CANCEL_ENABLED, CANCELLABLE_STATUSES)
export function CancelOrderDialog({ order, onClose, onSuccess }: CancelOrderDialogProps) {
  const { t } = useTranslation('production')
  const mutation = useCancelOrder()
  const close = () => { mutation.reset(); onClose() }
  return <LabReasonDialog open={!!order} onClose={close} title={t('cancel.title')} description={t('cancel.description', { code: order?.orderCode ?? '' })}
    reasonLabel={t('cancel.reason')} submitLabel={t('cancel.submit')} categoryGroup="cancel" danger
    isPending={mutation.isPending} error={mutation.error} failureCount={mutation.failureCount}
    onSubmit={body => order && mutation.mutate({ orderId: order.id, ...body }, {
      onSuccess: () => { onSuccess(t('cancel.done', { code: order.orderCode })); close() },
    })} />
}

/** Self-contained B2 action: renders nothing when the policy does not allow cancelling this status. */
// PENDING: chờ DN chốt – xem labLeaderPolicy.ts (B2: CANCEL_ENABLED, CANCELLABLE_STATUSES)
export function CancelOrderButton({ order, onSuccess }: CancelOrderButtonProps) {
  const { t } = useTranslation('production')
  const [open, setOpen] = useState(false)
  if (!canCancel(order.status)) return null
  return <>
    <Button size="sm" variant="danger-soft" onPress={() => setOpen(true)}>{t('cancel.action')}</Button>
    <CancelOrderDialog order={open ? order : null} onClose={() => setOpen(false)} onSuccess={onSuccess} />
  </>
}
