import { Button, Label, TextArea, TextField } from '@heroui/react'
import { X } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import type { DefectEye } from '@/types/quality'
import { useDefectCodes, useProductionEmployees, useReportDefect } from '../hooks/useDefectReport'
import { Picker } from './Picker'

/** defect_report.description VARCHAR(500), optional (DB V11). */
const DESCRIPTION_MAX_LENGTH = 500
const EYES: DefectEye[] = ['R', 'L', 'BOTH']
/** Defect photos are optional (UC-WK-03). PENDING: chờ DN chốt số ảnh tối đa và dung lượng; giá trị dưới là đề xuất. */
const PHOTO_TYPES = ['image/jpeg', 'image/png', 'image/webp']
const PHOTO_MAX_COUNT = 5
const PHOTO_MAX_MB = 5

export interface DefectTarget {
  jobId: number
  jobNumber: string
  /** Pre-selected stage that caused the defect (responsible_stage_id): the stage the JOB is on. */
  stageId: number
}

interface DefectReportDialogProps {
  target: DefectTarget | null
  /** Route stages offered as "origin stage"; the caller owns the production catalog. */
  stages: { id: number; name: string }[]
  /** Pre-selected responsible worker (usually the reporter); optional (responsible_worker_id). */
  defaultResponsibleId: number | null | undefined
  onClose: () => void
  onSuccess: (message: string) => void
}

/**
 * UC-WK-03: report a defect of the JOB (lens pair) for eye R / L / BOTH (defect_report.production_job_id + eye). Defect code
 * (groups G1–G8) and the stage that caused it (default: current stage) are required; responsible worker and description
 * (≤ 500) are optional. PENDING: the JOB stops until QC confirms the report; DB V11 has no such QC confirmation step.
 */
