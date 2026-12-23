import { Button, ComboBox, Input, Label, ListBox, TextArea, TextField } from '@heroui/react'
import { useRef, useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { FileThumbnails } from '@/components/common/FileThumbnails'
import { useFileThumbnails } from '@/hooks/useFileThumbnails'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { DISPOSITION, type DefectEye, type DefectReportRequest, type DispositionCode } from '@/types/quality'
import { dispositionDescriptionKey, dispositionLabelKey } from '../constants/disposition'
import { QC_TEXT_MAX_LENGTH } from '../constants/qcPolicy'
import { useDefectCodes, useProductionEmployees } from '../hooks/useDefectReport'
import { Picker } from './Picker'

/** defect_report.description VARCHAR(500), optional. */
const DESCRIPTION_MAX_LENGTH = QC_TEXT_MAX_LENGTH
const EYES: DefectEye[] = ['R', 'L', 'BOTH']
/** QC / Worker proposes new blank or same-lens correction; cancelling is the Lab Leader's call (GBR-QC-09). */
const RECOMMENDATIONS: DispositionCode[] = [DISPOSITION.REWORK, DISPOSITION.REMAKE]
const PHOTO_TYPES = ['image/jpeg', 'image/png', 'image/webp']
// PENDING: chờ DN chốt số ảnh tối đa và dung lượng.
const PHOTO_MAX_COUNT = 5
const PHOTO_MAX_MB = 5

export type QcReportValues = Omit<DefectReportRequest, 'inspection'> & { qcRecommendation: DispositionCode }

interface QcReportFormProps {
  /** Stages of the JOB route, already labelled, offered as origin stage. */
  stages: { id: number; name: string }[]
  /** GBR-QC-07: worker suggested from the stage log for a given origin stage, or null. */
  suggestResponsible: (stageId: number) => number | null
  /** Pre-filled values: the suggestion for a new FAIL or worker report. */
  initial: Partial<QcReportValues>
  /** An AR-coated lens cannot be corrected on the same lens (GBR-CM-26). */
  arCoated: boolean
  /** Eye fixed by the per-eye QC results (the FAIL eyes); the picker is then read only. */
  fixedEye?: DefectEye
  /** UC-QC-02 (MSG-QC-04): responsible worker is required for QC defect reports; optional for worker reports (GBR-QC-07). */
  requireResponsible?: boolean
  /** Photos are attached when creating the report. */
  allowPhotos: boolean
  submitLabel: string
  isPending: boolean
  error: Error | null
  failureCount: number
  onSubmit: (values: QcReportValues, photos: File[]) => void
  onCancel: () => void
}

/**
 * UC-QC-02 / UC-WK-03 Create Defect Report (used by both QC and Worker; goes straight to Lab Leader).
 * defect_report (DB V11): JOB + eye, defect code with its group G1–G8 (GBR-QC-06/11) and the stage that caused it
 * required; responsible worker suggested from the stage log (GBR-QC-07) but optional; description optional ≤ 500;
 * qc_recommendation REWORK / REMAKE required (GBR-QC-09, the Lab Leader decides); photos optional (GBR-QC-08).
 */
export function QcReportForm(props: QcReportFormProps) {
  const { stages, suggestResponsible, initial, arCoated, fixedEye, requireResponsible = false, allowPhotos, submitLabel, isPending, error, failureCount, onSubmit, onCancel } = props
  const { t } = useTranslation('quality')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const codes = useDefectCodes()
  const employees = useProductionEmployees()
  const [codeId, setCodeId] = useState<number | null>(initial.defectCodeId ?? null)
  const [pickedEye, setEye] = useState<DefectEye | null>(initial.eye ?? null)
  const eye = fixedEye ?? pickedEye
  const [originStageId, setOriginStageId] = useState<number | null>(initial.originStageId ?? null)
  const [responsibleId, setResponsibleId] = useState<number | null>(initial.responsibleEmployeeId ?? null)
  const [description, setDescription] = useState(initial.description ?? '')
  const defaultRec = initial.qcRecommendation && !(arCoated && initial.qcRecommendation === DISPOSITION.REWORK)
    ? initial.qcRecommendation
    : (arCoated ? DISPOSITION.REMAKE : DISPOSITION.REWORK)
  const [recommendation, setRecommendation] = useState<DispositionCode | null>(defaultRec)
  const [photos, setPhotos] = useState<File[]>([])
  const photoInput = useRef<HTMLInputElement>(null)
  const thumbnails = useFileThumbnails(photos)
  const [photoError, setPhotoError] = useState<string | null>(null)
  const [submitted, setSubmitted] = useState(false)

  const rec = recommendation ?? defaultRec
  const errors = {
    code: codeId === null ? 'defect.validation.codeRequired' : null,
    eye: eye === null ? 'defect.validation.eyeRequired' : null,
    origin: originStageId === null ? 'qc.validation.originRequired' : null,
    responsible: requireResponsible && responsibleId === null ? 'qc.validation.responsibleRequired' : null,
    description: description.length > DESCRIPTION_MAX_LENGTH ? 'defect.validation.descriptionTooLong' : null,
    recommendation: rec === null || (arCoated && rec === DISPOSITION.REWORK) ? 'qc.validation.recommendationRequired' : null,
  }
  const codeLabel = codes.data?.find(code => code.id === codeId)?.code ?? ''
  const show = (key: keyof typeof errors) => submitted && errors[key]
    ? t(errors[key], { max: DESCRIPTION_MAX_LENGTH, code: codeLabel }) : null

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
    if (Object.values(errors).some(Boolean) || codeId === null || eye === null || originStageId === null || rec === null) return
    onSubmit({
      defectCodeId: codeId, eye, originStageId, responsibleEmployeeId: responsibleId, description: description.trim(), qcRecommendation: rec,
    }, photos)
  }

  const employeeOptions = (employees.data ?? []).map(employee => ({
    id: String(employee.id),
    label: `${employee.code} - ${employee.name}`,
  }))

  const loadError = codes.error
  return <form onSubmit={submit} noValidate className="grid gap-5">
    {loadError && <FeedbackNotice status="danger" message={errorMessage(loadError)} eventKey={codes.errorUpdatedAt} />}
    {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={failureCount} />}
    <Picker id="qc-code" label={t('defect.code')} required value={codeId} error={show('code')} disabled={isPending}
      options={(codes.data ?? []).map(code => ({
        id: code.id,
        label: `${t(`defectGroups.${code.defectGroupCode}`, { defaultValue: code.defectGroupCode })} · ${code.code} - ${t(`defectCodes.${code.code}`, { defaultValue: code.name })}`,
      }))} onChange={setCodeId} />
    <div className="grid gap-5 sm:grid-cols-2">
      <Picker id="qc-eye" label={t('defect.eye')} required value={eye} error={show('eye')} disabled={isPending || !!fixedEye}
        options={EYES.map(value => ({ id: value, label: t(`defect.eyes.${value}`) }))} onChange={setEye} />
      <Picker id="qc-origin" label={t('defect.originStage')} required value={originStageId} error={show('origin')} disabled={isPending}
        options={stages.map(stage => ({ id: stage.id, label: stage.name }))} onChange={changeOrigin} />
    </div>
    <div className="grid gap-1.5">
      <ComboBox id="qc-responsible" className="w-full" aria-label={t('defect.responsible')} isDisabled={isPending} menuTrigger="focus"
        selectedKey={responsibleId !== null ? String(responsibleId) : null}
        onSelectionChange={next => setResponsibleId(next == null ? null : Number(next))}
        onInputChange={text => { if (!text.trim()) setResponsibleId(null) }}>
        <Label id="qc-responsible-label">
          {t('defect.responsible')}
          {requireResponsible && <span aria-hidden="true" className="ml-1 text-destructive">*</span>}
        </Label>
        <ComboBox.InputGroup>
          <Input placeholder={t('defect.choose')} />
          <ComboBox.Trigger />
        </ComboBox.InputGroup>
        <ComboBox.Popover>
          <ListBox aria-labelledby="qc-responsible-label">
            {employeeOptions.map(employee => (
              <ListBox.Item key={employee.id} id={employee.id} textValue={employee.label}>
                <Label>{employee.label}</Label>
                <ListBox.ItemIndicator />
              </ListBox.Item>
            ))}
          </ListBox>
        </ComboBox.Popover>
      </ComboBox>
      {show('responsible') && <p role="alert" className="text-sm text-destructive">{show('responsible')}</p>}
      {employees.error && <p role="alert" className="text-xs text-destructive">{errorMessage(employees.error)}</p>}
      <p className="text-xs text-muted-foreground">{t('qc.suggestHint')}</p>
    </div>

    <TextField className="w-full gap-2" isInvalid={!!show('description')} isDisabled={isPending} validationBehavior="aria" value={description} onChange={setDescription}>
      <Label className="text-sm font-medium">{t('defect.details')}</Label>
      <TextArea rows={3} maxLength={DESCRIPTION_MAX_LENGTH} />
      {show('description') && <p role="alert" className="text-sm text-destructive">{show('description')}</p>}
    </TextField>

    <fieldset className="grid gap-2">
      <legend className="mb-2 text-sm font-medium">{t('qc.recommendation')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></legend>
      {RECOMMENDATIONS.map(code => {
        const blocked = code === DISPOSITION.REWORK && arCoated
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
      <input ref={photoInput} type="file" className="sr-only" accept={PHOTO_TYPES.join(',')} multiple disabled={isPending || photos.length >= PHOTO_MAX_COUNT}
        aria-label={t('defect.addPhotos')} onChange={event => { addPhotos(event.target.files); event.target.value = '' }} />
      <FileThumbnails items={thumbnails} onRemove={index => setPhotos(current => current.filter((_, at) => at !== index))} removeLabel={name => t('defect.removePhoto', { name })}
        addLabel={t('defect.addPhotos')} onAdd={() => photoInput.current?.click()} canAdd={photos.length < PHOTO_MAX_COUNT} disabled={isPending} />
      <span className="text-xs text-muted-foreground">{t('defect.photoHint', { count: PHOTO_MAX_COUNT, max: PHOTO_MAX_MB })}</span>
      {photoError && <p role="alert" className="text-sm text-destructive">{photoError}</p>}
    </div>}

    <p className="text-sm text-muted-foreground">{t('qc.lockNotice')}</p>
    <div className="dialog-actions flex justify-end gap-3">
      <Button variant="outline" onPress={onCancel} isDisabled={isPending}>{tc('cancel')}</Button>
      <Button type="submit" variant="danger" isPending={isPending}>{submitLabel}</Button>
    </div>
  </form>
}
