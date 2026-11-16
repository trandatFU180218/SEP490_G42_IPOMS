import { Alert, Button } from '@heroui/react'
import { Paperclip, X } from 'lucide-react'
import { useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { DateInput } from '@/components/common/DateInput'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { TextInput } from '@/components/common/FormFields'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import type { PaymentRequestResponse } from '@/types/finance'
import { formatCurrency, formatDateTime } from '@/utils/format'
import { factoryDate } from '@/constants/dateRules'
import {
  BANK_REFERENCE_MAX, EVIDENCE_FILE_TYPES, EVIDENCE_MAX_BYTES, EVIDENCE_MAX_FILES, PAYMENT_NOTE_MAX,
} from '@/domains/finance/constants/paymentPolicy'
import { useSubmitEvidence } from '@/domains/finance/hooks/usePaymentRequests'
import { vietnamToday } from '@/domains/finance/utils/paymentDates'

type Step = 'form' | 'confirm' | 'discard'

/**
 * Submit payment evidence (UC-SL-10) after the Sales has confirmed with the dealer that the money was transferred.
 * Request, dealer, amount, transfer content read only; a rejected request also shows the last evidence and its rejection
 * reason (flow 2.1). Transfer date (default today, from the request date to today), bank reference (≤ 50, unique for the
 * dealer), note (≤ 255), receipt files JPG / PNG / PDF, 1 to 5, ≤ 5 MB each (GBR-SL-21; MSG-SL-58). Confirmation
 * MSG-SL-42 → MSG-SL-56. Duplicate reference → MSG-CM-16; status changed → MSG-SL-59; other failure → MSG-SL-60.
 * Cancel with data → MSG-SL-57.
 */
export function SubmitEvidenceDialog({ request, onClose }: { request: PaymentRequestResponse; onClose: () => void }) {
  const { t } = useTranslation('finance'); const { t: tc } = useTranslation()
  const submit = useSubmitEvidence(request.id)
  const today = vietnamToday()
  const createdDate = factoryDate(request.createdAt)
  const [transferDate, setTransferDate] = useState(today)
  const [reference, setReference] = useState('')
  const [note, setNote] = useState('')
  const [files, setFiles] = useState<File[]>([])
  const [fileError, setFileError] = useState<string | null>(null)
  const [referenceTaken, setReferenceTaken] = useState(false)
  const [showErrors, setShowErrors] = useState(false)
  const [step, setStep] = useState<Step>('form')
  const [banner, setBanner] = useState<string | null>(null)
  const input = useRef<HTMLInputElement>(null)
  const rejected = request.status === 'REJECTED' ? request.evidences[0] : undefined

  const errors = {
    date: !transferDate ? tc('validation.required', { field: t('evidence.transferDate') })
      : transferDate > today || transferDate < createdDate ? t('evidence.dateRange') : null,
    reference: !reference.trim() ? tc('validation.required', { field: t('evidence.bankReference') })
      : reference.length > BANK_REFERENCE_MAX ? tc('validation.max', { max: BANK_REFERENCE_MAX })
        : referenceTaken ? tc('validation.duplicate', { field: t('evidence.bankReference'), value: reference.trim() }) : null,
    note: note.length > PAYMENT_NOTE_MAX ? tc('validation.max', { max: PAYMENT_NOTE_MAX }) : null,
    files: !files.length ? tc('validation.required', { field: t('evidence.files') }) : null,
  }
  const valid = !Object.values(errors).some(Boolean) && !fileError
  const dirty = !!reference.trim() || !!note.trim() || files.length > 0 || transferDate !== today

  const addFiles = (picked: FileList | null) => {
    const next = [...files, ...Array.from(picked ?? [])]
    const bad = next.length > EVIDENCE_MAX_FILES || next.some(file => !(EVIDENCE_FILE_TYPES as readonly string[]).includes(file.type) || file.size > EVIDENCE_MAX_BYTES)
    setFileError(bad ? t('evidence.fileInvalid') : null)
    if (!bad) setFiles(next)
    if (input.current) input.current.value = ''
  }
  const removeFile = (index: number) => { setFiles(files.filter((_, i) => i !== index)); setFileError(null) }
  const close = () => { if (dirty && step === 'form') setStep('discard'); else onClose() }
  const save = () => submit.mutate({ body: { transferDate, bankReference: reference.trim(), note: note.trim() || undefined }, files }, {
    onSuccess: () => { showFeedback({ key: `evidence:${request.id}:${Date.now()}`, status: 'success', message: t('evidence.done', { code: request.requestCode }) }); onClose() },
    onError: error => {
      setStep('form')
      const code = error instanceof ApiError ? error.code : ''
      if (code === 'DUPLICATE_RESOURCE' && error instanceof ApiError && error.fieldError('bankReference') !== undefined) { setReferenceTaken(true); setShowErrors(true); return }
      if (code === 'PAYMENT_REQUEST_STATE_CHANGED') {
        showFeedback({ key: `evidence-state:${Date.now()}`, status: 'danger', message: t('evidence.stateChanged', { code: request.requestCode, status: t(`status.${(error as ApiError).message}`, { defaultValue: (error as ApiError).message }) }) })
        onClose(); return
      }
      setBanner(t('evidence.error'))
    },
  })

  const title = step === 'confirm' ? t('evidence.confirmTitle') : step === 'discard' ? t('form.discardTitle') : t('evidence.title')
  return <AppModal open onClose={() => { if (!submit.isPending) close() }} title={title} size="lg">
    {step === 'form' && <>
      {banner && <div className="mb-4"><Alert status="danger"><Alert.Indicator /><Alert.Content><Alert.Description>{banner}</Alert.Description></Alert.Content></Alert></div>}
      <p className="mb-4 text-sm text-muted-foreground">{t('evidence.intro')}</p>
      <DescriptionList columns={3} className="mb-5">
        <DescriptionItem label={t('columns.code')}><span className="tabular-nums">{request.requestCode}</span></DescriptionItem>
        <DescriptionItem label={t('columns.dealer')}>{request.dealerName}</DescriptionItem>
        <DescriptionItem label={t('columns.amount')}><span className="font-semibold tabular-nums text-foreground">{formatCurrency(request.amount)}</span></DescriptionItem>
        <DescriptionItem label={t('detail.transferContent')} wide><span className="tabular-nums">{request.transferContent}</span></DescriptionItem>
      </DescriptionList>
      {rejected && <div className="mb-5"><Alert status="danger"><Alert.Indicator /><Alert.Content>
        <Alert.Title>{t('evidence.rejected', { by: rejected.rejectedBy ?? '-', at: formatDateTime(rejected.rejectedAt) })}</Alert.Title>
        <Alert.Description>{t('evidence.previous', { reference: rejected.bankReference })} {rejected.rejectReason}</Alert.Description></Alert.Content></Alert></div>}
      <div className="grid gap-4 sm:grid-cols-2">
        <DateInput label={t('evidence.transferDate')} value={transferDate} min={createdDate} max={today} isRequired
          isInvalid={showErrors && !!errors.date} errorMessage={showErrors ? errors.date ?? undefined : undefined} onChange={setTransferDate} />
        <TextInput label={t('evidence.bankReference')} value={reference} isRequired maxLength={BANK_REFERENCE_MAX} error={errors.reference} forceError={showErrors}
          onChange={value => { setReference(value); setReferenceTaken(false) }} />
        <TextInput className="sm:col-span-2" label={t('evidence.note')} value={note} multiline maxLength={PAYMENT_NOTE_MAX} error={errors.note} forceError={showErrors} onChange={setNote} />
      </div>
      <div className="mt-4 grid gap-2">
        <span className="text-sm font-medium">{t('evidence.files')} <span className="text-danger">*</span></span>
        <input ref={input} type="file" multiple accept=".jpg,.jpeg,.png,.pdf,image/jpeg,image/png,application/pdf" className="sr-only" id="evidence-files"
          onChange={event => addFiles(event.target.files)} />
        <div className="flex flex-wrap items-center gap-2">
          {files.map((file, index) => <span key={`${file.name}-${index}`} className="inline-flex items-center gap-1 rounded-md border border-border py-1 pl-2.5 pr-1 text-sm">
            <Paperclip size={13} aria-hidden="true" />{file.name}
            <Button size="sm" variant="ghost" isIconOnly aria-label={t('evidence.remove', { name: file.name })} onPress={() => removeFile(index)}><X size={13} /></Button></span>)}
          {files.length < EVIDENCE_MAX_FILES && <Button size="sm" variant="outline" onPress={() => input.current?.click()}><Paperclip size={14} aria-hidden="true" />{t('evidence.addFiles')}</Button>}
        </div>
        <p className="text-xs text-muted-foreground">{t('evidence.filesHint')}</p>
        {(fileError || (showErrors && errors.files)) && <p className="text-xs text-danger" role="alert">{fileError ?? errors.files}</p>}
      </div>
      <div className="mt-6 flex justify-end gap-3">
        <Button variant="outline" onPress={close}>{t('form.cancel')}</Button>
        <Button variant="primary" onPress={() => { setShowErrors(true); if (valid) setStep('confirm') }}>{t('evidence.submit')}</Button>
      </div>
    </>}
    {step === 'confirm' && <>
      <p className="text-sm leading-relaxed">{t('evidence.confirm', { code: request.requestCode, amount: formatCurrency(request.amount) })}</p>
      <div className="mt-6 flex justify-end gap-3">
        <Button variant="outline" isDisabled={submit.isPending} onPress={() => setStep('form')}>{t('form.back')}</Button>
        <Button variant="primary" isPending={submit.isPending} onPress={save}>{t('evidence.submit')}</Button>
      </div>
    </>}
    {step === 'discard' && <>
      <p className="text-sm leading-relaxed">{t('evidence.discard')}</p>
      <div className="mt-6 flex justify-end gap-3">
        <Button variant="outline" onPress={() => setStep('form')}>{t('form.keepEditing')}</Button>
        <Button variant="danger" onPress={onClose}>{t('form.discard')}</Button>
      </div>
    </>}
  </AppModal>
}