export function DefectReportDialog(props: DefectReportDialogProps) {
  const { t } = useTranslation('quality')
  return <AppModal form open={!!props.target} onClose={props.onClose} title={t('defect.title')}>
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
  const [photos, setPhotos] = useState<File[]>([])
  const [photoError, setPhotoError] = useState<string | null>(null)
  const [submitted, setSubmitted] = useState(false)

  const errors = {
    eye: eye === null ? 'defect.validation.eyeRequired' : null,
    code: codeId === null ? 'defect.validation.codeRequired' : null,
    origin: originStageId === null ? 'defect.validation.originRequired' : null,
    description: description.length > DESCRIPTION_MAX_LENGTH ? 'defect.validation.descriptionTooLong' : null,
  }
  const show = (key: keyof typeof errors) => submitted && errors[key] ? t(errors[key], { max: DESCRIPTION_MAX_LENGTH }) : null

  // MSG-CM-03 for a file that is not an accepted image; size and count limits are policy values above.
  const addPhotos = (files: FileList | null) => {
    const picked = Array.from(files ?? [])
    if (picked.some(file => !PHOTO_TYPES.includes(file.type))) return setPhotoError(t('defect.validation.photoFormat'))
    if (picked.some(file => file.size > PHOTO_MAX_MB * 1024 * 1024)) return setPhotoError(t('defect.validation.photoSize', { max: PHOTO_MAX_MB }))
    if (photos.length + picked.length > PHOTO_MAX_COUNT) return setPhotoError(t('defect.validation.photoCount', { max: PHOTO_MAX_COUNT }))
    setPhotoError(null)
    setPhotos(current => [...current, ...picked])
  }

  const submit = (event: FormEvent) => {
    event.preventDefault()
    setSubmitted(true)
    if (eye === null || codeId === null || originStageId === null || errors.description) return
    mutation.mutate(
      { jobId: target.jobId, photos, eye, defectCodeId: codeId, originStageId, responsibleEmployeeId: responsibleId, description: description.trim() },
      { onSuccess: () => { onSuccess(t('defect.success', { job: target.jobNumber })); onClose() } },
    )
  }

  const loadError = codes.error ?? employees.error
  return <form onSubmit={submit} noValidate className="grid gap-5">
    <p className="text-sm leading-6 text-muted-foreground">{t('defect.description', { job: target.jobNumber })}</p>
    {loadError && <FeedbackNotice status="danger" message={errorMessage(loadError)} eventKey={Math.max(codes.errorUpdatedAt, employees.errorUpdatedAt)} />}
    {mutation.error && <FeedbackNotice status="danger" message={errorMessage(mutation.error)} eventKey={mutation.failureCount} />}
    <Picker id="defect-code" label={t('defect.code')} required value={codeId} error={show('code')} disabled={mutation.isPending}
      options={(codes.data ?? []).map(code => ({ id: code.id, label: `${code.code} - ${t(`defectCodes.${code.code}`, { defaultValue: code.name })}` }))} onChange={setCodeId} />
    <div className="grid gap-5 sm:grid-cols-2">
      <Picker id="defect-eye" label={t('defect.eye')} required value={eye} error={show('eye')} disabled={mutation.isPending}
        options={EYES.map(value => ({ id: value, label: t(`defect.eyes.${value}`) }))} onChange={setEye} />
      <Picker id="defect-origin" label={t('defect.originStage')} required value={originStageId} error={show('origin')} disabled={mutation.isPending}
        options={stages.map(stage => ({ id: stage.id, label: stage.name }))} onChange={setOriginStageId} />
    </div>
    <Picker id="defect-responsible" label={t('defect.responsible')} value={responsibleId} disabled={mutation.isPending}
      options={(employees.data ?? []).map(employee => ({ id: employee.id, label: `${employee.code} - ${employee.name}` }))} onChange={setResponsibleId} />
    <TextField className="w-full gap-2" isInvalid={!!show('description')} isDisabled={mutation.isPending} validationBehavior="aria" value={description} onChange={setDescription}>
      <Label htmlFor="defect-description" className="text-sm font-medium">{t('defect.details')}</Label>
      <TextArea id="defect-description" rows={3} maxLength={DESCRIPTION_MAX_LENGTH} aria-describedby="defect-description-counter" />
      <div className="flex items-start justify-between gap-3">
        <span className="min-w-0 text-sm text-destructive" role={show('description') ? 'alert' : undefined}>{show('description')}</span>
        <span id="defect-description-counter" className="shrink-0 text-xs tabular-nums text-muted-foreground" aria-live="polite">{description.length}/{DESCRIPTION_MAX_LENGTH}</span>
      </div>
    </TextField>
    <div className="grid gap-2">
      <span className="text-sm font-medium">{t('defect.photos')}</span>
      <label className={`inline-flex w-fit cursor-pointer items-center gap-2 rounded-md border px-3 py-2 text-sm hover:bg-muted ${mutation.isPending || photos.length >= PHOTO_MAX_COUNT ? 'pointer-events-none opacity-50' : ''}`}>
        {t('defect.addPhotos')}
        <input type="file" className="sr-only" accept={PHOTO_TYPES.join(',')} multiple disabled={mutation.isPending || photos.length >= PHOTO_MAX_COUNT}
          onChange={event => { addPhotos(event.target.files); event.target.value = '' }} />
      </label>
      <span className="text-xs text-muted-foreground">{t('defect.photoHint', { count: PHOTO_MAX_COUNT, max: PHOTO_MAX_MB })}</span>
      {photoError && <p role="alert" className="text-sm text-destructive">{photoError}</p>}
      {photos.length > 0 && <ul className="grid gap-1">
        {photos.map((photo, index) => <li key={`${photo.name}-${index}`} className="flex items-center justify-between gap-2 rounded-md bg-muted px-3 py-1.5 text-sm">
          <span className="min-w-0 truncate">{photo.name}</span>
          <Button size="sm" variant="ghost" isIconOnly aria-label={t('defect.removePhoto', { name: photo.name })} isDisabled={mutation.isPending}
            onPress={() => setPhotos(current => current.filter((_, at) => at !== index))}><X size={14} aria-hidden="true" /></Button>
        </li>)}
      </ul>}
    </div>
    <p className="text-sm text-muted-foreground">{t('defect.stopNotice')}</p>
    <div className="dialog-actions flex justify-end gap-3">
      <Button variant="outline" onPress={onClose} isDisabled={mutation.isPending}>{tc('cancel')}</Button>
      <Button type="submit" variant="danger" isPending={mutation.isPending}>{t('defect.submit')}</Button>
    </div>
  </form>
}
