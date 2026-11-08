import { Button, Label, TextArea, TextField } from '@heroui/react'
import { ImagePlus, X } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { DISPOSITION, type ConfirmDefectRequest, type DefectEye, type DispositionCode } from '@/types/quality'
import { dispositionDescriptionKey, dispositionLabelKey } from '../constants/disposition'
import { MEASUREMENTS_MAX_LENGTH } from '../constants/qcPolicy'
import { useDefectCodes, useProductionEmployees } from '../hooks/useDefectReport'
import { Picker } from './Picker'

const DESCRIPTION_MAX_LENGTH = 255
const EYES: DefectEye[] = ['R', 'L', 'BOTH']
/** QC proposes new blank or same-lens correction; rejecting is the Lab Leader's call (GBR-QC-09). */
const RECOMMENDATIONS: DispositionCode[] = [DISPOSITION.SAME_LENS, DISPOSITION.NEW_BLANK]
const PHOTO_TYPES = ['image/jpeg', 'image/png', 'image/webp']
// PENDING: chờ DN chốt số ảnh tối đa và dung lượng (cùng giá trị với DefectReportDialog).
const PHOTO_MAX_COUNT = 5
const PHOTO_MAX_MB = 5

export type QcReportValues = ConfirmDefectRequest

interface QcReportFormProps {
  /** Stages of the JOB route, already labelled, offered as origin stage. */
  stages: { id: number; name: string }[]
  /** GBR-QC-07: worker suggested from the stage log for a given origin stage, or null. */
  suggestResponsible: (stageId: number) => number | null
  /** Pre-filled values: the worker's self-check report, or the suggestion for a new FAIL. */
  initial: Partial<QcReportValues>
  /** An AR-coated lens cannot be corrected on the same lens (GBR-CM-26). */
  arCoated: boolean
  /** Photos are attached when QC creates the report; a confirmed self-check keeps the worker's photos. */
  allowPhotos: boolean
  submitLabel: string
  isPending: boolean
  error: Error | null
  failureCount: number
  onSubmit: (values: QcReportValues, photos: File[]) => void
  onCancel: () => void
}

/**
 * UC-QC-02 Create QC Report, also used to confirm a worker self-check. Defect code from the catalog with its
 * group (GBR-QC-06/11); origin stage and responsible worker are required and suggested from the stage log
 * (GBR-QC-07, MSG-QC-04); photos optional (GBR-QC-08); QC recommends, the Lab Leader decides (GBR-QC-09).
 */
