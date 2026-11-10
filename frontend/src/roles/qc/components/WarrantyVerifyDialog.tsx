import { Button, FieldError, Label, TextArea, TextField } from '@heroui/react'
import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { DetailPanel } from '@/components/common/DetailPanel'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import type { EyeSide } from '@/types/production'
import type { FaultAttribution, InspectionMode, LabDecisionResult, SymptomGroup, WarrantyRequestDetail } from '@/types/warranty'
import { ChoiceCards } from '@/domains/warranty/components/ChoiceCards'
import { LensmeterFields } from '@/domains/warranty/components/LensmeterFields'
import { WarrantyRequestSummary } from '@/domains/warranty/components/WarrantyRequestSummary'
import {
  CONCLUSION_MIN,
  EMPTY_READING,
  DECISION_RESULTS,
  FAULT_ATTRIBUTIONS,
  INSPECTION_MODES,
  NOTE_MAX,
  REJECT_REASON_MAX,
  SYMPTOM_GROUPS,
  canRequestPhysicalLens,
  canVerify,
  qcVerificationErrors,
  toReading,
  type ReadingDraft,
} from '@/domains/warranty/constants/warrantyPolicy'
import { useQcVerification, useRequestPhysicalLens, useWarrantyRequest } from '@/domains/warranty/hooks/useWarrantyRequests'

const conflict = (error: unknown) => error instanceof ApiError && error.status === 409

/** UC-QC-05 Verify Warranty Defect: QC records its findings and recommendation; the Lab Leader decides. */
export function WarrantyVerifyDialog({ requestId, onClose }: { requestId: number | null; onClose: () => void }) {
  const { t } = useTranslation('warranty')
  const errorMessage = useApiErrorMessage()
  const detail = useWarrantyRequest(requestId)
  return <DetailPanel size="lg" open={requestId !== null} onClose={onClose} title={t('qcVerify.title')}>
    <div className="grid gap-6">
      {detail.isLoading && <p className="text-sm text-muted-foreground">{t('loading')}</p>}
      {detail.error && <FeedbackNotice status="danger" message={errorMessage(detail.error)} eventKey={detail.errorUpdatedAt} />}
      {detail.data && <>
        <WarrantyRequestSummary request={detail.data} />
        {canVerify(detail.data)
          ? <VerifyForm key={detail.data.id} request={detail.data} onClose={onClose} />
          : <p className="rounded-md border border-warning/40 p-3 text-sm">{t('qcVerify.notWaiting')}</p>}
      </>}
    </div>
  </DetailPanel>
}

