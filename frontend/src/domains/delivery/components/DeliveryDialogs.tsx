import { Alert, Button } from '@heroui/react'
import { Paperclip, X } from 'lucide-react'
import { useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import type { TFunction } from 'i18next'
import { AppModal } from '@/components/common/AppModal'
import { DateInput } from '@/components/common/DateInput'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { CheckList, SelectField, TextInput } from '@/components/common/FormFields'
import { factoryToday } from '@/constants/dateRules'
import { CARRIER_MAX, CS_REASON_MAX, DELIVERY_PROOF_MAX_BYTES, DELIVERY_PROOF_MAX_FILES, DELIVERY_PROOF_TYPES, TRACKING_CODE_MAX } from '@/constants/orderRules'
import { apiErrorField, useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { notify } from '@/services/feedbackStore'
import type { OrderDeliveryResponse, RxOrderResponse } from '@/types/order'
import { formatDateTime } from '@/utils/format'
import { useCreateDelivery, useRecordDeliveryResult } from '../hooks/useDeliveries'

const pairLabel = (order: RxOrderResponse, itemId: number, t: TFunction<'orders'>) => {
  const index = order.items.findIndex(item => item.id === itemId)
  // One pair per order (user 19/11): the lens name names it; the pair number only when an older order has several.
  return order.items.length > 1 ? `${t('form.item.title', { n: index + 1 })}: ${order.items[index]?.lensName ?? itemId}` : order.items[index]?.lensName ?? String(itemId)
}

/**
 * Record On Delivering (UC-CS-08, SRS 23/11): the pairs not sent yet or failed (all ticked by default; a pair is never split,
 * DR-13), sent by a shipper (express delivery or bus) with its name and waybill number if any. The order becomes On delivering.
 * A line with one pair left is a checkbox; a line with several pairs left also has the number sent now (1..remaining, default all).
 */
export function DispatchDialog({ order, onClose }: { order: RxOrderResponse; onClose: () => void }) {
  const { t } = useTranslation('orders'); const { t: tc } = useTranslation(); const errorMessage = useApiErrorMessage()
  const create = useCreateDelivery(order.id)
  const readyItems = (order.itemProgress ?? []).filter(item => item.readyToSend)
  const ready = readyItems.map(item => String(item.itemId))
  const remaining = Object.fromEntries(readyItems.map(item => [String(item.itemId), item.remainingPairs ?? 1]))
  const [itemIds, setItemIds] = useState(ready)
  const [pairCounts, setPairCounts] = useState<Record<string, string>>(() => Object.fromEntries(ready.map(id => [id, String(remaining[id])])))
  const pairCount = (id: string) => remaining[id] > 1 ? Number(pairCounts[id]) : 1
  const invalidPairs = itemIds.filter(id => { const value = pairCount(id); return !Number.isInteger(value) || value < 1 || value > remaining[id] })
  const [carrier, setCarrier] = useState('')
  const [tracking, setTracking] = useState('')
  const [showErrors, setShowErrors] = useState(false)
  const [server, setServer] = useState<{ field?: string; message: string } | null>(null)
  const errors = {
    itemIds: !itemIds.length ? t('cs.dispatch.pairRequired') : null,
    pairCounts: invalidPairs.length ? t('cs.dispatch.pairCountRange', { max: 1 }) : null,
  }
  const save = () => {
    setShowErrors(true)
    if (Object.values(errors).some(Boolean)) return
    create.mutate({ items: itemIds.map(id => ({ orderItemId: Number(id), pairQty: pairCount(id) })), method: 'SHIPPER', carrier: carrier.trim() || null, trackingCode: tracking.trim() || null, salesEmployeeId: null }, {
      onSuccess: () => { notify('success', t('cs.saved')); onClose() },
      onError: error => setServer({ field: apiErrorField(error), message: errorMessage(error) }),
    })
  }
  return <AppModal open size="lg" form dirty={!!carrier || !!tracking || itemIds.length !== ready.length} busy={create.isPending} onClose={onClose} title={t('cs.dispatch.title', { code: order.orderCode })}
    footer={<><Button variant="outline" isDisabled={create.isPending} onPress={onClose}>{tc('cancel')}</Button><Button variant="primary" isPending={create.isPending} onPress={save}>{t('cs.save')}</Button></>}>
    <div className="grid gap-4">
      {server && <Alert status="danger"><Alert.Indicator /><Alert.Content><Alert.Description>{server.message}</Alert.Description></Alert.Content></Alert>}
      <CheckList label={t('cs.dispatch.pairs')} columns={1} value={itemIds} onChange={setItemIds} error={showErrors ? errors.itemIds : null}
        options={ready.map(id => ({ id, label: remaining[id] > 1
          ? `${pairLabel(order, Number(id), t)} (${t('cs.dispatch.pairsLeft', { count: remaining[id] })})` : pairLabel(order, Number(id), t) }))} />
      {itemIds.filter(id => remaining[id] > 1).map(id => <TextInput key={id} label={t('cs.dispatch.pairCount', { pair: pairLabel(order, Number(id), t) })}
        isRequired inputMode="numeric" maxLength={3} value={pairCounts[id] ?? ''} onChange={value => setPairCounts(current => ({ ...current, [id]: value.replace(/\D/g, '') }))}
        forceError={showErrors} error={invalidPairs.includes(id) ? t('cs.dispatch.pairCountRange', { max: remaining[id] }) : null} />)}
      <div className="grid gap-4 sm:grid-cols-2">
        <TextInput label={t('cs.dispatch.carrier')} value={carrier} maxLength={CARRIER_MAX} onChange={setCarrier} />
        <TextInput label={t('cs.dispatch.tracking')} value={tracking} maxLength={TRACKING_CODE_MAX} onChange={setTracking} />
      </div>
      <p className="text-sm text-muted-foreground">{t('cs.dispatch.hint')}</p>
    </div>
  </AppModal>
}

const pad = (value: number) => String(value).padStart(2, '0')
const nowTime = () => { const now = new Date(); return `${pad(now.getHours())}:${pad(now.getMinutes())}` }

/**
 * Record Delivery Result (UC-CS-03) of one delivery without result. Success: proof photo(s) (≥ 1, JPG / PNG / WEBP, DR-14)
 * and the delivered date and time (default now, not later than now). Fail: reason (≤ 255). Every pair delivered → Success
 * delivery and the warranty starts (GBR-CS-01); a failure sets the order Fail delivery.
 */
export function DeliveryResultDialog({ order, delivery, onClose }: { order: RxOrderResponse; delivery: OrderDeliveryResponse; onClose: () => void }) {
  const { t } = useTranslation('orders'); const { t: tc } = useTranslation(); const errorMessage = useApiErrorMessage()
  const record = useRecordDeliveryResult(delivery.id ?? 0)
  const input = useRef<HTMLInputElement>(null)
  const [result, setResult] = useState<'SUCCESS' | 'FAILED'>('SUCCESS')
  const [date, setDate] = useState(factoryToday())
  const [time, setTime] = useState(nowTime)
  // Latest delivered time accepted: when the dialog opened, plus one minute (the server re-checks against now).
  const [openedAt] = useState(() => new Date(Date.now() + 60_000))
  const [files, setFiles] = useState<File[]>([])
  const [fileError, setFileError] = useState<string | null>(null)
  const [reason, setReason] = useState('')
  const [showErrors, setShowErrors] = useState(false)
  const [server, setServer] = useState<string | null>(null)
  const at = date && /^\d{2}:\d{2}$/.test(time) ? new Date(`${date}T${time}:00+07:00`) : null
  const errors = result === 'SUCCESS' ? {
    files: !files.length ? t('cs.result.photoRequired') : null,
    date: !at ? tc('validation.required', { field: t('cs.result.deliveredAt') }) : at > openedAt ? t('cs.result.future') : null,
  } : { reason: !reason.trim() ? tc('validation.required', { field: t('cs.result.failReason') }) : null }
  const addFiles = (picked: FileList | null) => {
    const next = [...files, ...Array.from(picked ?? [])]
    const bad = next.length > DELIVERY_PROOF_MAX_FILES || next.some(file => !DELIVERY_PROOF_TYPES.includes(file.type) || file.size > DELIVERY_PROOF_MAX_BYTES)
    setFileError(bad ? t('cs.result.fileInvalid', { max: DELIVERY_PROOF_MAX_FILES }) : null)
    if (!bad) setFiles(next)
  }
  const save = () => {
    setShowErrors(true)
    if (Object.values(errors).some(Boolean) || fileError) return
    record.mutate(result === 'SUCCESS' ? { kind: 'success', deliveredAt: (at as Date).toISOString(), files } : { kind: 'fail', reason: reason.trim() }, {
      onSuccess: () => { notify('success', t('cs.saved')); onClose() },
      onError: error => setServer(errorMessage(error)),
    })
  }
  return <AppModal open size="lg" form dirty={!!files.length || !!reason} busy={record.isPending} onClose={onClose} title={t('cs.result.title', { code: delivery.deliveryCode })}
    footer={<><Button variant="outline" isDisabled={record.isPending} onPress={onClose}>{tc('cancel')}</Button><Button variant="primary" isPending={record.isPending} onPress={save}>{t('cs.save')}</Button></>}>
    <div className="grid gap-4">
      {server && <Alert status="danger"><Alert.Indicator /><Alert.Content><Alert.Description>{server}</Alert.Description></Alert.Content></Alert>}
      <DescriptionList columns={3}>
        <DescriptionItem label={t('delivery.method')}>{t(`delivery.methods.${delivery.method}`)}{delivery.carrier ? `: ${delivery.carrier}` : delivery.salesName ? `: ${delivery.salesName}` : ''}</DescriptionItem>
        <DescriptionItem label={t('delivery.tracking')}><span className="tabular-nums">{delivery.trackingCode ?? '-'}</span></DescriptionItem>
        <DescriptionItem label={t('cs.dispatch.sentAt')}><span className="tabular-nums">{formatDateTime(delivery.dispatchedAt)}</span></DescriptionItem>
        <DescriptionItem label={t('cs.dispatch.pairs')} wide>{(delivery.itemIds ?? []).map(id => pairLabel(order, id, t)).join(', ') || '-'}</DescriptionItem>
      </DescriptionList>
      <SelectField label={t('cs.result.result')} isRequired value={result} onChange={value => setResult(value as 'SUCCESS' | 'FAILED')}
        options={(['SUCCESS', 'FAILED'] as const).map(id => ({ id, label: t(`delivery.statuses.${id}`) }))} />
      {result === 'SUCCESS' ? <>
        <div className="grid gap-4 sm:grid-cols-2">
          <DateInput label={t('cs.result.deliveredAt')} isRequired value={date} max={factoryToday()} onChange={setDate} isInvalid={showErrors && !!errors.date} errorMessage={showErrors ? errors.date ?? undefined : undefined} />
          <TextInput label={t('cs.result.time')} isRequired value={time} maxLength={5} inputMode="numeric" placeholder="HH:mm" onChange={setTime} />
        </div>
        <div className="grid gap-2">
          <span className="text-sm font-medium">{t('cs.result.photos')} <span className="text-danger">*</span></span>
          <input ref={input} type="file" multiple accept="image/jpeg,image/png,image/webp" className="sr-only" onChange={event => { addFiles(event.target.files); event.target.value = '' }} />
          <div className="flex flex-wrap items-center gap-2">
            {files.map((file, index) => <span key={`${file.name}-${index}`} className="inline-flex items-center gap-1 rounded-md border border-border py-1 pl-2.5 pr-1 text-sm">
              <Paperclip size={13} aria-hidden="true" />{file.name}
              <Button size="sm" variant="ghost" isIconOnly aria-label={t('cs.result.removePhoto', { name: file.name })} onPress={() => setFiles(files.filter((_, i) => i !== index))}><X size={13} /></Button></span>)}
            {files.length < DELIVERY_PROOF_MAX_FILES && <Button size="sm" variant="outline" onPress={() => input.current?.click()}><Paperclip size={14} aria-hidden="true" />{t('cs.result.addPhotos')}</Button>}
          </div>
          {(fileError || (showErrors && errors.files)) && <p className="text-xs text-danger" role="alert">{fileError ?? errors.files}</p>}
        </div>
      </> : <TextInput label={t('cs.result.failReason')} isRequired multiline value={reason} maxLength={CS_REASON_MAX} onChange={setReason} error={errors.reason} forceError={showErrors} />}
    </div>
  </AppModal>
}
