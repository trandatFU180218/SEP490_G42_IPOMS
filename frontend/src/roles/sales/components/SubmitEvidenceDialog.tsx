import { Alert, Button } from '@heroui/react'
import { useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { FileThumbnails } from '@/components/common/FileThumbnails'
import { useFileThumbnails } from '@/hooks/useFileThumbnails'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import type { PaymentRequestResponse } from '@/types/finance'
import { formatCurrency, formatDateTime } from '@/utils/format'
import { EVIDENCE_FILE_TYPES, EVIDENCE_MAX_BYTES, EVIDENCE_MAX_FILES } from '@/domains/finance/constants/paymentPolicy'
import { useSubmitEvidence } from '@/domains/finance/hooks/usePaymentRequests'

type Step = 'form' | 'confirm' | 'discard'

/**
 * Submit payment evidence (UC-SL-10) after the Sales has confirmed with the dealer that the money was transferred.
 * Request, dealer, amount, transfer content and factory bank account read only; a rejected request also shows the last
 * rejection reason (flow 2.1). SRS 23/11: the evidence is only the receipt files, no other data is entered: JPG / PNG / PDF,
 * 1 to 5, ≤ 5 MB each (GBR-SL-21; MSG-SL-58). Confirmation MSG-SL-42 → MSG-SL-56. Status changed → MSG-SL-59; other failure →
 * MSG-SL-60. Cancel with files → MSG-SL-57.
 */
export function SubmitEvidenceDialog({ request, onClose }: { request: PaymentRequestResponse; onClose: () => void }) {
  const { t } = useTranslation('finance')
  const { t: tc } = useTranslation()
  const submit = useSubmitEvidence(request.id)
  const [files, setFiles] = useState<File[]>([])
  const thumbnails = useFileThumbnails(files)
  const [fileError, setFileError] = useState<string | null>(null)
  const [showErrors, setShowErrors] = useState(false)
  const [step, setStep] = useState<Step>('form')
  const [banner, setBanner] = useState<string | null>(null)
  const input = useRef<HTMLInputElement>(null)
  const rejected = request.status === 'REJECTED' ? request.evidences[0] : undefined

  const errors = {
    files: !files.length ? tc('validation.required', { field: t('evidence.files') }) : null,
  }
  const valid = !Object.values(errors).some(Boolean) && !fileError
  const dirty = files.length > 0

  const addFiles = (picked: FileList | null) => {
    const next = [...files, ...Array.from(picked ?? [])]
    const bad =
      next.length > EVIDENCE_MAX_FILES ||
      next.some(file => !(EVIDENCE_FILE_TYPES as readonly string[]).includes(file.type) || file.size > EVIDENCE_MAX_BYTES)
    setFileError(bad ? t('evidence.fileInvalid') : null)
    if (!bad) setFiles(next)
    if (input.current) input.current.value = ''
  }
  const removeFile = (index: number) => {
    setFiles(files.filter((_, i) => i !== index))
    setFileError(null)
  }
  const close = () => {
    if (dirty && step === 'form') setStep('discard')
    else onClose()
  }
  const save = () =>
    submit.mutate(
      { files },
      {
        onSuccess: () => {
          showFeedback({
            key: `evidence:${request.id}:${Date.now()}`,
            status: 'success',
            message: t('evidence.done', { code: request.requestCode }),
          })
          onClose()
        },
        onError: error => {
          setStep('form')
          const code = error instanceof ApiError ? error.code : ''
          // MSG-SL-59 from the BE already names the request code and its current status.
          if (code === 'PAYMENT_EVIDENCE_NOT_ACCEPTED') {
            showFeedback({ key: `evidence-state:${Date.now()}`, status: 'danger', message: (error as ApiError).message })
            onClose()
            return
          }
          if (code === 'PAYMENT_REQUEST_STATE_CHANGED') {
            showFeedback({
              key: `evidence-state:${Date.now()}`,
              status: 'danger',
              message: t('evidence.stateChanged', {
                code: request.requestCode,
                status: t(`status.${(error as ApiError).message}`, { defaultValue: (error as ApiError).message }),
              }),
            })
            onClose()
            return
          }
          setBanner(t('evidence.error'))
        },
      },
    )

  const title = step === 'confirm' ? t('evidence.confirmTitle') : step === 'discard' ? t('form.discardTitle') : t('evidence.title')
  return (
    <AppModal
      open
      onClose={() => {
        if (!submit.isPending) close()
      }}
      title={title}
      size="lg"
    >
      {step === 'form' && (
        <>
          {banner && (
            <div className="mb-4">
              <Alert status="danger">
                <Alert.Indicator />
                <Alert.Content>
                  <Alert.Description>{banner}</Alert.Description>
                </Alert.Content>
              </Alert>
            </div>
          )}
          <p className="mb-4 text-sm text-muted-foreground">{t('evidence.intro')}</p>
          <DescriptionList columns={3} className="mb-5">
            <DescriptionItem label={t('columns.code')}>
              <span className="tabular-nums">{request.requestCode}</span>
            </DescriptionItem>
            <DescriptionItem label={t('columns.dealer')}>{request.dealerName}</DescriptionItem>
            <DescriptionItem label={t('columns.amount')}>
              <span className="font-semibold tabular-nums text-foreground">{formatCurrency(request.amount)}</span>
            </DescriptionItem>
            <DescriptionItem label={t('detail.transferContent')} wide>
              <span className="tabular-nums">{request.transferContent}</span>
            </DescriptionItem>
            {request.bankAccount && (
              <>
                <DescriptionItem label={t('detail.bank')}>{request.bankAccount.bankName}</DescriptionItem>
                <DescriptionItem label={t('detail.accountNumber')}>
                  <span className="tabular-nums">{request.bankAccount.accountNumber}</span>
                </DescriptionItem>
                <DescriptionItem label={t('detail.accountHolder')}>{request.bankAccount.accountHolder}</DescriptionItem>
              </>
            )}
          </DescriptionList>
          {rejected && (
            <div className="mb-5">
              <Alert status="danger">
                <Alert.Indicator />
                <Alert.Content>
                  <Alert.Title>
                    {t('evidence.rejected', { by: rejected.rejectedBy ?? '-', at: formatDateTime(rejected.rejectedAt) })}
                  </Alert.Title>
                  <Alert.Description>{rejected.rejectReason}</Alert.Description>
                </Alert.Content>
              </Alert>
            </div>
          )}
          <div className="grid gap-2">
            <span className="text-sm font-medium">
              {t('evidence.files')} <span className="text-danger">*</span>
            </span>
            <input
              ref={input}
              type="file"
              multiple
              accept=".jpg,.jpeg,.png,.pdf,image/jpeg,image/png,application/pdf"
              className="sr-only"
              id="evidence-files"
              onChange={event => addFiles(event.target.files)}
            />
            <FileThumbnails
              items={thumbnails}
              onRemove={removeFile}
              removeLabel={name => t('evidence.remove', { name })}
              addLabel={t('evidence.addFiles')}
              onAdd={() => input.current?.click()}
              canAdd={files.length < EVIDENCE_MAX_FILES}
            />
            <p className="text-xs text-muted-foreground">{t('evidence.filesHint')}</p>
            {(fileError || (showErrors && errors.files)) && (
              <p className="text-xs text-danger" role="alert">
                {fileError ?? errors.files}
              </p>
            )}
          </div>
          <div className="mt-6 flex justify-end gap-3">
            <Button variant="outline" onPress={close}>
              {t('form.cancel')}
            </Button>
            <Button
              variant="primary"
              onPress={() => {
                setShowErrors(true)
                if (valid) setStep('confirm')
              }}
            >
              {t('evidence.submit')}
            </Button>
          </div>
        </>
      )}
      {step === 'confirm' && (
        <>
          <p className="text-sm leading-relaxed">
            {t('evidence.confirm', { code: request.requestCode, amount: formatCurrency(request.amount) })}
          </p>
          <div className="mt-6 flex justify-end gap-3">
            <Button variant="outline" isDisabled={submit.isPending} onPress={() => setStep('form')}>
              {t('form.back')}
            </Button>
            <Button variant="primary" isPending={submit.isPending} onPress={save}>
              {t('evidence.submit')}
            </Button>
          </div>
        </>
      )}
      {step === 'discard' && (
        <>
          <p className="text-sm leading-relaxed">{t('evidence.discard')}</p>
          <div className="mt-6 flex justify-end gap-3">
            <Button variant="outline" onPress={() => setStep('form')}>
              {t('form.keepEditing')}
            </Button>
            <Button variant="danger" onPress={onClose}>
              {t('form.discard')}
            </Button>
          </div>
        </>
      )}
    </AppModal>
  )
}
