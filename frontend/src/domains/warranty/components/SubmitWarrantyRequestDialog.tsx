import { Alert, Button, Checkbox } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { SelectField, TextInput } from '@/components/common/FormFields'
import { warrantyEndDate } from '@/constants/warrantyRules'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import type { RxOrderResponse } from '@/types/order'
import type { EyeSide } from '@/types/production'
import type { DefectGroupCode } from '@/types/warranty'
import { formatDate } from '@/utils/format'
import { DEFECT_GROUP_CODES, DESCRIPTION_MAX, isWarrantyExpired } from '../constants/warrantyPolicy'
import { useCreateWarrantyRequest } from '../hooks/useWarrantyRequests'
import { MediaUploadField, type NewMedia } from './MediaUploadField'

type Step = 'form' | 'confirm' | 'discard'

/**
 * Submit warranty request (UC-SL-11) from the order detail of a Success Delivery order. Read only: order code, dealer,
 * branch, delivered date, warranty valid until (ended → warning MSG-SL-46, not blocking). Order item, affected eye (R, L or
 * both, only the eyes the item has), defect group, description ≤ 255, photos / videos (at least one), old lens: will be
 * sent back or not sent (GBR-SL-34). Confirmation MSG-SL-44 → MSG-SL-45. Already open → MSG-SL-47; order no longer
 * delivered → MSG-SL-51; failure → MSG-SL-50; cancel with data → MSG-SL-49.
 */