export function QcReportForm(props: QcReportFormProps) {
  const { stages, suggestResponsible, initial, arCoated, allowPhotos, submitLabel, isPending, error, failureCount, onSubmit, onCancel } = props
  const { t } = useTranslation('quality')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const codes = useDefectCodes()
  const employees = useProductionEmployees()
  const [codeId, setCodeId] = useState<number | null>(initial.defectCodeId ?? null)
  const [eye, setEye] = useState<DefectEye | null>(initial.eye ?? null)
  const [originStageId, setOriginStageId] = useState<number | null>(initial.originStageId ?? null)
  const [responsibleId, setResponsibleId] = useState<number | null>(initial.responsibleEmployeeId ?? null)
  const [measurements, setMeasurements] = useState(initial.measurements ?? '')
  const [description, setDescription] = useState(initial.description ?? '')
  const [recommendation, setRecommendation] = useState<DispositionCode | null>(initial.qcRecommendation ?? null)
  const [photos, setPhotos] = useState<File[]>([])
  const [photoError, setPhotoError] = useState<string | null>(null)
  const [submitted, setSubmitted] = useState(false)

  const errors = {
    code: codeId === null ? 'defect.validation.codeRequired' : null,
    eye: eye === null ? 'defect.validation.eyeRequired' : null,
    origin: originStageId === null ? 'qc.validation.originRequired' : null,
    responsible: responsibleId === null ? 'qc.validation.originRequired' : null,
    description: !description.trim() ? 'defect.validation.descriptionRequired' : description.length > DESCRIPTION_MAX_LENGTH ? 'defect.validation.descriptionTooLong' : null,
    measurements: measurements.length > MEASUREMENTS_MAX_LENGTH ? 'defect.validation.descriptionTooLong' : null,
    recommendation: recommendation === null ? 'qc.validation.recommendationRequired' : null,
  }
  const codeLabel = codes.data?.find(code => code.id === codeId)?.code ?? ''
  const show = (key: keyof typeof errors) => submitted && errors[key]
    ? t(errors[key], { max: key === 'measurements' ? MEASUREMENTS_MAX_LENGTH : DESCRIPTION_MAX_LENGTH, code: codeLabel }) : null

  const changeOrigin = (stageId: number | null) => {
    setOriginStageId(stageId)
    // Follow the stage log unless QC already picked someone else by hand.
    const suggested = stageId === null ? null : suggestResponsible(stageId)
    if (suggested !== null) setResponsibleId(suggested)
  }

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
    if (Object.values(errors).some(Boolean) || codeId === null || eye === null || originStageId === null || responsibleId === null || recommendation === null) return
    onSubmit({
      defectCodeId: codeId, eye, originStageId, responsibleEmployeeId: responsibleId, description: description.trim(),
      qcRecommendation: recommendation, measurements: measurements.trim() || null,
    }, photos)
  }

  const loadError = codes.error ?? employees.error
  return <form onSubmit={submit} noValidate className="grid gap-5">
    {loadError && <FeedbackNotice status="danger" message={errorMessage(loadError)} eventKey={Math.max(codes.errorUpdatedAt, employees.errorUpdatedAt)} />}
    {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={failureCount} />}
    <Picker id="qc-code" label={t('defect.code')} required value={codeId} error={show('code')} disabled={isPending}
      options={(codes.data ?? []).map(code => ({
        id: code.id,
        label: `${code.category ? `${t(`defectGroups.${code.category}`, { defaultValue: code.category })} · ` : ''}${code.code} – ${t(`defectCodes.${code.code}`, { defaultValue: code.name })}`,
      }))} onChange={setCodeId} />
    <div className="grid gap-5 sm:grid-cols-2">
      <Picker id="qc-eye" label={t('defect.eye')} required value={eye} error={show('eye')} disabled={isPending}
        options={EYES.map(value => ({ id: value, label: t(`defect.eyes.${value}`) }))} onChange={setEye} />
      <Picker id="qc-origin" label={t('defect.originStage')} required value={originStageId} error={show('origin')} disabled={isPending}
        options={stages.map(stage => ({ id: stage.id, label: stage.name }))} onChange={changeOrigin} />
    </div>
    <Picker id="qc-responsible" label={t('defect.responsible')} required value={responsibleId} error={show('responsible')} disabled={isPending}
      options={(employees.data ?? []).map(employee => ({ id: employee.id, label: `${employee.code} – ${employee.name}` }))} onChange={setResponsibleId} />
    <p className="-mt-3 text-xs text-muted-foreground">{t('qc.suggestHint')}</p>

    <TextField className="w-full gap-2" isInvalid={!!show('measurements')} isDisabled={isPending} validationBehavior="aria" value={measurements} onChange={setMeasurements}>
      <Label className="text-sm font-medium">{t('qc.measurements')}</Label>
      <TextArea rows={2} maxLength={MEASUREMENTS_MAX_LENGTH} placeholder={t('qc.measurementsPlaceholder')} />
    </TextField>
    <TextField className="w-full gap-2" isInvalid={!!show('description')} isDisabled={isPending} validationBehavior="aria" value={description} onChange={setDescription}>
      <Label className="text-sm font-medium">{t('defect.details')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></Label>
      <TextArea rows={3} maxLength={DESCRIPTION_MAX_LENGTH} />
      {show('description') && <p role="alert" className="text-sm text-destructive">{show('description')}</p>}
    </TextField>

    <fieldset className="grid gap-2">
      <legend className="mb-2 text-sm font-medium">{t('qc.recommendation')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></legend>
      {RECOMMENDATIONS.map(code => {
        const blocked = code === DISPOSITION.SAME_LENS && arCoated
        return <label key={code} className={`flex gap-3 rounded-md border p-3 ${recommendation === code ? 'border-brand bg-brand/5' : 'border-border'} ${blocked ? 'opacity-60' : 'cursor-pointer'}`}>
          <input type="radio" name="qc-recommendation" className="mt-1" checked={recommendation === code} disabled={blocked || isPending} onChange={() => setRecommendation(code)} />
          <span className="min-w-0">
            <span className="block text-sm font-medium">{t(dispositionLabelKey(code))}</span>
            <span className="block text-xs leading-5 text-muted-foreground">{t(dispositionDescriptionKey(code))}</span>
            {blocked && <span className="mt-1 block text-xs text-destructive">{t('disposition.blocked.arCoated')}</span>}
          </span>
        </label>
      })}
      {show('recommendation') && <p role="alert" className="text-sm text-destructive">{show('recommendation')}</p>}
    </fieldset>

    {allowPhotos && <div className="grid gap-2">
      <span className="text-sm font-medium">{t('defect.photos')}</span>
      <label className={`inline-flex w-fit cursor-pointer items-center gap-2 rounded-md border px-3 py-2 text-sm hover:bg-muted ${isPending || photos.length >= PHOTO_MAX_COUNT ? 'pointer-events-none opacity-50' : ''}`}>
        <ImagePlus size={16} aria-hidden="true" />{t('defect.addPhotos')}
        <input type="file" className="sr-only" accept={PHOTO_TYPES.join(',')} multiple disabled={isPending || photos.length >= PHOTO_MAX_COUNT}
          onChange={event => { addPhotos(event.target.files); event.target.value = '' }} />
      </label>
      <span className="text-xs text-muted-foreground">{t('defect.photoHint', { count: PHOTO_MAX_COUNT, max: PHOTO_MAX_MB })}</span>
      {photoError && <p role="alert" className="text-sm text-destructive">{photoError}</p>}
      {photos.length > 0 && <ul className="grid gap-1">
        {photos.map((photo, index) => <li key={`${photo.name}-${index}`} className="flex items-center justify-between gap-2 rounded-md bg-muted px-3 py-1.5 text-sm">
          <span className="min-w-0 truncate">{photo.name}</span>
          <Button size="sm" variant="ghost" isIconOnly aria-label={t('defect.removePhoto', { name: photo.name })} isDisabled={isPending}
            onPress={() => setPhotos(current => current.filter((_, at) => at !== index))}><X size={14} aria-hidden="true" /></Button>
        </li>)}
      </ul>}
    </div>}

    <p className="text-sm text-muted-foreground">{t('qc.lockNotice')}</p>
    <div className="flex justify-end gap-3">
      <Button variant="outline" onPress={onCancel} isDisabled={isPending}>{tc('cancel')}</Button>
      <Button type="submit" variant="danger" isPending={isPending}>{submitLabel}</Button>
    </div>
  </form>
}
