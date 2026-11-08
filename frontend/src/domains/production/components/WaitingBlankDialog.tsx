import { Button, FieldError, Input, Label, TextField } from '@heroui/react'
import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { LAB_ORDER_STATUS, type LabOrderSummaryResponse } from '@/types/production'
import { useRecordWaitingBlank } from '../hooks/useLabOrderActions'
import { todayIso } from '../utils/labDate'
import { reasonError } from '../utils/setupValidation'
import { ReasonField } from './ReasonField'

export type WaitingBlankTarget = Pick<LabOrderSummaryResponse, 'id' | 'orderCode' | 'status' | 'expectedBlankDate' | 'waitingBlankNote'>

interface WaitingBlankDialogProps {
  order: WaitingBlankTarget | null
  onClose: () => void
  onSuccess: (message: string) => void
}

/** Records Waiting Blank, or updates the expected date of an order already waiting. The dealer's agreement is not recorded. */
export function WaitingBlankDialog({ order, onClose, onSuccess }: WaitingBlankDialogProps) {
  const { t } = useTranslation('production')
  return <AppModal open={!!order} onClose={onClose}
    title={t(order?.status === LAB_ORDER_STATUS.WAITING_BLANK ? 'waitingBlank.updateTitle' : 'waitingBlank.recordTitle')}>
    {order && <WaitingBlankForm key={order.id} order={order} onClose={onClose} onSuccess={onSuccess} />}
  </AppModal>
}

function WaitingBlankForm({ order, onClose, onSuccess }: { order: WaitingBlankTarget; onClose: () => void; onSuccess: (message: string) => void }) {
  const { t } = useTranslation('production')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const mutation = useRecordWaitingBlank()
  const isUpdate = order.status === LAB_ORDER_STATUS.WAITING_BLANK
  const today = todayIso()
  const [expectedDate, setExpectedDate] = useState(order.expectedBlankDate?.slice(0, 10) ?? '')
  const [note, setNote] = useState(order.waitingBlankNote ?? '')
  const [submitted, setSubmitted] = useState(false)
  const dateError = !expectedDate ? 'validation.expectedDateRequired' : expectedDate < today ? 'validation.expectedDatePast' : undefined
  // The note is optional; only its length is limited.
  const noteError = reasonError(note, false)

  const submit = (event: FormEvent) => {
    event.preventDefault()
    setSubmitted(true)
    if (dateError || noteError) return
    mutation.mutate({ orderId: order.id, expectedDate, note: note.trim() }, {
      onSuccess: () => { onSuccess(t(isUpdate ? 'waitingBlank.updated' : 'waitingBlank.recorded', { code: order.orderCode })); onClose() },
    })
  }

  return <form onSubmit={submit} noValidate className="grid gap-5">
    <p className="text-sm leading-6 text-muted-foreground">{t('waitingBlank.description', { code: order.orderCode })}</p>
    {mutation.error && <FeedbackNotice status="danger" message={errorMessage(mutation.error)} eventKey={mutation.failureCount} />}
    <TextField className="w-full gap-2" isInvalid={submitted && !!dateError} validationBehavior="aria" isDisabled={mutation.isPending}>
      <Label htmlFor="waiting-blank-date" className="text-sm font-medium">{t('waitingBlank.expectedDate')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></Label>
      <Input id="waiting-blank-date" type="date" min={today} value={expectedDate} aria-required="true" className="tabular-nums"
        onChange={event => setExpectedDate(event.target.value)} />
      {submitted && dateError && <FieldError>{t(dateError)}</FieldError>}
    </TextField>
    <ReasonField id="waiting-blank-note" label={t('waitingBlank.note')} value={note} onChange={setNote} required={false}
      error={submitted ? noteError : undefined} disabled={mutation.isPending} />
    <div className="flex justify-end gap-3">
      <Button variant="outline" onPress={onClose} isDisabled={mutation.isPending}>{tc('cancel')}</Button>
      <Button type="submit" variant="primary" isPending={mutation.isPending}>{t(isUpdate ? 'waitingBlank.updateSubmit' : 'waitingBlank.recordSubmit')}</Button>
    </div>
  </form>
}