export function SubmitWarrantyRequestDialog({ order, deliveredAt, onClose }: { order: RxOrderResponse; deliveredAt: string | null; onClose: () => void }) {
  const { t } = useTranslation('warranty'); const { t: tc } = useTranslation()
  const create = useCreateWarrantyRequest()
  const [itemId, setItemId] = useState(order.items.length === 1 ? String(order.items[0].id) : '')
  const [eyes, setEyes] = useState<EyeSide[]>([])
  const [group, setGroup] = useState<DefectGroupCode | ''>('')
  const [description, setDescription] = useState('')
  const [media, setMedia] = useState<NewMedia[]>([])
  const [oldLens, setOldLens] = useState<'' | 'RETURN' | 'KEEP'>('')
  const [showErrors, setShowErrors] = useState(false)
  const [step, setStep] = useState<Step>('form')
  const [banner, setBanner] = useState<string | null>(null)
  const item = order.items.find(row => String(row.id) === itemId)
  const itemEyes = (item?.eyes ?? []).filter(eye => eye.quantity > 0).map(eye => eye.side)
  const validUntil = deliveredAt ? warrantyEndDate(deliveredAt) : null
  const required = (field: string) => tc('validation.required', { field })

  const errors = {
    item: !itemId ? required(t('requester.item')) : null,
    eyes: !eyes.length ? required(t('requester.eyes')) : null,
    group: !group ? required(t('summary.defectGroup')) : null,
    description: !description.trim() ? required(t('requester.description')) : null,
    media: !media.length ? required(t('requester.media')) : null,
    oldLens: !oldLens ? required(t('requester.oldLens')) : null,
  }
  const valid = !Object.values(errors).some(Boolean)
  const dirty = (order.items.length > 1 && !!itemId) || eyes.length > 0 || !!group.trim() || !!description.trim() || media.length > 0 || !!oldLens
  const close = () => { if (dirty && step === 'form') setStep('discard'); else onClose() }
  const toggle = (eye: EyeSide, on: boolean) => setEyes(on ? [...eyes.filter(value => value !== eye), eye].sort() : eyes.filter(value => value !== eye))
  const save = () => create.mutate({
    orderId: order.id, itemId: Number(itemId), eyes, defectGroup: group as DefectGroupCode, description: description.trim(), oldLensReturn: oldLens === 'RETURN',
    media: media.map(file => ({ type: file.type, url: file.url })),
  }, {
    onSuccess: row => { showFeedback({ key: `warranty-request:${row.id}`, status: 'success', message: t('requester.submitted', { code: row.requestCode }) }); onClose() },
    onError: error => {
      setStep('form')
      const code = error instanceof ApiError ? error.code : ''
      setBanner(code === 'WARRANTY_REQUEST_OPEN' ? t('requester.alreadyOpen', { code: (error as ApiError).message })
        : code === 'ORDER_NOT_DELIVERED' ? t('requester.notDelivered') : code === 'FORBIDDEN' ? tc('errors.FORBIDDEN') : t('requester.saveError'))
    },
  })

  const title = step === 'confirm' ? t('requester.confirmTitle') : step === 'discard' ? t('requester.discardTitle') : t('requester.formTitle')
  return <AppModal open onClose={() => { if (!create.isPending) close() }} title={title} size="lg">
    {step === 'form' && <>
      {banner && <div className="mb-4"><Alert status="danger"><Alert.Indicator /><Alert.Content><Alert.Description>{banner}</Alert.Description></Alert.Content></Alert></div>}
      <DescriptionList columns={4} className="mb-5">
        <DescriptionItem label={t('requester.order')}><span className="tabular-nums">{order.orderCode}</span></DescriptionItem>
        <DescriptionItem label={t('requester.dealer')}>{order.dealerName}{order.branchName && <span className="block text-muted-foreground">{order.branchName}</span>}</DescriptionItem>
        <DescriptionItem label={t('requester.delivered')}><span className="tabular-nums">{formatDate(deliveredAt)}</span></DescriptionItem>
        <DescriptionItem label={t('requester.validUntilLabel')}><span className="tabular-nums">{formatDate(validUntil)}</span></DescriptionItem>
      </DescriptionList>
      {validUntil && isWarrantyExpired(validUntil) && <div className="mb-4"><Alert status="warning"><Alert.Indicator /><Alert.Content>
        <Alert.Description>{t('requester.expired', { date: formatDate(validUntil) })}</Alert.Description></Alert.Content></Alert></div>}
      <div className="grid gap-4 sm:grid-cols-2">
        <SelectField label={t('requester.item')} value={itemId} isRequired placeholder={t('requester.choose')} error={showErrors ? errors.item : null}
          options={order.items.map((row, index) => ({ id: String(row.id), label: `${index + 1}. ${row.lensName}` }))} onChange={value => { setItemId(value); setEyes([]) }} />
        <fieldset className="grid content-start gap-1.5">
          <legend className="mb-1.5 text-sm font-medium">{t('requester.eyes')} <span className="text-danger">*</span></legend>
          <div className="flex flex-wrap gap-5">{(['R', 'L'] as const).map(eye => <Checkbox key={eye} isSelected={eyes.includes(eye)} isDisabled={!itemEyes.includes(eye)}
            onChange={on => toggle(eye, on)}>
            <Checkbox.Content><Checkbox.Control><Checkbox.Indicator /></Checkbox.Control><span className="text-sm">{t(`requester.eye.${eye}`)}</span></Checkbox.Content></Checkbox>)}</div>
          {showErrors && errors.eyes && <p className="text-xs text-danger" role="alert">{errors.eyes}</p>}
        </fieldset>
        <SelectField label={t('summary.defectGroup')} value={group} isRequired placeholder={t('requester.choose')} error={showErrors ? errors.group : null}
          options={DEFECT_GROUP_CODES.map(code => ({ id: code, label: t(`defectGroups.${code}`) }))} onChange={value => setGroup(value as DefectGroupCode)} />
        <SelectField label={t('requester.oldLens')} value={oldLens} isRequired placeholder={t('requester.choose')} error={showErrors ? errors.oldLens : null}
          options={[{ id: 'RETURN', label: t('requester.oldLensReturn') }, { id: 'KEEP', label: t('requester.oldLensKeep') }]} onChange={value => setOldLens(value as '' | 'RETURN' | 'KEEP')} />
        <TextInput className="sm:col-span-2" label={t('requester.description')} value={description} isRequired multiline maxLength={DESCRIPTION_MAX}
          error={errors.description} forceError={showErrors} onChange={setDescription} />
      </div>
      <div className="mt-4 grid gap-1.5">
        <span className="text-sm font-medium">{t('requester.media')} <span className="text-danger">*</span></span>
        <MediaUploadField value={media} onChange={setMedia} />
        {showErrors && errors.media && <p className="text-xs text-danger" role="alert">{errors.media}</p>}
      </div>
      <div className="mt-6 flex justify-end gap-3">
        <Button variant="outline" onPress={close}>{t('requester.cancelForm')}</Button>
        <Button variant="primary" onPress={() => { setShowErrors(true); if (valid) setStep('confirm') }}>{t('requester.submit')}</Button>
      </div>
    </>}
    {step === 'confirm' && <>
      <p className="text-sm leading-relaxed">{t('requester.confirm', { code: order.orderCode, eye: eyes.map(eye => t(`requester.eye.${eye}`)).join(' + ') })}</p>
      <div className="mt-6 flex justify-end gap-3">
        <Button variant="outline" isDisabled={create.isPending} onPress={() => setStep('form')}>{t('requester.back')}</Button>
        <Button variant="primary" isPending={create.isPending} onPress={save}>{t('requester.submit')}</Button>
      </div>
    </>}
    {step === 'discard' && <>
      <p className="text-sm leading-relaxed">{t('requester.discard')}</p>
      <div className="mt-6 flex justify-end gap-3">
        <Button variant="outline" onPress={() => setStep('form')}>{t('requester.keepEditing')}</Button>
        <Button variant="danger" onPress={onClose}>{t('requester.discardConfirm')}</Button>
      </div>
    </>}
  </AppModal>
}
