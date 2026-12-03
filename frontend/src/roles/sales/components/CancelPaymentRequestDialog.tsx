import { Alert, Button } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { TextInput } from '@/components/common/FormFields'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import type { PaymentRequestResponse } from '@/types/finance'
import { formatCurrency } from '@/utils/format'
import { PaymentStatusBadge } from '@/domains/finance/components/FinanceStatusBadges'
import { PAYMENT_NOTE_MAX } from '@/domains/finance/constants/paymentPolicy'
import { useCancelPaymentRequest } from '@/domains/finance/hooks/usePaymentRequests'

/**
 * Cancel payment request (UC-SL-17): request code, dealer, amount and status read only, mandatory reason ≤ 255
 * (GBR-SL-22), then confirmation MSG-SL-61. Done → MSG-SL-62; the request was meanwhile given evidence / confirmed /
 * cancelled → MSG-SL-63 and the detail reloads; other failure → MSG-SL-64.
 */
export function CancelPaymentRequestDialog({ request, onClose }: { request: PaymentRequestResponse; onClose: () => void }) {
  const { t } = useTranslation('finance')
  const { t: tc } = useTranslation()
  const cancel = useCancelPaymentRequest(request.id)
  const [reason, setReason] = useState('')
  const [showErrors, setShowErrors] = useState(false)
  const [confirming, setConfirming] = useState(false)
  const [banner, setBanner] = useState<string | null>(null)
  const error = !reason.trim()
    ? tc('validation.required', { field: t('cancel.reason') })
    : reason.length > PAYMENT_NOTE_MAX
      ? tc('validation.max', { max: PAYMENT_NOTE_MAX })
      : null

  const confirm = () =>
    cancel.mutate(reason.trim(), {
      onSuccess: () => {
        showFeedback({ key: `cancel:${request.id}`, status: 'success', message: t('cancel.done', { code: request.requestCode }) })
        onClose()
      },
      onError: failure => {
        setConfirming(false)
        if (failure instanceof ApiError && failure.code === 'PAYMENT_REQUEST_STATE_CHANGED') {
          showFeedback({
            key: `cancel-state:${Date.now()}`,
            status: 'danger',
            message: t('cancel.stateChanged', {
              code: request.requestCode,
              status: t(`status.${failure.message}`, { defaultValue: failure.message }),
            }),
          })
          onClose()
          return
        }
        setBanner(t('cancel.error'))
      },
    })

  return (
    <AppModal
      open
      onClose={() => {
        if (!cancel.isPending) onClose()
      }}
      title={t('cancel.title')}
    >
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
      {!confirming ? (
        <>
          <DescriptionList columns={2} className="mb-4">
            <DescriptionItem label={t('columns.code')}>
              <span className="tabular-nums">{request.requestCode}</span>
            </DescriptionItem>
            <DescriptionItem label={t('columns.status')}>
              <PaymentStatusBadge status={request.status} />
            </DescriptionItem>
            <DescriptionItem label={t('columns.dealer')}>{request.dealerName}</DescriptionItem>
            <DescriptionItem label={t('columns.amount')}>
              <span className="tabular-nums">{formatCurrency(request.amount)}</span>
            </DescriptionItem>
          </DescriptionList>
          <TextInput
            label={t('cancel.reason')}
            value={reason}
            isRequired
            multiline
            maxLength={PAYMENT_NOTE_MAX}
            error={error}
            forceError={showErrors}
            onChange={setReason}
          />
          <div className="mt-6 flex justify-end gap-3">
            <Button variant="outline" onPress={onClose}>
              {tc('close')}
            </Button>
            <Button
              variant="danger"
              onPress={() => {
                setShowErrors(true)
                if (!error) setConfirming(true)
              }}
            >
              {t('cancel.submit')}
            </Button>
          </div>
        </>
      ) : (
        <>
          <p className="text-sm leading-relaxed">
            {t('cancel.confirm', { code: request.requestCode, amount: formatCurrency(request.amount) })}
          </p>
          <div className="mt-6 flex justify-end gap-3">
            <Button variant="outline" isDisabled={cancel.isPending} onPress={() => setConfirming(false)}>
              {t('form.back')}
            </Button>
            <Button variant="danger" isPending={cancel.isPending} onPress={confirm}>
              {t('cancel.submit')}
            </Button>
          </div>
        </>
      )}
    </AppModal>
  )
}
