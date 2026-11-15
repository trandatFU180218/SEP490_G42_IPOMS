import { Button, FieldError, Input, Label, TextArea, TextField } from '@heroui/react'
import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { DetailPanel } from '@/components/common/DetailPanel'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { DISPOSITION, DEFECT_STATUS, type DefectReportDetailResponse, type DispositionCode } from '@/types/quality'
import { BlankSelect } from '@/domains/production/components/BlankSelect'
import { RouteEditor } from '@/domains/production/components/RouteEditor'
import { suggestRoute } from '@/domains/production/constants/productionRoute'
import { useBlankSuggestions, useProductionStages } from '@/domains/production/hooks/useOrderSetup'
import { DefectReportSummary } from '@/domains/quality/components/DefectReportSummary'
import {
  DISPOSITION_REASON_MAX_LENGTH,
  REJECT_REASON_MIN_LENGTH,
  REWORK_STAGE_CODES,
  allowedDispositions,
  dispositionDescriptionKey,
  dispositionLabelKey,
  sameLensBlockKey,
} from '@/domains/quality/constants/disposition'
import { useDecideDefect } from '@/domains/quality/hooks/useDefectReport'

interface DispositionDialogProps {
  report: DefectReportDetailResponse | null
  onClose: () => void
  onDecided: (message: string) => void
}

/** UC-LL-04/05/08: inspect a confirmed defect and decide new blank, correct the same lens, or reject. Read-only once decided. */
export function DispositionDialog({ report, onClose, onDecided }: DispositionDialogProps) {
  const { t } = useTranslation('quality')
  return <DetailPanel size="lg" form={report?.status === DEFECT_STATUS.AWAITING_LAB_DECISION} open={!!report} onClose={onClose} title={report ? t('disposition.dialogTitle', { job: report.jobNumber }) : ''}>
    {report && <div className="grid gap-6">
      <DefectReportSummary report={report} />
      {report.status === DEFECT_STATUS.AWAITING_LAB_DECISION
        ? <DecisionForm report={report} onClose={onClose} onDecided={onDecided} />
        : <div className="flex justify-end"><Button variant="outline" onPress={onClose}>{t('disposition.close')}</Button></div>}
    </div>}
  </DetailPanel>
}

