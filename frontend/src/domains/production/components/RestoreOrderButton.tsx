import { Button } from '@heroui/react'
import { RotateCcw } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import type { LabOrderSummaryResponse } from '@/types/production'
import { restoreTarget } from '../constants/labLeaderPolicy'
import { useRestoreOrder } from '../hooks/useLabOrderActions'

interface RestoreOrderButtonProps {
  order: Pick<LabOrderSummaryResponse, 'id' | 'orderCode' | 'cancellation'>
  onSuccess: (message: string) => void
}

// PENDING: chờ DN chốt – xem labLeaderPolicy.ts (B2: RESTORE_TARGET)
export function RestoreOrderButton({ order, onSuccess }: RestoreOrderButtonProps) {
  const { t } = useTranslation('production')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const [open, setOpen] = useState(false)
  const mutation = useRestoreOrder()
  if (!order.cancellation) return null
  const target = t(`status.${restoreTarget(order.cancellation.previousStatus)}`)
  const close = () => { mutation.reset(); setOpen(false) }
  return <>
    <Button size="sm" variant="outline" onPress={() => setOpen(true)}><RotateCcw size={14} aria-hidden="true" />{t('restore.action')}</Button>
    <AppModal open={open} onClose={close} title={t('restore.title')}>
      <p className="text-sm leading-6 text-muted-foreground">{t('restore.description', { code: order.orderCode, status: target })}</p>
      {mutation.error && <FeedbackNotice className="mt-5" status="danger" message={errorMessage(mutation.error)} eventKey={mutation.failureCount} />}
      <div className="mt-7 flex justify-end gap-3">
        <Button variant="outline" autoFocus onPress={close} isDisabled={mutation.isPending}>{tc('cancel')}</Button>
        <Button variant="primary" isPending={mutation.isPending} onPress={() => mutation.mutate(order.id, {
          onSuccess: () => { onSuccess(t('restore.done', { code: order.orderCode, status: target })); close() },
        })}>{t('restore.submit')}</Button>
      </div>
    </AppModal>
  </>
}
