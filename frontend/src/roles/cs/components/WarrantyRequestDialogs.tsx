import { Button, Checkbox, FieldError, Label, TextArea, TextField } from '@heroui/react'
import { X } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { isConflictError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import type { EyeSide } from '@/types/production'
import type { DefectGroupCode, OldLensStep, WarrantyRequestDetail } from '@/types/warranty'
import { SelectField } from '@/components/common/FormFields'
import { ChoiceCards } from '@/domains/warranty/components/ChoiceCards'
import { MediaUploadField, type NewMedia } from '@/domains/warranty/components/MediaUploadField'
import {
  DEFECT_GROUP_CODES,
  DESCRIPTION_MAX,
  editableFields,
  isDefectGroupCode,
  oldLensNextStatuses,
} from '@/domains/warranty/constants/warrantyPolicy'
import { useUpdateOldLens, useUpdateWarrantyRequest } from '@/domains/warranty/hooks/useWarrantyRequests'
import { useWarrantyTicket } from '@/domains/warranty/hooks/useWarrantyTickets'

const EYES: EyeSide[] = ['R', 'L']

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

/** UC-CS-06 "Update Request Information": what may change depends on the reception and processing status. */
export function UpdateRequestDialog({ request, open, onClose }: { request: WarrantyRequestDetail; open: boolean; onClose: () => void }) {
  const { t } = useTranslation('warranty')
  return (
    <AppModal size="lg" open={open} onClose={onClose} title={t('update.title')}>
      {open && <UpdateForm request={request} onClose={onClose} />}
    </AppModal>
  )
}

function UpdateForm({ request, onClose }: { request: WarrantyRequestDetail; onClose: () => void }) {
  const { t } = useTranslation('warranty')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const feedback = useSaved()
  const update = useUpdateWarrantyRequest()
  const fields = editableFields(request)
  const ticket = useWarrantyTicket(request.ticketId)
  const items = ticket.data?.items ?? []
  const [itemId, setItemId] = useState(request.itemId)
  const covered =
    fields.item && items.length
      ? (items.find(item => item.itemId === itemId)?.eyes ?? [])
      : request.prescription.filter(eye => eye.quantity > 0).map(eye => eye.eye)
  const [eyes, setEyes] = useState<EyeSide[]>(request.defectEyes)
  // A request filed before DB V11 may hold the old free-text group: CS picks a G1–G8 group, the old text is shown as a hint.
  const legacyGroup = isDefectGroupCode(request.defectGroup) ? null : request.defectGroup || null
  const [group, setGroup] = useState<DefectGroupCode | ''>(legacyGroup ? '' : request.defectGroup)
  const [description, setDescription] = useState(request.description)
  const [note, setNote] = useState('')
  const [removed, setRemoved] = useState<number[]>([])
  const [added, setAdded] = useState<NewMedia[]>([])
  const [submitted, setSubmitted] = useState(false)
  const kept = request.media.filter(item => !removed.includes(item.id))
  const selectedEyes = eyes.filter(eye => covered.includes(eye))
  const errors = {
    eyes: fields.eyes && !selectedEyes.length ? t('update.eyesRequired') : null,
    group: fields.group && !group ? t('validation.fieldRequired', { field: t('summary.defectGroup') }) : null,
    description: fields.description && !description.trim() ? t('validation.fieldRequired', { field: t('summary.description') }) : null,
    media: fields.removeMedia && kept.length + added.length === 0 ? t('validation.fieldRequired', { field: t('summary.media') }) : null,
    supplement: fields.appendNote && !note.trim() && !added.length ? t('update.supplementRequired') : null,
  }
  const show = (key: keyof typeof errors) => (submitted ? errors[key] : null)

  const submit = (event: FormEvent) => {
    event.preventDefault()
    setSubmitted(true)
    if (Object.values(errors).some(Boolean)) return
    update.mutate(
      {
        requestId: request.id,
        ...(fields.item && itemId !== request.itemId && { itemId }),
        ...(fields.eyes && { defectEyes: selectedEyes }),
        ...(fields.group && group && { defectGroup: group }),
        ...(fields.description && { description: description.trim() }),
        ...(fields.appendNote && note.trim() && { appendNote: note.trim() }),
        ...(fields.removeMedia && removed.length && { removeMediaIds: removed }),
        ...(fields.addMedia && added.length && { addMedia: added.map(({ type, url }) => ({ type, url })) }),
      },
      {
        onSuccess: () => {
          feedback.saved(`warranty-updated-${request.id}`)
          onClose()
        },
        onError: feedback.onError,
      },
    )
  }

  return (
    <form onSubmit={submit} noValidate className="grid gap-5">
      <p className="text-sm text-muted-foreground">{fields.item ? t('update.hintSubmitted') : t('update.hintAwaitingQc')}</p>
      {update.error && !isConflictError(update.error) && (
        <FeedbackNotice status="danger" message={errorMessage(update.error)} eventKey={update.failureCount} />
      )}
      {fields.item && items.length > 1 && (
        <ChoiceCards<string>
          legend={t('update.item')}
          required
          value={String(itemId)}
          disabled={update.isPending}
          onChange={value => setItemId(Number(value))}
          choices={items.map(item => ({
            value: String(item.itemId),
            label: item.itemLabel,
            hint: [item.eyes.map(eye => t(`eyes.${eye}`)).join(' + '), item.jobNumber].filter(Boolean).join(' · '),
          }))}
        />
      )}
      {fields.eyes && (
        <fieldset className="grid gap-2">
          <legend className="mb-2 text-sm font-medium">
            {t('summary.defectEyes')}
            <span aria-hidden="true" className="ml-1 text-destructive">
              *
            </span>
          </legend>
          <div className="flex gap-6">
            {EYES.map(eye => (
              <Checkbox
                key={eye}
                isSelected={selectedEyes.includes(eye)}
                isDisabled={!covered.includes(eye) || update.isPending}
                onChange={selected => setEyes(current => (selected ? [...current, eye] : current.filter(item => item !== eye)))}
              >
                <Checkbox.Content>
                  <Checkbox.Control>
                    <Checkbox.Indicator />
                  </Checkbox.Control>
                  <span className="text-sm">{t(`eyes.${eye}`)}</span>
                </Checkbox.Content>
              </Checkbox>
            ))}
          </div>
          {show('eyes') && (
            <p role="alert" className="text-sm text-destructive">
              {show('eyes')}
            </p>
          )}
        </fieldset>
      )}
      {fields.group && (
        <SelectField
          label={t('summary.defectGroup')}
          value={group}
          isRequired
          isDisabled={update.isPending}
          error={show('group') || null}
          options={DEFECT_GROUP_CODES.map(code => ({ id: code, label: t(`defectGroups.${code}`) }))}
          onChange={value => setGroup(value as DefectGroupCode)}
        />
      )}
      {fields.group && legacyGroup && (
        <p className="-mt-3 text-xs text-muted-foreground">{t('update.legacyGroup', { text: legacyGroup })}</p>
      )}
      {fields.description && (
        <TextField
          className="w-full gap-2"
          isInvalid={!!show('description')}
          isDisabled={update.isPending}
          validationBehavior="aria"
          value={description}
          onChange={setDescription}
        >
          <Label className="text-sm font-medium">
            {t('summary.description')}
            <span aria-hidden="true" className="ml-1 text-destructive">
              *
            </span>
          </Label>
          <TextArea rows={3} maxLength={DESCRIPTION_MAX} />
          <div className="flex items-start justify-between gap-3">
            <span className="min-w-0">{show('description') && <FieldError>{show('description')}</FieldError>}</span>
            <span className="shrink-0 text-xs tabular-nums text-muted-foreground" aria-live="polite">
              {description.length}/{DESCRIPTION_MAX}
            </span>
          </div>
        </TextField>
      )}
      {fields.appendNote && (
        <>
          <div className="grid gap-1 text-sm">
            <p className="text-xs text-muted-foreground">{t('summary.description')}</p>
            <p className="whitespace-pre-line">{request.description}</p>
          </div>
          <TextField
            className="w-full gap-2"
            isInvalid={!!show('supplement')}
            isDisabled={update.isPending}
            validationBehavior="aria"
            value={note}
            onChange={setNote}
          >
            <Label className="text-sm font-medium">{t('update.appendNote')}</Label>
            <TextArea rows={3} maxLength={DESCRIPTION_MAX} />
            <div className="flex items-start justify-between gap-3">
              <span className="min-w-0">{show('supplement') && <FieldError>{show('supplement')}</FieldError>}</span>
              <span className="shrink-0 text-xs tabular-nums text-muted-foreground" aria-live="polite">
                {note.length}/{DESCRIPTION_MAX}
              </span>
            </div>
          </TextField>
        </>
      )}
      {fields.addMedia && (
        <div className="grid gap-2">
          <p className="text-sm font-medium">{t('summary.media')}</p>
          {fields.removeMedia && kept.length > 0 && (
            <ul className="flex flex-wrap gap-2">
              {kept.map(item => (
                <li key={item.id} className="relative size-16 overflow-hidden rounded-md border border-border bg-background">
                  {item.type === 'IMAGE' ? (
                    <img src={item.url} alt="" className="size-full object-cover" />
                  ) : (
                    <span className="flex size-full items-center justify-center text-xs">VIDEO</span>
                  )}
                  <button
                    type="button"
                    onClick={() => setRemoved(current => [...current, item.id])}
                    disabled={update.isPending}
                    aria-label={t('update.removeMedia', { name: item.id })}
                    className="absolute end-0.5 top-0.5 rounded-full bg-overlay p-0.5"
                  >
                    <X size={12} aria-hidden="true" />
                  </button>
                </li>
              ))}
            </ul>
          )}
          <MediaUploadField value={added} onChange={setAdded} disabled={update.isPending} />
          {show('media') && (
            <p role="alert" className="text-sm text-destructive">
              {show('media')}
            </p>
          )}
        </div>
      )}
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
