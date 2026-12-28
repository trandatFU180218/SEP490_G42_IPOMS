import { Button, FieldError, Input, Label, TextArea, TextField } from '@heroui/react'
import { useCallback, useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { DetailPanel } from '@/components/common/DetailPanel'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { DISPOSITION, DEFECT_STATUS, type DefectEye, type DefectReportDetailResponse, type DispositionCode } from '@/types/quality'
import { BlankSelect } from '@/domains/production/components/BlankSelect'
import { sortStages } from '@/domains/production/constants/orderStages'
import { JOB_NUMBER_MAX_LENGTH } from '@/domains/production/utils/setupValidation'
import { useBlankSuggestions, useProductionStages } from '@/domains/production/hooks/useOrderSetup'
import { useJobDetail } from '@/domains/production/hooks/useJobs'
import { DefectReportSummary } from '@/domains/quality/components/DefectReportSummary'
import {
  DISPOSITION_REASON_MAX_LENGTH,
  REJECT_REASON_MIN_LENGTH,
  REWORK_STAGE_CODES,
  allowedDispositions,
  dispositionDescriptionKey,
  dispositionLabelKey,
  remakeNeedsNewJobNumber,
  sameLensBlockKey,
} from '@/domains/quality/constants/disposition'
import { useDecideDefect } from '@/domains/quality/hooks/useDefectReport'

interface DispositionDialogProps {
  report: DefectReportDetailResponse | null
  onClose: () => void
  onDecided: (message: string) => void
}

/**
 * UC-LL-04/05/08 (lab_disposition, DB V11): inspect a confirmed defect, see the QC recommendation (qc_recommendation) and the
 * per-eye QC results, then decide REWORK (back to stage 2 Surface or 3 Hard Coat, return_stage_id required; a new stage
 * execution marked is_rework, then QC1 / printing / QC2 again), REMAKE (new JOB with a new blank, the order's stages from
 * stage 1) or REJECTED (reason required). An AR-coated lens can only be remade or rejected (GBR-CM-26). Read-only once decided.
 */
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
  const reworkStages = stages.filter(stage => REWORK_STAGE_CODES.includes(stage.stageCode) && report.orderStageIds.includes(stage.id))
  // A remake follows the stages of the order from stage 1 (rx_order_stage, decision 15/11); it is not chosen again here.
  const orderStages = sortStages(stages).filter(stage => report.orderStageIds.includes(stage.id))

  const [decision, setDecision] = useState<DispositionCode | null>(report.qcRecommendation && options.includes(report.qcRecommendation) ? report.qcRecommendation : null)
  const [remakeEye, setRemakeEye] = useState<DefectEye>(report.eye)
  const [reworkStageId, setReworkStageId] = useState<number | null>(null)
  const blankSuggestions = useBlankSuggestions(report.lensId).data
  // The first suggested blank is pre-selected (develop 2c472b6) until the Lab Leader picks another one.
  const [pickedBlankId, setBlankId] = useState<number | null | undefined>(undefined)
  const blankId = pickedBlankId === undefined ? blankSuggestions?.[0]?.id ?? null : pickedBlankId
  // Old number by default (GBR-LL-26); empty when the other eye still runs on the old JOB, which keeps that number.
  const lenses = useJobDetail(report.jobId).data?.lenses
  const needsNewJobNumber = remakeNeedsNewJobNumber(lenses, remakeEye) === true
  const [typedJobNumber, setJobNumber] = useState<string | null>(null)
  const jobNumber = typedJobNumber ?? (needsNewJobNumber ? '' : report.jobNumber)
  const chooseRemakeEye = (eye: DefectEye) => {
    setRemakeEye(eye)
    setJobNumber(null)
  }
  const [reason, setReason] = useState('')
  const [submitted, setSubmitted] = useState(false)
  const [confirmingCancel, setConfirmingCancel] = useState(false)
  const onBlank = useCallback((value: number | null) => setBlankId(value), [])

  const isSingleEyeReport = report.eye !== 'BOTH'
  const widenedToBoth = decision === DISPOSITION.REMAKE && isSingleEyeReport && remakeEye === 'BOTH'
  const reasonRequired = decision === DISPOSITION.REJECTED || widenedToBoth

  const text = reason.trim()
  const errors = {
    decision: decision === null ? 'disposition.validation.decisionRequired' : null,
    reworkStage: decision === DISPOSITION.REWORK && reworkStageId === null ? 'disposition.validation.reworkStageRequired' : null,
    blank: decision === DISPOSITION.REMAKE && blankId === null ? 'disposition.validation.blankRequired' : null,
    jobNumber: decision === DISPOSITION.REMAKE && !jobNumber.trim() ? 'disposition.validation.jobRequired' : null,
    reason: decision === DISPOSITION.REJECTED && text.length < REJECT_REASON_MIN_LENGTH ? 'disposition.validation.reasonTooShort'
      : widenedToBoth && !text ? 'disposition.validation.bothReasonRequired'
      : reason.length > DISPOSITION_REASON_MAX_LENGTH ? 'disposition.validation.reasonTooLong' : null,
  }
  const show = (key: keyof typeof errors) => submitted && errors[key]
    ? t(errors[key], { min: REJECT_REASON_MIN_LENGTH, max: DISPOSITION_REASON_MAX_LENGTH, length: text.length }) : null

  const submit = (event: FormEvent) => {
    event.preventDefault()
    setSubmitted(true)
    if (decision === null || Object.values(errors).some(Boolean)) return
    // UC-LL-08 step 3.3: Cancelled is final and stops the whole pair, so it is confirmed first.
    if (decision === DISPOSITION.REJECTED) return setConfirmingCancel(true)
    save()
  }

  const save = () => {
    if (decision === null) return
    const newBlank = decision === DISPOSITION.REMAKE
    mutation.mutate({
      reportId: report.id, decision,
      eye: newBlank ? remakeEye : report.eye,
      reworkStageId: decision === DISPOSITION.REWORK ? reworkStageId : null,
      blankId: newBlank ? blankId : null,
      jobNumber: newBlank ? jobNumber.trim() : null,
      reason: text || null,
    }, {
      onSuccess: updated => {
        onDecided(t(`disposition.success.${decision}`, { job: report.jobNumber, newJob: updated.decision?.newJobNumber ?? '' }))
        onClose()
      },
      onError: () => setConfirmingCancel(false),
    })
  }

  return <form onSubmit={submit} noValidate className="grid gap-5 border-t border-border pt-5">
    {mutation.error && <FeedbackNotice status="danger" message={errorMessage(mutation.error)} eventKey={mutation.failureCount} />}
    {/* QC preliminary recommendation (qc_recommendation, GBR-QC-09): pre-selected, the Lab Leader decides. */}
    {report.qcRecommendation && <p className="rounded-md border border-border bg-background px-3 py-2 text-sm">
      {t('disposition.qcSuggests', { decision: t(dispositionLabelKey(report.qcRecommendation)) })}
      {report.qcRecommendation === DISPOSITION.REWORK && blocked ? ` · ${t(blocked)}` : ''}
    </p>}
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
      {isSingleEyeReport && <fieldset className="grid gap-2">
        <legend className="mb-1 text-sm font-medium">{t('disposition.remakeEye')}</legend>
        <label className="flex cursor-pointer items-center gap-2 text-sm">
          <input type="radio" name="remake-eye" checked={remakeEye === report.eye} disabled={mutation.isPending} onChange={() => chooseRemakeEye(report.eye)} />
          {t('disposition.remakeEyeSingle', { eye: t(`defect.eyes.${report.eye}`) })}
        </label>
        <label className="flex cursor-pointer items-center gap-2 text-sm">
          <input type="radio" name="remake-eye" checked={remakeEye === 'BOTH'} disabled={mutation.isPending} onChange={() => chooseRemakeEye('BOTH')} />
          {t('disposition.remakeEyeBoth')}
        </label>
        <p className="text-xs text-muted-foreground">{t('disposition.remakeEyeHint')}</p>
      </fieldset>}
      <div className="grid gap-1">
        <BlankSelect id="disposition-blank" lensId={report.lensId} value={blankId} onChange={onBlank} disabled={mutation.isPending}
          error={show('blank') ? 'validation.blankRequired' : undefined} />
      </div>
      <TextField className="w-full gap-2" isInvalid={!!show('jobNumber')} isDisabled={mutation.isPending} validationBehavior="aria" value={jobNumber} onChange={setJobNumber}>
        <Label className="text-sm font-medium">{t('disposition.jobNumber')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></Label>
        <Input maxLength={JOB_NUMBER_MAX_LENGTH} autoComplete="off" className="tabular-nums" />
        <p className="text-xs text-muted-foreground">
          {needsNewJobNumber
            ? t('disposition.remakeNewJobHint', { job: report.jobNumber })
            : t('disposition.jobNumberHint', { job: report.jobNumber })}
        </p>
        {show('jobNumber') && <FieldError>{show('jobNumber')}</FieldError>}
      </TextField>
      <p className="text-sm text-muted-foreground">{t('disposition.remakeStages', { stages: orderStages.map(stage => tp(`stages.${stage.stageCode}`, { defaultValue: stage.stageName })).join(' → ') || '-' })}</p>
    </div>}

    <TextField className="w-full gap-2" isInvalid={!!show('reason')} isDisabled={mutation.isPending} validationBehavior="aria" value={reason} onChange={setReason}>
      <Label className="text-sm font-medium">
        {decision === DISPOSITION.REJECTED ? t('disposition.rejectReason')
          : widenedToBoth ? t('disposition.remakeBothReason')
          : t('disposition.note')}
        {reasonRequired && <span aria-hidden="true" className="ml-1 text-destructive">*</span>}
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

    <ConfirmDialog open={confirmingCancel} tone="danger" busy={mutation.isPending}
      title={t('disposition.cancelConfirm.title', { job: report.jobNumber })} message={t('disposition.cancelConfirm.message')}
      confirmLabel={t('disposition.cancelConfirm.submit')} cancelLabel={t('disposition.cancelConfirm.back')}
      onConfirm={save} onClose={() => setConfirmingCancel(false)} />
  </form>
}
