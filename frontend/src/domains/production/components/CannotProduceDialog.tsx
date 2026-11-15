import { useTranslation } from 'react-i18next'
import type { LabOrderSummaryResponse } from '@/types/production'
import { useReportCannotProduce } from '../hooks/useLabOrderActions'
import { LabReasonDialog } from './LabReasonDialog'

interface CannotProduceDialogProps {
  order: Pick<LabOrderSummaryResponse, 'id' | 'orderCode'> | null
  onClose: () => void
  onSuccess: (message: string) => void
}

/** Lab Leader reports infeasibility; the order status does not change and only CS can reject the order. */
export function CannotProduceDialog({ order, onClose, onSuccess }: CannotProduceDialogProps) {
  const { t } = useTranslation('production')
  const mutation = useReportCannotProduce()
  const close = () => { mutation.reset(); onClose() }
  return <LabReasonDialog open={!!order} onClose={close} title={t('cannotProduce.title')}
    description={t('cannotProduce.description', { code: order?.orderCode ?? '' })}
    reasonLabel={t('cannotProduce.reason')} submitLabel={t('cannotProduce.submit')} categoryGroup="cannotProduce" danger
    isPending={mutation.isPending} error={mutation.error} failureCount={mutation.failureCount}
    onSubmit={body => order && mutation.mutate({ orderId: order.id, ...body }, {
      onSuccess: () => { onSuccess(t('cannotProduce.done', { code: order.orderCode })); close() },
    })} />
}