function DecisionForm({ report, onClose, onDecided }: { report: DefectReportDetailResponse; onClose: () => void; onDecided: (message: string) => void }) {
  const { t } = useTranslation('quality')
  const { t: tp } = useTranslation('production')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const stages = useProductionStages().data ?? []
  const mutation = useDecideDefect()
  const options = allowedDispositions(report)
  const blocked = sameLensBlockKey(report)
  const reworkStages = stages.filter(stage => REWORK_STAGE_CODES.includes(stage.stageCode) && (report.routeStageIds?.length ? report.routeStageIds.includes(stage.id) : true))

  const [decision, setDecision] = useState<DispositionCode | null>(report.qcRecommendation && options.includes(report.qcRecommendation) ? report.qcRecommendation : null)
  const [reworkStageId, setReworkStageId] = useState<number | null>(null)
  const blankSuggestions = useBlankSuggestions(report.lensId).data
  const [blankId, setBlankId] = useState<number | null>(null)

  useEffect(() => {
    if (blankId === null && blankSuggestions && blankSuggestions.length > 0) {
      setBlankId(blankSuggestions[0].id)
    }
  }, [blankId, blankSuggestions])
  const [jobNumber, setJobNumber] = useState(report.jobNumber ?? '')
  const [route, setRoute] = useState<number[] | null>(null)
  const [reason, setReason] = useState('')
  const [submitted, setSubmitted] = useState(false)
  // The new attempt starts from stage 1 with the route suggested by the coating until the Lab Leader changes it.
  const stageIds = route ?? suggestRoute(stages, report.skipArCoat ?? false)
  const onBlank = useCallback((value: number | null) => setBlankId(value), [])

  const text = reason.trim()
  const errors = {
    decision: decision === null ? 'disposition.validation.decisionRequired' : null,
    reworkStage: decision === DISPOSITION.REWORK && reworkStageId === null ? 'disposition.validation.reworkStageRequired' : null,
    blank: decision === DISPOSITION.REMAKE && blankId === null ? 'disposition.validation.blankRequired' : null,
    jobNumber: decision === DISPOSITION.REMAKE && !jobNumber.trim() ? 'disposition.validation.jobRequired' : null,
    route: decision === DISPOSITION.REMAKE && !stageIds.length ? 'disposition.validation.routeRequired' : null,
    reason: decision === DISPOSITION.REJECTED && text.length < REJECT_REASON_MIN_LENGTH ? 'disposition.validation.reasonTooShort'
      : reason.length > DISPOSITION_REASON_MAX_LENGTH ? 'disposition.validation.reasonTooLong' : null,
  }
  const show = (key: keyof typeof errors) => submitted && errors[key]
    ? t(errors[key], { min: REJECT_REASON_MIN_LENGTH, max: DISPOSITION_REASON_MAX_LENGTH, length: text.length }) : null

  const submit = (event: FormEvent) => {
    event.preventDefault()
    setSubmitted(true)
    if (decision === null || Object.values(errors).some(Boolean)) return
    const newBlank = decision === DISPOSITION.REMAKE
    mutation.mutate({
      reportId: report.id, decision,
      reworkStageId: decision === DISPOSITION.REWORK ? reworkStageId : null,
      blankId: newBlank ? blankId : null,
      jobNumber: newBlank ? jobNumber.trim() : null,
      stageIds: newBlank ? stageIds : null,
      reason: text || null,
    }, {
      onSuccess: updated => {
        onDecided(t(`disposition.success.${decision}`, { job: report.jobNumber, newJob: updated.decision?.newJobNumber ?? '' }))
        onClose()
      },
    })
  }

  return <form onSubmit={submit} noValidate className="grid gap-5 border-t border-border pt-5">
    {mutation.error && <FeedbackNotice status="danger" message={errorMessage(mutation.error)} eventKey={mutation.failureCount} />}
    <fieldset className="grid gap-3">
      <legend className="mb-2 text-sm font-medium">{t('disposition.decision')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></legend>
      {[DISPOSITION.REMAKE, DISPOSITION.REWORK, DISPOSITION.REJECTED].map(code => {
        const available = options.includes(code)
        return <label key={code} className={`flex gap-3 rounded-md border p-3 ${decision === code ? 'border-brand bg-brand/5' : 'border-border'} ${available ? 'cursor-pointer' : 'opacity-60'}`}>
          <input type="radio" name="disposition" value={code} className="mt-1" checked={decision === code} disabled={!available || mutation.isPending}
            onChange={() => setDecision(code)} />
          <span className="min-w-0">
            <span className="block text-sm font-medium">{t(dispositionLabelKey(code))}{report.qcRecommendation === code ? ` · ${t('disposition.recommended')}` : ''}</span>
            <span className="block text-xs leading-5 text-muted-foreground">{t(dispositionDescriptionKey(code))}</span>
            {code === DISPOSITION.REWORK && blocked && <span className="mt-1 block text-xs text-destructive">{t(blocked)}</span>}
          </span>
        </label>
      })}
      {show('decision') && <p role="alert" className="text-sm text-destructive">{show('decision')}</p>}
    </fieldset>

    {decision === DISPOSITION.REWORK && <fieldset className="grid gap-2">
      <legend className="mb-2 text-sm font-medium">{t('disposition.reworkStage')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></legend>
      {reworkStages.map(stage => <label key={stage.id} className="flex cursor-pointer items-center gap-2 text-sm">
        <input type="radio" name="rework-stage" checked={reworkStageId === stage.id} disabled={mutation.isPending} onChange={() => setReworkStageId(stage.id)} />
        {tp(`stages.${stage.stageCode}`, { defaultValue: stage.stageName })}
      </label>)}
      <p className="text-xs text-muted-foreground">{t('disposition.reworkHint')}</p>
      {show('reworkStage') && <p role="alert" className="text-sm text-destructive">{show('reworkStage')}</p>}
    </fieldset>}

    {decision === DISPOSITION.REMAKE && <div className="grid gap-5">
      <div className="grid gap-1">
        <BlankSelect id="disposition-blank" lensId={report.lensId} value={blankId} onChange={onBlank} disabled={mutation.isPending}
          error={show('blank') ? 'validation.blankRequired' : undefined} />
      </div>
      <TextField className="w-full gap-2" isInvalid={!!show('jobNumber')} isDisabled={mutation.isPending} validationBehavior="aria" value={jobNumber} onChange={setJobNumber}>
        <Label className="text-sm font-medium">{t('disposition.jobNumber')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></Label>
        <Input maxLength={30} autoComplete="off" className="tabular-nums" />
        <p className="text-xs text-muted-foreground">{t('disposition.jobNumberHint', { job: report.jobNumber })}</p>
        {show('jobNumber') && <FieldError>{show('jobNumber')}</FieldError>}
      </TextField>
      <RouteEditor id="disposition-route" stages={stages} coatingName={report.coatingName} skipArCoat={report.skipArCoat} value={stageIds} onChange={setRoute}
        disabled={mutation.isPending} error={show('route') ?? undefined} />
    </div>}

    <TextField className="w-full gap-2" isInvalid={!!show('reason')} isDisabled={mutation.isPending} validationBehavior="aria" value={reason} onChange={setReason}>
      <Label className="text-sm font-medium">
        {t(decision === DISPOSITION.REJECTED ? 'disposition.rejectReason' : 'disposition.note')}
        {decision === DISPOSITION.REJECTED && <span aria-hidden="true" className="ml-1 text-destructive">*</span>}
      </Label>
      <TextArea rows={3} maxLength={DISPOSITION_REASON_MAX_LENGTH} />
      <div className="flex items-start justify-between gap-3">
        <span className="min-w-0">{show('reason') && <FieldError>{show('reason')}</FieldError>}</span>
        <span className="shrink-0 text-xs tabular-nums text-muted-foreground">{reason.length}/{DISPOSITION_REASON_MAX_LENGTH}</span>
      </div>
    </TextField>

    <div className="dialog-actions flex justify-end gap-3">
      <Button variant="outline" onPress={onClose} isDisabled={mutation.isPending}>{tc('cancel')}</Button>
      <Button type="submit" variant={decision === DISPOSITION.REJECTED ? 'danger' : 'primary'} isPending={mutation.isPending}>{t('disposition.confirm')}</Button>
    </div>
  </form>
}
