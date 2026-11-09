import { Button, Checkbox, FieldError, Label, TextArea, TextField } from '@heroui/react'
import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import type { EyeSide } from '@/types/production'
import { LAB_DECISION_RESULT, type LabDecisionResult, type WarrantyRequestDetail } from '@/types/warranty'
import { WarrantyRequestSummary } from '@/domains/warranty/components/WarrantyRequestSummary'
import { NOTE_MAX, REJECT_REASON_MAX, REJECT_REASON_MIN, canApproveFree, canDecide, decisionErrors } from '@/domains/warranty/constants/warrantyPolicy'
import { useLabDecision, useWarrantyRequest } from '@/domains/warranty/hooks/useWarrantyRequests'

const RESULTS: LabDecisionResult[] = [LAB_DECISION_RESULT.FREE, LAB_DECISION_RESULT.CHARGEABLE, LAB_DECISION_RESULT.REJECTED]
const EYES: EyeSide[] = ['R', 'L']

/** "Decide warranty request": the Lab Leader's final decision after QC (Free of charge / Chargeable / Rejected). */
export function WarrantyDecideDialog({ requestId, onClose }: { requestId: number | null; onClose: () => void }) {
  const { t } = useTranslation('warranty')
  const errorMessage = useApiErrorMessage()
  const detail = useWarrantyRequest(requestId)
  return <AppModal size="lg" open={requestId !== null} onClose={onClose} title={t('decide.title')}>
    <div className="grid max-h-[70svh] gap-6 overflow-y-auto pr-1">
      {detail.isLoading && <p className="text-sm text-muted-foreground">{t('loading')}</p>}
      {detail.error && <FeedbackNotice status="danger" message={errorMessage(detail.error)} eventKey={detail.errorUpdatedAt} />}
      {detail.data && <>
        <WarrantyRequestSummary request={detail.data} />
        {canDecide(detail.data)
          ? <DecisionForm key={detail.data.id} request={detail.data} onClose={onClose} />
          : <p className="rounded-md border border-warning/40 p-3 text-sm">{t('decide.alreadyDecided')}</p>}
      </>}
    </div>
  </AppModal>
}

