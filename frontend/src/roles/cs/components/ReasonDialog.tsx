import { Button, FieldError, Label, TextArea, TextField } from '@heroui/react'
import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { REJECT_REASON_MAX } from '@/domains/warranty/constants/warrantyPolicy'

interface ReasonDialogProps {
  open: boolean
  title: string
  /** Confirmation text, e.g. MSG-CM-18 "Do you want to delete …?". */
  description: string
  reasonLabel: string
  confirmLabel: string
  isPending: boolean
  /** Errors other than 409 (those are shown as a toast by the caller). */
  error: Error | null
  failureCount: number
  onSubmit: (reason: string) => void
  onClose: () => void
}

/** Required reason, max 255 characters (MSG-CM-02 / MSG-CM-08): Reject request (UC-CS-11), Delete ticket (UC-CS-07). */
export function ReasonDialog(props: ReasonDialogProps) {
  return (
    <AppModal open={props.open} onClose={props.onClose} title={props.title}>
      {props.open && <ReasonForm {...props} />}
    </AppModal>
  )
}

function ReasonForm({ description, reasonLabel, confirmLabel, isPending, error, failureCount, onSubmit, onClose }: ReasonDialogProps) {
  const { t } = useTranslation('warranty')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const [reason, setReason] = useState('')
  const [submitted, setSubmitted] = useState(false)
  const missing = !reason.trim()

  const submit = (event: FormEvent) => {
    event.preventDefault()
    setSubmitted(true)
    if (!missing) onSubmit(reason.trim())
  }

  return (
    <form onSubmit={submit} noValidate className="grid gap-4">
      <p className="text-sm text-muted-foreground">{description}</p>
      {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={failureCount} />}
      <TextField
        className="w-full gap-2"
        isInvalid={submitted && missing}
        isDisabled={isPending}
        validationBehavior="aria"
        value={reason}
        onChange={setReason}
      >
        <Label className="text-sm font-medium">
          {reasonLabel}
          <span aria-hidden="true" className="ml-1 text-destructive">
            *
          </span>
        </Label>
        <TextArea rows={3} maxLength={REJECT_REASON_MAX} />
        <div className="flex items-start justify-between gap-3">
          <span className="min-w-0">
            {submitted && missing && <FieldError>{t('validation.fieldRequired', { field: reasonLabel })}</FieldError>}
          </span>
          <span className="shrink-0 text-xs tabular-nums text-muted-foreground" aria-live="polite">
            {reason.length}/{REJECT_REASON_MAX}
          </span>
        </div>
      </TextField>
      <div className="flex justify-end gap-3">
        <Button variant="outline" onPress={onClose} isDisabled={isPending}>
          {tc('cancel')}
        </Button>
        <Button type="submit" variant="danger" isPending={isPending}>
          {confirmLabel}
        </Button>
      </div>
    </form>
  )
}
