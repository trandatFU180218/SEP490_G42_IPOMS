import { Button } from '@heroui/react'
import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { isConflictError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import type { OldLensStep, WarrantyRequestDetail } from '@/types/warranty'
import { ChoiceCards } from '@/domains/warranty/components/ChoiceCards'
import { oldLensNextStatuses } from '@/domains/warranty/constants/warrantyPolicy'
import { useUpdateOldLens } from '@/domains/warranty/hooks/useWarrantyRequests'

function useSaved() {
  const { t } = useTranslation('warranty')
  const errorMessage = useApiErrorMessage()
  return {
    saved: (key: string) => showFeedback({ key: `${key}-${Date.now()}`, status: 'success', message: t('saved') }),
    /** MSG-CS-03: the request changed meanwhile; the hooks refresh it. */
    onError: (error: Error) => {
      if (isConflictError(error)) showFeedback({ key: `warranty-conflict-${Date.now()}`, status: 'danger', message: errorMessage(error) })
    },
  }
}

/** UC-CS-06 "Update Old Lens Status": Sent back (dealer shipped it) / Received at lab. Receiving it approves nothing. */
export function OldLensDialog({ request, open, onClose }: { request: WarrantyRequestDetail; open: boolean; onClose: () => void }) {
  const { t } = useTranslation('warranty')
  return (
    <AppModal open={open} onClose={onClose} title={t('oldLensUpdate.title')}>
      {open && <OldLensForm request={request} onClose={onClose} />}
    </AppModal>
  )
}

function OldLensForm({ request, onClose }: { request: WarrantyRequestDetail; onClose: () => void }) {
  const { t } = useTranslation('warranty')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const feedback = useSaved()
  const update = useUpdateOldLens()
  const options = oldLensNextStatuses(request)
  const [status, setStatus] = useState<OldLensStep | null>(options.length === 1 ? options[0] : null)
  const [submitted, setSubmitted] = useState(false)

  const submit = (event: FormEvent) => {
    event.preventDefault()
    setSubmitted(true)
    if (!status) return
    update.mutate(
      { requestId: request.id, status },
      {
        onSuccess: () => {
          feedback.saved(`warranty-old-lens-${request.id}`)
          onClose()
        },
        onError: feedback.onError,
      },
    )
  }

  return (
    <form onSubmit={submit} noValidate className="grid gap-5">
      <p className="text-sm text-muted-foreground">{t('oldLensUpdate.current', { status: t(`oldLens.${request.oldLensStatus}`) })}</p>
      {update.error && !isConflictError(update.error) && (
        <FeedbackNotice status="danger" message={errorMessage(update.error)} eventKey={update.failureCount} />
      )}
      <ChoiceCards
        legend={t('oldLensUpdate.next')}
        required
        value={status}
        onChange={setStatus}
        disabled={update.isPending}
        error={submitted && !status ? t('validation.fieldRequired', { field: t('oldLensUpdate.next') }) : null}
        choices={options.map(value => ({ value, label: t(`oldLens.${value}`), hint: t(`oldLensUpdate.hint.${value}`) }))}
      />
      {request.repeatClaim && <p className="text-xs text-muted-foreground">{t('oldLensUpdate.repeatNote')}</p>}
      <div className="flex justify-end gap-3">
        <Button variant="outline" onPress={onClose} isDisabled={update.isPending}>
          {tc('cancel')}
        </Button>
        <Button type="submit" variant="primary" isPending={update.isPending}>
          {t('update.save')}
        </Button>
      </div>
    </form>
  )
}