function DecisionForm({ request, onClose }: { request: WarrantyRequestDetail; onClose: () => void }) {
  const { t } = useTranslation('warranty')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const decide = useLabDecision()
  const freeAllowed = canApproveFree(request)
  // Pre-select the QC recommendation when it is allowed, and every defective eye.
  const [result, setResult] = useState<LabDecisionResult | null>(
    request.qcRecommendedResult && (request.qcRecommendedResult !== LAB_DECISION_RESULT.FREE || freeAllowed) ? request.qcRecommendedResult : null)
  const [eyes, setEyes] = useState<EyeSide[]>(request.defectEyes)
  const [reason, setReason] = useState('')
  const [note, setNote] = useState('')
  const [submitted, setSubmitted] = useState(false)
  const errors = decisionErrors({ result, eyes, reason, note }, request)
  const show = (key: keyof typeof errors) => submitted && errors[key]
    ? t(errors[key] as string, { min: REJECT_REASON_MIN, max: REJECT_REASON_MAX, length: reason.trim().length }) : null
  const rejected = result === LAB_DECISION_RESULT.REJECTED

  const submit = (event: FormEvent) => {
    event.preventDefault()
    setSubmitted(true)
    if (!result || Object.keys(errors).length) return
    decide.mutate({
      requestId: request.id, result, eyes: rejected ? [] : eyes,
      reason: reason.trim() || undefined, note: note.trim() || undefined,
    }, {
      onSuccess: () => { showFeedback({ key: `warranty-decided-${request.id}-${Date.now()}`, status: 'success', message: t('decide.saved') }); onClose() },
      onError: error => {
        // 409: the request changed meanwhile; the hook refetches it, the dialog then shows the current state.
        if (error instanceof ApiError && error.status === 409) showFeedback({ key: `warranty-conflict-${Date.now()}`, status: 'danger', message: t('decide.conflict') })
      },
    })
  }

  return <form onSubmit={submit} noValidate className="grid gap-5 border-t border-border pt-5">
    {decide.error && !(decide.error instanceof ApiError && decide.error.status === 409) && <FeedbackNotice status="danger" message={errorMessage(decide.error)} eventKey={decide.failureCount} />}

    <fieldset className="grid gap-2">
      <legend className="mb-2 text-sm font-medium">{t('decide.result')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></legend>
      {RESULTS.map(code => {
        const disabled = code === LAB_DECISION_RESULT.FREE && !freeAllowed
        return <label key={code} className={`flex gap-3 rounded-md border p-3 ${result === code ? 'border-brand bg-brand/5' : 'border-border'} ${disabled ? 'opacity-60' : 'cursor-pointer'}`}>
          <input type="radio" name="warranty-result" className="mt-1" checked={result === code} disabled={disabled || decide.isPending} onChange={() => setResult(code)} />
          <span className="min-w-0">
            <span className="block text-sm font-medium">{t(`result.${code}`)}{request.qcRecommendedResult === code ? ` · ${t('decide.qcRecommends')}` : ''}</span>
            <span className="block text-xs leading-5 text-muted-foreground">{t(`decide.resultHint.${code}`)}</span>
            {disabled && <span className="mt-1 block text-xs text-destructive">{t('decide.repeatBlocksFree')}</span>}
          </span>
        </label>
      })}
      {show('result') && <p role="alert" className="text-sm text-destructive">{show('result')}</p>}
    </fieldset>

    {result && !rejected && <fieldset className="grid gap-2">
      <legend className="mb-2 text-sm font-medium">{t('decide.eyes')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></legend>
      <div className="flex gap-6">
        {EYES.map(eye => <Checkbox key={eye} isSelected={eyes.includes(eye)} isDisabled={!request.defectEyes.includes(eye) || decide.isPending}
          onChange={selected => setEyes(current => selected ? [...current, eye] : current.filter(item => item !== eye))}>
          <Checkbox.Content><Checkbox.Control><Checkbox.Indicator /></Checkbox.Control><span className="text-sm">{t(`eyes.${eye}`)}</span></Checkbox.Content>
        </Checkbox>)}
      </div>
      <p className="text-xs text-muted-foreground">{t('decide.eyesHint')}</p>
      {show('eyes') && <p role="alert" className="text-sm text-destructive">{show('eyes')}</p>}
    </fieldset>}

    <TextField className="w-full gap-2" isInvalid={!!show('reason')} isDisabled={decide.isPending} validationBehavior="aria" value={reason} onChange={setReason}>
      <Label className="text-sm font-medium">{t('decide.reason')}{rejected && <span aria-hidden="true" className="ml-1 text-destructive">*</span>}</Label>
      <TextArea rows={3} maxLength={REJECT_REASON_MAX} />
      <div className="flex items-start justify-between gap-3">
        <span className="min-w-0">{show('reason') && <FieldError>{show('reason')}</FieldError>}</span>
        <span className="shrink-0 text-xs tabular-nums text-muted-foreground" aria-live="polite">{reason.length}/{REJECT_REASON_MAX}</span>
      </div>
    </TextField>
    <TextField className="w-full gap-2" isInvalid={!!show('note')} isDisabled={decide.isPending} validationBehavior="aria" value={note} onChange={setNote}>
      <Label className="text-sm font-medium">{t('decide.note')}</Label>
      <TextArea rows={2} maxLength={NOTE_MAX} />
      {show('note') && <FieldError>{show('note')}</FieldError>}
    </TextField>

    <div className="flex justify-end gap-3">
      <Button variant="outline" onPress={onClose} isDisabled={decide.isPending}>{tc('cancel')}</Button>
      <Button type="submit" variant={rejected ? 'danger' : 'primary'} isPending={decide.isPending}>{t('decide.confirm')}</Button>
    </div>
  </form>
}
