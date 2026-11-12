import { Button, FieldError, Input, Label, TextField } from '@heroui/react'
import { useCallback, useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { DetailPanel } from '@/components/common/DetailPanel'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import { PRODUCTION_MODE, type ProductionMode, type WarrantyRequestDetail } from '@/types/warranty'
import { formatDateTime } from '@/utils/format'
import { BlankSelect } from '@/domains/production/components/BlankSelect'
import { WarrantyRequestSummary } from '@/domains/warranty/components/WarrantyRequestSummary'
import { canRelease, releaseBlockReason, releaseModes, suggestProductionMode } from '@/domains/warranty/constants/warrantyPolicy'
import { useReleaseWarranty, useWarrantyRequest } from '@/domains/warranty/hooks/useWarrantyRequests'

const JOB_MAX_LENGTH = 30

/**
 * "Release for production" of a decided warranty request (UC-LL-12). Free: original order + JOB or a "-BH" order;
 * Chargeable: a new order with a normal code, after the dealer agreed. Shows no price amount (file 00 §2).
 */
export function WarrantyReleaseDialog({ requestId, onClose }: { requestId: number | null; onClose: () => void }) {
  const { t } = useTranslation('warranty')
  const errorMessage = useApiErrorMessage()
  const detail = useWarrantyRequest(requestId)
  const request = detail.data
  const block = request ? releaseBlockReason(request) : null
  return <DetailPanel size="lg" open={requestId !== null} onClose={onClose} title={t('release.title')}>
    <div className="grid gap-6">
      {detail.isLoading && <p className="text-sm text-muted-foreground">{t('loading')}</p>}
      {detail.error && <FeedbackNotice status="danger" message={errorMessage(detail.error)} eventKey={detail.errorUpdatedAt} />}
      {request && <>
        <WarrantyRequestSummary request={request} />
        <ReleaseFacts request={request} />
        {canRelease(request)
          ? <ReleaseForm key={request.id} request={request} onClose={onClose} />
          : <p className="rounded-md border border-warning/40 p-3 text-sm">{block ? t(block) : t('release.blocked.notApproved')}
            {request.release && ` ${t('release.releasedText', { by: request.release.releasedBy, at: formatDateTime(request.release.releasedAt), order: request.release.orderCode, job: request.release.jobNumber })}`}
          </p>}
      </>}
    </div>
  </DetailPanel>
}

/** Eyes to rework, result, pricing state and the dealer's answer (Chargeable only). */
function ReleaseFacts({ request }: { request: WarrantyRequestDetail }) {
  const { t } = useTranslation('warranty')
  return <dl className="grid grid-cols-2 gap-x-4 gap-y-3 rounded-md border border-border p-4 text-sm sm:grid-cols-4">
    <div><dt className="text-xs text-muted-foreground">{t('release.eyes')}</dt><dd className="mt-0.5">{(request.eyesToRework ?? []).map(eye => t(`eyes.${eye}`)).join(', ') || '-'}</dd></div>
    <div><dt className="text-xs text-muted-foreground">{t('release.result')}</dt><dd className="mt-0.5">{request.decision ? t(`result.${request.decision.result}`) : '-'}</dd></div>
    {request.pricing && <div><dt className="text-xs text-muted-foreground">{t('release.price')}</dt><dd className="mt-0.5">{t(`pricing.${request.pricing.type}`)}{request.pricing.preferentialApproval ? ` · ${t(`preferential.${request.pricing.preferentialApproval}`)}` : ''}</dd></div>}
    {request.dealerResponse && <div><dt className="text-xs text-muted-foreground">{t('release.dealer')}</dt><dd className="mt-0.5">{t(`dealerResponse.${request.dealerResponse}`)}</dd></div>}
  </dl>
}

function ReleaseForm({ request, onClose }: { request: WarrantyRequestDetail; onClose: () => void }) {
  const { t } = useTranslation('warranty')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const release = useReleaseWarranty()
  const [mode, setMode] = useState<ProductionMode>(() => suggestProductionMode(request))
  // Reuse: pre-filled with the original JOB and editable; -BH: a new LensWare JOB is required.
  const [jobNumber, setJobNumber] = useState(mode === PRODUCTION_MODE.REUSE_ORIGINAL ? request.originalJobNumber : '')
  const [blankId, setBlankId] = useState<number | null>(null)
  const [submitted, setSubmitted] = useState(false)
  const onBlank = useCallback((value: number | null) => setBlankId(value), [])
  const jobMissing = !jobNumber.trim()
  const suggested = suggestProductionMode(request)
  const modes = releaseModes(request)

  const changeMode = (next: ProductionMode) => {
    setMode(next)
    setJobNumber(next === PRODUCTION_MODE.REUSE_ORIGINAL ? request.originalJobNumber : '')
  }

  const submit = (event: FormEvent) => {
    event.preventDefault()
    setSubmitted(true)
    if (jobMissing) return
    release.mutate({ requestId: request.id, productionMode: mode, lenswareJob: jobNumber.trim(), blankId: blankId ?? undefined }, {
      onSuccess: updated => {
        const done = updated.release
        showFeedback({
          key: `warranty-released-${request.id}-${Date.now()}`, status: 'success',
          message: done ? t('release.success', { by: done.releasedBy, at: formatDateTime(done.releasedAt), order: done.orderCode, job: done.jobNumber }) : t('release.successShort'),
        })
        onClose()
      },
      onError: error => {
        if (error instanceof ApiError && error.status === 409) showFeedback({ key: `warranty-release-conflict-${Date.now()}`, status: 'danger', message: errorMessage(error) })
      },
    })
  }

  return <form onSubmit={submit} noValidate className="grid gap-5 border-t border-border pt-5">
    {release.error && !(release.error instanceof ApiError && release.error.status === 409) && <FeedbackNotice status="danger" message={errorMessage(release.error)} eventKey={release.failureCount} />}
    <fieldset className="grid gap-2">
      <legend className="mb-2 text-sm font-medium">{t('release.mode')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></legend>
      {modes.map(code => <label key={code} className={`flex cursor-pointer gap-3 rounded-md border p-3 ${mode === code ? 'border-brand bg-brand/5' : 'border-border'}`}>
        <input type="radio" name="production-mode" className="mt-1" checked={mode === code} disabled={release.isPending} onChange={() => changeMode(code)} />
        <span className="text-sm">
          {t(`release.modes.${code}`, { code: request.orderCode })}
          {suggested === code && modes.length > 1 && <span className="ml-2 text-xs text-muted-foreground">({t('release.suggested')})</span>}
        </span>
      </label>)}
    </fieldset>

    <TextField className="w-full gap-2" isInvalid={submitted && jobMissing} isDisabled={release.isPending} validationBehavior="aria" value={jobNumber} onChange={setJobNumber}>
      <Label className="text-sm font-medium">{t('release.jobNumber')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></Label>
      <Input maxLength={JOB_MAX_LENGTH} autoComplete="off" className="tabular-nums" />
      <p className="text-xs text-muted-foreground">{t(mode === PRODUCTION_MODE.REUSE_ORIGINAL ? 'release.jobHintReuse' : 'release.jobHintNew')}</p>
      {submitted && jobMissing && <FieldError>{t('release.jobRequired')}</FieldError>}
    </TextField>

    <BlankSelect id="warranty-blank" lensId={request.lensId} value={blankId} onChange={onBlank} disabled={release.isPending} />

    <div className="flex justify-end gap-3">
      <Button variant="outline" onPress={onClose} isDisabled={release.isPending}>{tc('cancel')}</Button>
      <Button type="submit" variant="primary" isPending={release.isPending}>{t('release.confirm')}</Button>
    </div>
  </form>
}
