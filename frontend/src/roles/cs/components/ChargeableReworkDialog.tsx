import { Alert, Button } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { SelectField, TextInput } from '@/components/common/FormFields'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import type { DiscountInput, WarrantyRequestDetail } from '@/types/warranty'
import { formatCurrency } from '@/utils/format'
import { CHARGEABLE_NOTE_MAX, CHARGEABLE_REASON_MAX, chargeableDiscount } from '@/domains/warranty/constants/warrantyPolicy'
import { useCreateWarrantyOrder } from '@/domains/warranty/hooks/useWarrantyRequests'

type Question = 'discountReason' | 'credit' | 'overLimit' | null

/**
 * UC-CS-14 Process Chargeable Remake (Report 3 bản 23/11), step 3–9: after agreeing the price with the dealer outside IPOMS,
 * CS creates the "-BH" warranty order of the eye(s) being remade: original price of each eye (GBR-CM-15), discount as a
 * percentage or an amount (required; the dealer's default discount is not applied), note. The server answers like an
 * ordinary submission: discount above the maximum → reason, the order goes to the Director (step 8.1); credit hold or
 * over-limit prescription → confirmation. "Record Dealer Declined" (step 3.1) is a separate reason dialog in the panel.
 */
export function ChargeableReworkDialog({ request, open, onClose }: { request: WarrantyRequestDetail; open: boolean; onClose: () => void }) {
  const { t } = useTranslation('warranty')
  return (
    <AppModal open={open} onClose={onClose} title={t('chargeable.createTitle')} size="lg" form>
      {open && <WarrantyOrderForm request={request} onClose={onClose} />}
    </AppModal>
  )
}