function VerifyForm({ request, onClose }: { request: WarrantyRequestDetail; onClose: () => void }) {
  const { t } = useTranslation('warranty')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const verify = useQcVerification()
  const [mode, setMode] = useState<InspectionMode | null>(null)
  const [symptom, setSymptom] = useState<SymptomGroup | null>(null)
  const [fault, setFault] = useState<FaultAttribution | null>(null)
  const [result, setResult] = useState<LabDecisionResult | null>(null)
  const [readings, setReadings] = useState<Partial<Record<EyeSide, ReadingDraft>>>({})
  const [conclusion, setConclusion] = useState('')
  const [submitted, setSubmitted] = useState(false)
  const [askingLens, setAskingLens] = useState(false)
  const measurements = request.defectEyes.map(eye => toReading(eye, readings[eye] ?? EMPTY_READING))
  const errors = qcVerificationErrors({ inspectionMode: mode, symptomGroup: symptom, faultAttribution: fault, recommendedResult: result, measurements, conclusion }, request.defectEyes)
  const show = (key: keyof typeof errors) => (submitted && errors[key] ? t(errors[key] as string, { max: NOTE_MAX }) : null)

  const submit = (event: FormEvent) => {
    event.preventDefault()
    setSubmitted(true)
    if (!mode || !symptom || !fault || !result || Object.keys(errors).length) return
    verify.mutate({
      requestId: request.id, inspectionMode: mode, symptomGroup: symptom, faultAttribution: fault, recommendedResult: result,
      measurements: mode === 'PHYSICAL' ? measurements : [], conclusion: conclusion.trim(),
    }, {
      onSuccess: () => { showFeedback({ key: `warranty-verified-${request.id}-${Date.now()}`, status: 'success', message: t('qcVerify.saved') }); onClose() },
      onError: error => { if (conflict(error)) showFeedback({ key: `warranty-verify-conflict-${Date.now()}`, status: 'danger', message: errorMessage(error) }) },
    })
  }

  if (askingLens) return <PhysicalLensForm request={request} onBack={() => setAskingLens(false)} onDone={onClose} />

  return <form onSubmit={submit} noValidate className="grid gap-5 border-t border-border pt-5">
    {verify.error && !conflict(verify.error) && <FeedbackNotice status="danger" message={errorMessage(verify.error)} eventKey={verify.failureCount} />}
    <ChoiceCards legend={t('qcVerify.mode')} required columns={2} value={mode} onChange={setMode} disabled={verify.isPending} error={show('inspectionMode')}
      choices={INSPECTION_MODES.map(value => ({ value, label: t(`inspectionMode.${value}`), hint: t(`qcVerify.modeHint.${value}`) }))} />
    <ChoiceCards legend={t('qcVerify.symptom')} required columns={2} value={symptom} onChange={setSymptom} disabled={verify.isPending} error={show('symptomGroup')}
      choices={SYMPTOM_GROUPS.map(value => ({ value, label: t(`symptom.${value}`) }))} />
    <ChoiceCards legend={t('qcVerify.fault')} required columns={2} value={fault} onChange={setFault} disabled={verify.isPending} error={show('faultAttribution')}
      choices={FAULT_ATTRIBUTIONS.map(value => ({ value, label: t(`fault.${value}`) }))} />
    <ChoiceCards legend={t('qcVerify.recommended')} required columns={3} value={result} onChange={setResult} disabled={verify.isPending} error={show('recommendedResult')}
      choices={DECISION_RESULTS.map(value => ({ value, label: t(`result.${value}`) }))} />

    {mode === 'PHYSICAL' && <div className="grid gap-2">
      <p className="text-sm font-medium">{t('qcVerify.measurements')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></p>
      <LensmeterFields eyes={request.defectEyes} value={readings} disabled={verify.isPending} showErrors={submitted}
        onChange={(eye, draft) => setReadings(current => ({ ...current, [eye]: draft }))} />
      {show('measurements') && <p role="alert" className="text-sm text-destructive">{show('measurements')}</p>}
    </div>}

    <TextField className="w-full gap-2" isInvalid={!!show('conclusion')} isDisabled={verify.isPending} validationBehavior="aria" value={conclusion} onChange={setConclusion}>
      <Label className="text-sm font-medium">{t('qcVerify.conclusion')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></Label>
      <TextArea rows={3} maxLength={NOTE_MAX} />
      <div className="flex items-start justify-between gap-3">
        <span className="min-w-0">{show('conclusion') ? <FieldError>{show('conclusion')}</FieldError> : <span className="text-xs text-muted-foreground">{t('qcVerify.conclusionHint', { min: CONCLUSION_MIN })}</span>}</span>
        <span className="shrink-0 text-xs tabular-nums text-muted-foreground" aria-live="polite">{conclusion.length}/{NOTE_MAX}</span>
      </div>
    </TextField>

    <div className="flex flex-wrap justify-end gap-3">
      {canRequestPhysicalLens(request) && <Button variant="outline" className="me-auto" onPress={() => setAskingLens(true)} isDisabled={verify.isPending}>{t('qcVerify.requestLens')}</Button>}
      <Button variant="outline" onPress={onClose} isDisabled={verify.isPending}>{tc('cancel')}</Button>
      <Button type="submit" variant="primary" isPending={verify.isPending}>{t('qcVerify.confirm')}</Button>
    </div>
  </form>
}

/** UC-QC-05 step 4.1: photos are inconclusive, CS asks the dealer to send the lens (old lens → Waiting return). */
function PhysicalLensForm({ request, onBack, onDone }: { request: WarrantyRequestDetail; onBack: () => void; onDone: () => void }) {
  const { t } = useTranslation('warranty')
  const errorMessage = useApiErrorMessage()
  const ask = useRequestPhysicalLens()
  const [reason, setReason] = useState('')
  const [submitted, setSubmitted] = useState(false)
  const missing = !reason.trim()

  const submit = (event: FormEvent) => {
    event.preventDefault()
    setSubmitted(true)
    if (missing) return
    ask.mutate({ requestId: request.id, reason: reason.trim() }, {
      onSuccess: () => { showFeedback({ key: `warranty-lens-${request.id}-${Date.now()}`, status: 'success', message: t('qcVerify.lensRequested') }); onDone() },
      onError: error => { if (conflict(error)) showFeedback({ key: `warranty-lens-conflict-${Date.now()}`, status: 'danger', message: errorMessage(error) }) },
    })
  }

  return <form onSubmit={submit} noValidate className="grid gap-4 border-t border-border pt-5">
    <p className="text-sm font-medium">{t('qcVerify.requestLens')}</p>
    <p className="text-sm text-muted-foreground">{t('qcVerify.requestLensHint')}</p>
    {ask.error && !conflict(ask.error) && <FeedbackNotice status="danger" message={errorMessage(ask.error)} eventKey={ask.failureCount} />}
    <TextField className="w-full gap-2" isInvalid={submitted && missing} isDisabled={ask.isPending} validationBehavior="aria" value={reason} onChange={setReason}>
      <Label className="text-sm font-medium">{t('qcVerify.lensReason')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></Label>
      <TextArea rows={3} maxLength={REJECT_REASON_MAX} />
      <div className="flex items-start justify-between gap-3">
        <span className="min-w-0">{submitted && missing && <FieldError>{t('validation.fieldRequired', { field: t('qcVerify.lensReason') })}</FieldError>}</span>
        <span className="shrink-0 text-xs tabular-nums text-muted-foreground" aria-live="polite">{reason.length}/{REJECT_REASON_MAX}</span>
      </div>
    </TextField>
    <div className="flex justify-end gap-3">
      <Button variant="outline" onPress={onBack} isDisabled={ask.isPending}>{t('back')}</Button>
      <Button type="submit" variant="primary" isPending={ask.isPending}>{t('qcVerify.requestLensConfirm')}</Button>
    </div>
  </form>
}
