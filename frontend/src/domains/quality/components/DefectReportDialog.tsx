import { Button, Label, ListBox, Select, TextArea, TextField } from '@heroui/react'
import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import type { DefectEye } from '@/types/quality'
import { useDefectCodes, useProductionEmployees, useReportDefect } from '../hooks/useDefectReport'

/** Description limit, same as other free-text reasons. */
const DESCRIPTION_MAX_LENGTH = 255
const NONE = '__none'
const EYES: DefectEye[] = ['R', 'L', 'BOTH']

export interface DefectTarget {
  jobId: number
  jobNumber: string
  /** Pre-selected origin stage: the stage the JOB is on. */
  stageId: number
}

interface DefectReportDialogProps {
  target: DefectTarget | null
  /** Route stages offered as "origin stage"; the caller owns the production catalog. */
  stages: { id: number; name: string }[]
  /** Pre-selected responsible worker (usually the reporter). */
  defaultResponsibleId: number | null | undefined
  onClose: () => void
  onSuccess: (message: string) => void
}

/** UC-WK-03: the JOB stops until QC confirms the report. Defect group, recommendation and readings are QC-only fields. */
export function DefectReportDialog(props: DefectReportDialogProps) {
  const { t } = useTranslation('quality')
  return <AppModal open={!!props.target} onClose={props.onClose} title={t('defect.title')}>
    {props.target && <DefectForm {...props} target={props.target} />}
  </AppModal>
}

function DefectForm({ target, stages, defaultResponsibleId, onClose, onSuccess }: DefectReportDialogProps & { target: DefectTarget }) {
  const { t } = useTranslation('quality')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const codes = useDefectCodes()
  const employees = useProductionEmployees()
  const mutation = useReportDefect()
  const [eye, setEye] = useState<DefectEye | null>(null)
  const [codeId, setCodeId] = useState<number | null>(null)
  const [originStageId, setOriginStageId] = useState<number | null>(target.stageId)
  const [responsibleId, setResponsibleId] = useState<number | null>(defaultResponsibleId ?? null)
  const [description, setDescription] = useState('')
  const [submitted, setSubmitted] = useState(false)

  const errors = {
    code: codeId === null ? 'defect.validation.codeRequired' : null,
    responsible: responsibleId === null ? 'defect.validation.responsibleRequired' : null,
    description: !description.trim() ? 'defect.validation.descriptionRequired' : description.length > DESCRIPTION_MAX_LENGTH ? 'defect.validation.descriptionTooLong' : null,
  }
  const show = (key: keyof typeof errors) => submitted && errors[key] ? t(errors[key], { max: DESCRIPTION_MAX_LENGTH }) : null

  const submit = (event: FormEvent) => {
    event.preventDefault()
    setSubmitted(true)
    if (codeId === null || responsibleId === null || errors.description) return
    mutation.mutate(
      { jobId: target.jobId, eye, defectCodeId: codeId, originStageId, responsibleEmployeeId: responsibleId, description: description.trim() },
      { onSuccess: () => { onSuccess(t('defect.success', { job: target.jobNumber })); onClose() } },
    )
  }

  const loadError = codes.error ?? employees.error
  return <form onSubmit={submit} noValidate className="grid gap-5">
    <p className="text-sm leading-6 text-muted-foreground">{t('defect.description', { job: target.jobNumber })}</p>
    {loadError && <FeedbackNotice status="danger" message={errorMessage(loadError)} eventKey={Math.max(codes.errorUpdatedAt, employees.errorUpdatedAt)} />}
    {mutation.error && <FeedbackNotice status="danger" message={errorMessage(mutation.error)} eventKey={mutation.failureCount} />}
    <Picker id="defect-code" label={t('defect.code')} required value={codeId} error={show('code')} disabled={mutation.isPending}
      options={(codes.data ?? []).map(code => ({ id: code.id, label: `${code.code} – ${t(`defectCodes.${code.code}`, { defaultValue: code.name })}` }))} onChange={setCodeId} />
    <div className="grid gap-5 sm:grid-cols-2">
      <Picker id="defect-eye" label={t('defect.eye')} value={eye} disabled={mutation.isPending}
        options={EYES.map(value => ({ id: value, label: t(`defect.eyes.${value}`) }))} onChange={setEye} />
      <Picker id="defect-origin" label={t('defect.originStage')} value={originStageId} disabled={mutation.isPending}
        options={stages.map(stage => ({ id: stage.id, label: stage.name }))} onChange={setOriginStageId} />
    </div>
    <Picker id="defect-responsible" label={t('defect.responsible')} required value={responsibleId} error={show('responsible')} disabled={mutation.isPending}
      options={(employees.data ?? []).map(employee => ({ id: employee.id, label: `${employee.code} – ${employee.name}` }))} onChange={setResponsibleId} />
    <TextField className="w-full gap-2" isInvalid={!!show('description')} isDisabled={mutation.isPending} validationBehavior="aria" value={description} onChange={setDescription}>
      <Label htmlFor="defect-description" className="text-sm font-medium">{t('defect.details')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></Label>
      <TextArea id="defect-description" rows={3} maxLength={DESCRIPTION_MAX_LENGTH} aria-required="true" aria-describedby="defect-description-counter" />
      <div className="flex items-start justify-between gap-3">
        <span className="min-w-0 text-sm text-destructive" role={show('description') ? 'alert' : undefined}>{show('description')}</span>
        <span id="defect-description-counter" className="shrink-0 text-xs tabular-nums text-muted-foreground" aria-live="polite">{description.length}/{DESCRIPTION_MAX_LENGTH}</span>
      </div>
    </TextField>
    <p className="text-sm text-muted-foreground">{t('defect.stopNotice')}</p>
    <div className="flex justify-end gap-3">
      <Button variant="outline" onPress={onClose} isDisabled={mutation.isPending}>{tc('cancel')}</Button>
      <Button type="submit" variant="danger" isPending={mutation.isPending}>{t('defect.submit')}</Button>
    </div>
  </form>
}

interface PickerProps<T extends string | number> {
  id: string
  label: string
  value: T | null
  options: { id: T; label: string }[]
  onChange: (value: T | null) => void
  required?: boolean
  error?: string | null
  disabled?: boolean
}

/** Single select; optional pickers get an empty "—" choice. */
function Picker<T extends string | number>({ id, label, value, options, onChange, required, error, disabled }: PickerProps<T>) {
  const { t } = useTranslation('quality')
  const items = required ? options : [{ id: NONE, label: t('defect.none') }, ...options]
  return <Select className="w-full" isDisabled={disabled} isInvalid={!!error} aria-label={label} placeholder={t('defect.choose')}
    value={value ?? (required ? null : NONE)}
    onChange={next => {
      const option = options.find(item => String(item.id) === String(next))
      onChange(option ? option.id : null)
    }}>
    <Label id={`${id}-label`}>{label}{required && <span aria-hidden="true" className="ml-1 text-destructive">*</span>}</Label>
    <Select.Trigger className="min-h-10"><Select.Value /><Select.Indicator /></Select.Trigger>
    <Select.Popover><ListBox aria-labelledby={`${id}-label`}>
      {items.map(item => <ListBox.Item key={String(item.id)} id={item.id} textValue={item.label}>
        <Label>{item.label}</Label><ListBox.ItemIndicator />
      </ListBox.Item>)}
    </ListBox></Select.Popover>
    {error && <p role="alert" className="text-sm text-destructive">{error}</p>}
  </Select>
}
