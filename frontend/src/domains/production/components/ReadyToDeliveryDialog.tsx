import { Button } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import type { PackingOrderResponse } from '@/types/production'
import { useMarkReadyToDelivery } from '../hooks/useJobActions'

interface ReadyToDeliveryDialogProps {
  order: PackingOrderResponse | null
  onClose: () => void
  onSuccess: (message: string) => void
}

/** UC-WK-05: the server moves the order to Ready to delivery when every active JOB is finished. */
export function ReadyToDeliveryDialog({ order, onClose, onSuccess }: ReadyToDeliveryDialogProps) {
  const { t } = useTranslation('production')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const mutation = useMarkReadyToDelivery()
  const close = () => { mutation.reset(); onClose() }
  const confirm = () => {
    if (!order) return
    mutation.mutate(order.id, {
      onSuccess: () => { onSuccess(t('packing.success', { code: order.orderCode })); close() },
    })
  }

  return <AppModal open={!!order} onClose={close} title={t('packing.confirmTitle')}>
    {order && <div className="grid gap-5">
      <p className="text-sm leading-6 text-muted-foreground">{t('packing.confirmDescription', { code: order.orderCode, count: order.jobCount })}</p>
      {mutation.error && <FeedbackNotice status="danger" message={errorMessage(mutation.error)} eventKey={mutation.failureCount} />}
      <div className="flex justify-end gap-3">
        <Button variant="outline" onPress={close} isDisabled={mutation.isPending}>{tc('cancel')}</Button>
        <Button variant="primary" onPress={confirm} isPending={mutation.isPending}>{t('packing.markReady')}</Button>
      </div>
    </div>}
  </AppModal>
}
