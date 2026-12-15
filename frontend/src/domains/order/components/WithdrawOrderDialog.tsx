import { FieldError, Label, TextArea, TextField } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { WITHDRAW_REASON_MAX } from '@/constants/orderRules'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { showFeedback } from '@/services/feedbackStore'
import type { RxOrderResponse } from '@/types/order'
import { useWithdrawOrder } from '../hooks/useOrderForm'

interface WithdrawOrderDialogProps {
  order: RxOrderResponse
  open: boolean
  onClose: () => void
  /** After the order is Cancelled (the edit form leaves for the order detail). */
  onWithdrawn?: () => void
}

/**
 * Withdraw order (UC-DE-13 step 3.2, GBR-DE-12): the entrant gives up a returned order with a mandatory reason (≤ 255) and
 * confirms; the order becomes Cancelled, which is final.
 */
export function WithdrawOrderDialog({ order, open, onClose, onWithdrawn }: WithdrawOrderDialogProps) {
  const { t } = useTranslation('orders')
  const errorMessage = useApiErrorMessage()
  const withdraw = useWithdrawOrder()
  const [reason, setReason] = useState('')
  const [submitted, setSubmitted] = useState(false)
  const missing = submitted && !reason.trim()

  const close = () => { withdraw.reset(); setReason(''); setSubmitted(false); onClose() }
  const confirm = () => {
    setSubmitted(true)
    if (!reason.trim()) return
    withdraw.mutate({ id: order.id, reason: reason.trim(), version: order.version }, {
      onSuccess: () => {
        showFeedback({ key: `withdraw:${order.id}`, status: 'success', message: t('withdraw.done', { code: order.orderCode }) })
        close()
        onWithdrawn?.()
      },
    })
  }

  return <ConfirmDialog open={open} tone="danger" busy={withdraw.isPending} title={t('withdraw.title', { code: order.orderCode })}
    message={t('withdraw.message', { code: order.orderCode })} confirmLabel={t('withdraw.action')} cancelLabel={t('withdraw.back')}
    onConfirm={confirm} onClose={close}>
    <div className="grid gap-4">
      {withdraw.error && <FeedbackNotice status="danger" message={errorMessage(withdraw.error)} eventKey={withdraw.failureCount} />}
      <TextField className="w-full gap-2" isInvalid={missing} isDisabled={withdraw.isPending} validationBehavior="aria" value={reason} onChange={setReason}>
        <Label className="text-sm font-medium">{t('withdraw.reason')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></Label>
        <TextArea rows={3} maxLength={WITHDRAW_REASON_MAX} />
        <div className="flex items-start justify-between gap-3">
          <span className="min-w-0">{missing && <FieldError>{t('withdraw.reasonRequired')}</FieldError>}</span>
          <span className="shrink-0 text-xs tabular-nums text-muted-foreground" aria-live="polite">{reason.length}/{WITHDRAW_REASON_MAX}</span>
        </div>
      </TextField>
    </div>
  </ConfirmDialog>
}
