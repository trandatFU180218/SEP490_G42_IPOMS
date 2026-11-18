import { Button, FieldError, Label, TextArea, TextField } from '@heroui/react'
import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { RECALL_REASON_MAX } from '@/constants/orderRules'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import type { RxOrderResponse } from '@/types/order'
import { useRequestRecall } from '../hooks/useOrderForm'

/**
 * Recall Order (UC-DE-03, decided 03/11; DB recall_request): the dealer / branch / Sales asks CS to return a submitted order
 * for correction, with a reason (required, ≤ 255, GBR-DE-02). The order itself does not change (GBR-DE-03). MSG-DE-01
 * confirmation in the description; sent → MSG-CM-31; already pending → MSG-DE-03 (RECALL_PENDING); in process → MSG-DE-02.
 */
export function RecallRequestDialog({ order, open, onClose }: { order: RxOrderResponse; open: boolean; onClose: () => void }) {
  const { t } = useTranslation('orders')
  return <AppModal open={open} onClose={onClose} title={t('recall.title', { code: order.orderCode })}>
    {open && <RecallForm order={order} onClose={onClose} />}
  </AppModal>
}

function RecallForm({ order, onClose }: { order: RxOrderResponse; onClose: () => void }) {
  const { t } = useTranslation('orders')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const recall = useRequestRecall()
  const [reason, setReason] = useState('')
  const [submitted, setSubmitted] = useState(false)
  const error = !reason.trim() ? t('recall.reasonRequired') : reason.length > RECALL_REASON_MAX ? t('recall.reasonTooLong', { max: RECALL_REASON_MAX }) : null
  const failure = recall.error instanceof ApiError
    ? recall.error.code === 'RECALL_PENDING' ? t('recall.alreadyPending', { code: order.orderCode })
      : recall.error.code === 'ORDER_STATE_CHANGED' ? t('recall.notAllowed', { code: order.orderCode }) : errorMessage(recall.error)
    : recall.error ? t('recall.saveError') : null

  const submit = (event: FormEvent) => {
    event.preventDefault()
    setSubmitted(true)
    if (error) return
    recall.mutate({ id: order.id, body: { reason: reason.trim() } }, {
      onSuccess: () => { showFeedback({ key: `recall:${order.id}:${Date.now()}`, status: 'success', message: t('recall.sent', { code: order.orderCode }) }); onClose() },
    })
  }

  return <form onSubmit={submit} noValidate className="grid gap-4">
    <p className="text-sm text-muted-foreground">{t('recall.confirm', { code: order.orderCode })}</p>
    {failure && <FeedbackNotice status="danger" message={failure} eventKey={recall.failureCount} />}
    <TextField className="w-full gap-2" isInvalid={submitted && !!error} isDisabled={recall.isPending} validationBehavior="aria" value={reason} onChange={setReason}>
      <Label className="text-sm font-medium">{t('recall.reason')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></Label>
      <TextArea rows={3} maxLength={RECALL_REASON_MAX} />
      <div className="flex items-start justify-between gap-3">
        <span className="min-w-0">{submitted && error && <FieldError>{error}</FieldError>}</span>
        <span className="shrink-0 text-xs tabular-nums text-muted-foreground" aria-live="polite">{reason.length}/{RECALL_REASON_MAX}</span>
      </div>
    </TextField>
    <div className="flex justify-end gap-3">
      <Button variant="outline" onPress={onClose} isDisabled={recall.isPending}>{tc('cancel')}</Button>
      <Button type="submit" variant="primary" isPending={recall.isPending}>{t('recall.send')}</Button>
    </div>
  </form>
}