function WarrantyOrderForm({ request, onClose }: { request: WarrantyRequestDetail; onClose: () => void }) {
  const { t } = useTranslation('warranty')
  const errorMessage = useApiErrorMessage()
  const create = useCreateWarrantyOrder()
  const [mode, setMode] = useState<DiscountInput>('PERCENT')
  const [value, setValue] = useState('')
  const [note, setNote] = useState('')
  const [reason, setReason] = useState('')
  const [answers, setAnswers] = useState({ creditApprovalConfirmed: false, overLimitConfirmed: false })
  const [question, setQuestion] = useState<{ kind: Question; detail?: string }>({ kind: null })
  const [submitted, setSubmitted] = useState(false)

  // quoteBasis: price of each remade eye (CS only). be-missing 52: the BE takes the catalog price, not the original order's.
  const basis = request.quoteBasis
  const original = basis?.standardTotal ?? null
  const amount = Number(value.replace(',', '.'))
  const discount = chargeableDiscount(mode, value, original)
  const discountError = discount.error ? t(discount.error) : null
  const discountAmount = discount.amount
  const reasonMissing = question.kind === 'discountReason' && !reason.trim()

  const send = (extra: Partial<typeof answers> = {}) => {
    setSubmitted(true)
    if (discountError || reasonMissing) return
    const given = { ...answers, ...extra }
    setAnswers(given)
    create.mutate(
      {
        requestId: request.id,
        discountInput: mode,
        discountValue: mode === 'AMOUNT' ? Math.round(amount) : amount,
        note: note.trim() || null,
        ...given,
        discountApprovalReason: reason.trim() || undefined,
      },
      {
        onSuccess: order => {
          showFeedback({
            key: `warranty-order-${order.id}`,
            status: 'success',
            message:
              order.holdDiscount || order.holdCredit
                ? t('chargeable.createdOnHold', { code: order.orderCode })
                : t('chargeable.created', { code: order.orderCode }),
          })
          onClose()
        },
        onError: error => {
          const code = error instanceof ApiError ? error.code : null
          if (code === 'DISCOUNT_APPROVAL_REASON_REQUIRED') setQuestion({ kind: 'discountReason' })
          else if (code === 'CREDIT_APPROVAL_CONFIRMATION_REQUIRED') setQuestion({ kind: 'credit' })
          else if (code === 'OVER_LIMIT_CONFIRMATION_REQUIRED') setQuestion({ kind: 'overLimit', detail: (error as ApiError).message })
          else setQuestion({ kind: null })
        },
      },
    )
  }
  const asking = question.kind === 'credit' || question.kind === 'overLimit'
  const shownError =
    create.error &&
    !(
      create.error instanceof ApiError &&
      ['DISCOUNT_APPROVAL_REASON_REQUIRED', 'CREDIT_APPROVAL_CONFIRMATION_REQUIRED', 'OVER_LIMIT_CONFIRMATION_REQUIRED'].includes(
        create.error.code ?? '',
      )
    )
      ? create.error
      : null

  return (
    <div className="grid gap-5">
      <p className="text-sm text-muted-foreground">{t('chargeable.intro', { code: request.orderCode })}</p>
      {shownError && <FeedbackNotice status="danger" message={errorMessage(shownError)} eventKey={create.failureCount} />}

      <section className="grid gap-2" aria-label={t('chargeable.eyesTitle')}>
        <p className="text-sm font-medium">{t('chargeable.eyesTitle')}</p>
        {basis ? (
          <div className="overflow-x-auto rounded-md border border-border">
            <table className="table-banded min-w-full text-sm tabular-nums">
              <thead className="bg-background text-muted-foreground">
                <tr>
                  <th scope="col" className="px-3 py-2 text-left font-medium">
                    {t('quote.eye')}
                  </th>
                  <th scope="col" className="px-3 py-2 text-right font-medium">
                    {t('chargeable.originalPrice')}
                  </th>
                </tr>
              </thead>
              <tbody>
                {basis.eyes.map(eye => (
                  <tr key={eye.eye} className="border-t border-border">
                    <td className="px-3 py-2">{t(`eyes.${eye.eye}`)}</td>
                    <td className="px-3 py-2 text-right">{formatCurrency(eye.standardPrice)}</td>
                  </tr>
                ))}
                <tr className="border-t border-border font-medium">
                  <td className="px-3 py-2">{t('chargeable.originalTotal')}</td>
                  <td className="px-3 py-2 text-right">{formatCurrency(basis.standardTotal)}</td>
                </tr>
              </tbody>
            </table>
          </div>
        ) : (
          <p className="text-sm">
            {(request.eyesToRework ?? []).map(eye => t(`eyes.${eye}`)).join(', ') || '-'}
            <span className="block text-xs text-muted-foreground">{t('chargeable.noOriginalPrice')}</span>
          </p>
        )}
        <p className="text-xs text-muted-foreground">{t('chargeable.priceNote')}</p>
      </section>

      <div className="grid gap-4 sm:grid-cols-2">
        <SelectField
          label={t('chargeable.discountMode')}
          value={mode}
          isRequired
          isDisabled={create.isPending}
          options={[
            { id: 'PERCENT', label: t('chargeable.percent') },
            { id: 'AMOUNT', label: t('chargeable.amount') },
          ]}
          onChange={next => {
            setMode(next as DiscountInput)
            setQuestion({ kind: null })
          }}
        />
        <TextInput
          label={mode === 'PERCENT' ? t('chargeable.discountPercent') : t('chargeable.discountAmount')}
          value={value}
          isRequired
          inputMode="decimal"
          isDisabled={create.isPending}
          error={discountError ?? undefined}
          forceError={submitted}
          onChange={next => {
            setValue(next)
            setQuestion({ kind: null })
          }}
        />
      </div>
      {discountAmount !== null && original !== null && (
        <p className="text-sm">
          {t('chargeable.total')}:{' '}
          <span className="font-semibold tabular-nums">{formatCurrency(Math.max(0, original - discountAmount))}</span>
          <span className="text-muted-foreground"> ({t('chargeable.discountShown', { amount: formatCurrency(discountAmount) })})</span>
        </p>
      )}
      <TextInput
        label={t('chargeable.note')}
        value={note}
        multiline
        maxLength={CHARGEABLE_NOTE_MAX}
        isDisabled={create.isPending}
        onChange={setNote}
      />

      {question.kind === 'discountReason' && (
        <div className="grid gap-3 rounded-md border border-warning/40 p-3">
          <p className="text-sm">{t('chargeable.discountReasonAsk')}</p>
          <TextInput
            label={t('chargeable.discountReason')}
            value={reason}
            isRequired
            multiline
            maxLength={CHARGEABLE_REASON_MAX}
            isDisabled={create.isPending}
            error={reasonMissing ? t('validation.fieldRequired', { field: t('chargeable.discountReason') }) : undefined}
            forceError={submitted}
            onChange={setReason}
          />
        </div>
      )}
      {asking && (
        <Alert status="warning">
          <Alert.Indicator />
          <Alert.Content>
            <Alert.Description>
              {question.kind === 'credit' ? t('chargeable.creditAsk') : t('chargeable.overLimitAsk')}
            </Alert.Description>
            {/* MSG-CM-06 carries the figures (eye, |SPH| + |CYL|, limit) in the server's language: shown as a technical detail, as in the RX form. */}
            {question.kind === 'overLimit' && question.detail && <p className="mt-2 text-xs text-muted">{question.detail}</p>}
          </Alert.Content>
        </Alert>
      )}

      <div className="flex flex-wrap justify-end gap-3">
        <Button variant="outline" onPress={onClose} isDisabled={create.isPending}>
          {t('back')}
        </Button>
        {asking ? (
          <Button
            variant="primary"
            isPending={create.isPending}
            onPress={() => send(question.kind === 'credit' ? { creditApprovalConfirmed: true } : { overLimitConfirmed: true })}
          >
            {t('chargeable.continue')}
          </Button>
        ) : (
          <Button variant="primary" isPending={create.isPending} onPress={() => send()}>
            {t('chargeable.submit')}
          </Button>
        )}
      </div>
    </div>
  )
}
