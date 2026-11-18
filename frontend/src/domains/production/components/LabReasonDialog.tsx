import { Button } from '@heroui/react'
import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import type { LabReasonRequest } from '@/types/production'
import { REASON_RULES, type ReasonCategoryGroup } from '../constants/labLeaderPolicy'
import { useReasonCategories } from '../hooks/useOrderSetup'
import { reasonError } from '../utils/setupValidation'
import { ReasonField } from './ReasonField'

interface LabReasonDialogProps {
  open: boolean
  title: string
  description: string
  reasonLabel: string
  submitLabel: string
  categoryGroup: ReasonCategoryGroup
  danger?: boolean
  isPending: boolean
  error: Error | null
  failureCount: number
  onSubmit: (body: LabReasonRequest) => void
  onClose: () => void
}

/** Reason form shared by Cannot Produce and Cancel Order. */
export function LabReasonDialog(props: LabReasonDialogProps) {
  return <AppModal form open={props.open} onClose={props.onClose} title={props.title}>
    {props.open && <ReasonForm {...props} />}
  </AppModal>
}

function ReasonForm({ description, reasonLabel, submitLabel, categoryGroup, danger, isPending, error, failureCount, onSubmit, onClose }: LabReasonDialogProps) {
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const [reason, setReason] = useState('')
  const [category, setCategory] = useState<string | null>(null)
  const [submitted, setSubmitted] = useState(false)
  const rules = REASON_RULES[categoryGroup]
  const fieldError = reasonError(reason, true, rules.minLength)
  const categories = useReasonCategories(categoryGroup).data ?? []
  // PENDING: chờ DN chốt – xem labLeaderPolicy.ts (B0: REASON_RULES)
  const categoryError = rules.categoryRequired && categories.length > 0 && !category ? 'validation.categoryRequired' : undefined

  const submit = (event: FormEvent) => {
    event.preventDefault()
    setSubmitted(true)
    if (fieldError || categoryError) return
    onSubmit({ reasonCategory: category, reason: reason.trim() })
  }

  return <form onSubmit={submit} noValidate className="grid gap-5">
    <p className="text-sm leading-6 text-muted-foreground">{description}</p>
    {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={failureCount} />}
    <ReasonField id={`reason-${categoryGroup}`} label={reasonLabel} value={reason} onChange={setReason} disabled={isPending}
      error={submitted ? fieldError : undefined} categoryGroup={categoryGroup} category={category} onCategoryChange={setCategory}
      categoryError={submitted ? categoryError : undefined} />
    <div className="dialog-actions flex justify-end gap-3">
      <Button variant="outline" onPress={onClose} isDisabled={isPending}>{tc('cancel')}</Button>
      <Button type="submit" variant={danger ? 'danger' : 'primary'} isPending={isPending}>{submitLabel}</Button>
    </div>
  </form>
}
