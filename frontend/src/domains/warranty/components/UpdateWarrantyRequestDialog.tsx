import { Button, Checkbox, FieldError, Label, TextArea, TextField } from '@heroui/react'
import { useQuery } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { SelectField } from '@/components/common/FormFields'
import { QUERY_KEYS } from '@/constants/queryKeys'
import { orderApi } from '@/domains/order/api/orderApi'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { isConflictError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import type { EyeSide } from '@/types/production'
import type { DefectGroupCode, WarrantyRequestDetail } from '@/types/warranty'
import { DEFECT_GROUP_CODES, DESCRIPTION_MAX, editableFields, isDefectGroupCode, type WarrantyEditor } from '../constants/warrantyPolicy'
import { useUpdateWarrantyRequest } from '../hooks/useWarrantyRequests'
import { ChoiceCards } from './ChoiceCards'
import { MediaUploadField, type NewMedia } from './MediaUploadField'

const EYES: EyeSide[] = ['R', 'L']

/**
 * "Update Request Information" (BE develop 3447217). Requester (Sales / Dealer / Branch, UC-SL-18): Submitted → item, eyes,
 * defect group, description, photos; Awaiting QC → note + photos. CS (UC-CS-06): only a note appended to the description.
 */
export function UpdateWarrantyRequestDialog({ request, editor, open, onClose }: {
  request: WarrantyRequestDetail
  editor: WarrantyEditor
  open: boolean
  onClose: () => void
}) {
  const { t } = useTranslation('warranty')
  return (
    <AppModal size="lg" open={open} onClose={onClose} title={editor === 'CS' ? t('actions.addCsNote') : t('update.title')}>
      {open && <UpdateForm request={request} editor={editor} onClose={onClose} />}
    </AppModal>
  )
}

/** Items of the order the request may move to (requester, Submitted): same order detail the requester already opens. */
function useOrderItems(orderId: number, enabled: boolean) {
  const order = useQuery({ queryKey: QUERY_KEYS.orders.detail(orderId), queryFn: () => orderApi.getOrder(orderId), enabled: enabled && orderId > 0 })
  return (order.data?.items ?? []).map((item, index) => ({
    itemId: item.id,
    itemLabel: `${index + 1}. ${item.lensName}`,
    eyes: (item.eyes ?? []).filter(eye => eye.quantity > 0).map(eye => eye.side as EyeSide),
  }))
}

function UpdateForm({ request, editor, onClose }: { request: WarrantyRequestDetail; editor: WarrantyEditor; onClose: () => void }) {
  const { t } = useTranslation('warranty')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const update = useUpdateWarrantyRequest()
  const fields = editableFields(request, editor)
  const items = useOrderItems(request.orderId, fields.item)
  const [itemId, setItemId] = useState(request.itemId)
  const covered =
    fields.item && items.length
      ? (items.find(item => item.itemId === itemId)?.eyes ?? [])
      : request.prescription.filter(eye => eye.quantity > 0).map(eye => eye.eye)
  const [eyes, setEyes] = useState<EyeSide[]>(request.defectEyes)
  // A request filed before DB V11 may hold the old free-text group: the editor picks a G1–G8 group, the old text is a hint.
  const legacyGroup = isDefectGroupCode(request.defectGroup) ? null : request.defectGroup || null
  const [group, setGroup] = useState<DefectGroupCode | ''>(legacyGroup ? '' : request.defectGroup)
  const [description, setDescription] = useState(request.description)
  const [note, setNote] = useState('')
  const [added, setAdded] = useState<NewMedia[]>([])
  const [submitted, setSubmitted] = useState(false)
  const selectedEyes = eyes.filter(eye => covered.includes(eye))
  const errors = {
    eyes: fields.eyes && !selectedEyes.length ? t('update.eyesRequired') : null,
    group: fields.group && !group ? t('validation.fieldRequired', { field: t('summary.defectGroup') }) : null,
    description: fields.description && !description.trim() ? t('validation.fieldRequired', { field: t('summary.description') }) : null,
    // The BE refuses a save that leaves the request without any photo or video.
    media: fields.addMedia && request.media.length + added.length === 0 ? t('validation.fieldRequired', { field: t('summary.media') }) : null,
    supplement: fields.appendNote && !note.trim() && !added.length
      ? t(fields.addMedia ? 'update.supplementRequired' : 'validation.fieldRequired', { field: t('update.appendNote') }) : null,
  }
  const show = (key: keyof typeof errors) => (submitted ? errors[key] : null)

  const submit = (event: FormEvent) => {
    event.preventDefault()
    setSubmitted(true)
    if (Object.values(errors).some(Boolean)) return
    update.mutate(
      {
        requestId: request.id,
        version: request.version,
        ...(fields.item && itemId !== request.itemId && { itemId }),
        ...(fields.eyes && { defectEyes: selectedEyes }),
        ...(fields.group && group && { defectGroup: group }),
        ...(fields.description && { description: description.trim() }),
        ...(fields.appendNote && note.trim() && { appendNote: note.trim() }),
        ...(fields.addMedia && added.length && { addMedia: added.map(({ type, url }) => ({ type, url })) }),
      },
      {
        onSuccess: () => {
          showFeedback({ key: `warranty-updated-${request.id}-${Date.now()}`, status: 'success', message: t('saved') })
          onClose()
        },
        /** MSG-CS-03: the request changed meanwhile; the hooks refresh it. */
        onError: error => {
          if (isConflictError(error)) showFeedback({ key: `warranty-conflict-${Date.now()}`, status: 'danger', message: errorMessage(error) })
        },
      },
    )
  }

  const hint = editor === 'CS' ? t('update.hintCsNote') : fields.item ? t('update.hintSubmitted') : t('update.hintAwaitingQc')

  return (
    <form onSubmit={submit} noValidate className="grid gap-5">
      <p className="text-sm text-muted-foreground">{hint}</p>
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
            hint: item.eyes.map(eye => t(`eyes.${eye}`)).join(' + '),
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
            <Label className="text-sm font-medium">
              {t(editor === 'CS' ? 'update.csNote' : 'update.appendNote')}
              {!fields.addMedia && (
                <span aria-hidden="true" className="ml-1 text-destructive">
                  *
                </span>
              )}
            </Label>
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
          {/* Saved evidence is shown without a remove button; only files added in this form can be taken out again. */}
          {request.media.length > 0 && (
            <ul className="flex flex-wrap gap-2">
              {request.media.map(item => (
                <li key={item.id} className="size-16 overflow-hidden rounded-md border border-border bg-background">
                  {item.type === 'IMAGE' ? (
                    <img src={item.url} alt="" className="size-full object-cover" />
                  ) : (
                    <span className="flex size-full items-center justify-center text-xs">VIDEO</span>
                  )}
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
