import { Button } from '@heroui/react'
import { XCircle } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import type { LabOrderSummaryResponse } from '@/types/production'
import { canCancel } from '../constants/labLeaderPolicy'
import { useCancelOrder } from '../hooks/useLabOrderActions'
import { LabReasonDialog } from './LabReasonDialog'

interface CancelOrderButtonProps {
  order: Pick<LabOrderSummaryResponse, 'id' | 'orderCode' | 'status'>
  onSuccess: (message: string) => void
}

/** Self-contained B2 action: renders nothing when the policy does not allow cancelling this status. */
// PENDING: chờ DN chốt – xem labLeaderPolicy.ts (B2: CANCEL_ENABLED, CANCELLABLE_STATUSES)
export function CancelOrderButton({ order, onSuccess }: CancelOrderButtonProps) {
  const { t } = useTranslation('production')
  const [open, setOpen] = useState(false)
  const mutation = useCancelOrder()
  if (!canCancel(order.status)) return null
  const close = () => { mutation.reset(); setOpen(false) }
  return <>
    <Button size="sm" variant="danger-soft" onPress={() => setOpen(true)}><XCircle size={14} aria-hidden="true" />{t('cancel.action')}</Button>
    <LabReasonDialog open={open} onClose={close} title={t('cancel.title')} description={t('cancel.description', { code: order.orderCode })}
      reasonLabel={t('cancel.reason')} submitLabel={t('cancel.submit')} categoryGroup="cancel" danger
      isPending={mutation.isPending} error={mutation.error} failureCount={mutation.failureCount}
      onSubmit={body => mutation.mutate({ orderId: order.id, ...body }, {
        onSuccess: () => { onSuccess(t('cancel.done', { code: order.orderCode })); close() },
      })} />
  </>
}
