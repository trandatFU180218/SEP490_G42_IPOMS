import { Alert, Button } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate, useSearchParams } from 'react-router'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { SelectField, TextInput } from '@/components/common/FormFields'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { ROUTES } from '@/constants/routes'
import { useGoBack } from '@/hooks/useGoBack'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import { formatCurrency } from '@/utils/format'
import { useCreditStatus, useDealers } from '@/domains/dealer/hooks/useDealerAccount'
import { BankTransferInstructions } from '@/domains/finance/components/BankTransferInstructions'
import { PAYMENT_AMOUNT_MAX, PAYMENT_NOTE_MAX } from '@/domains/finance/constants/paymentPolicy'
import { useCreatePaymentRequest, useFactoryBankAccount } from '@/domains/finance/hooks/usePaymentRequests'
import { amountInWords } from '@/domains/finance/utils/amountInWords'

type Dialog = null | 'confirm' | 'discard'

/**
 * Create payment request (UC-SL-07, CR-07). Dealer: active dealers assigned to the Sales (GBR-SL-12); opened from a dealer
 * screen (`?dealerId=`, flow 1.1) it is fixed. The dealer's current debt, overdue > 3 months and credit limit are shown
 * read only (GBR-SL-26). Amount: whole VND 1…999,999,999,999 with the amount in words (GBR-SL-13); note ≤ 255. The
 * factory bank account comes from the system settings (GBR-SL-14); not set up → MSG-SL-21 and Create disabled.
 * Confirmation MSG-SL-15, or MSG-SL-18 when the amount is above the current debt. Saved → MSG-SL-16 and the detail.
 */
export function CreatePaymentRequestPage() {
  const { t, i18n } = useTranslation('finance')
  const { t: tc } = useTranslation()
  const navigate = useNavigate()
  const goBack = useGoBack()
  const [params] = useSearchParams()
  const fixedDealer = params.get('dealerId')
  const [dealerId, setDealerId] = useState(fixedDealer ?? '')
  const [amount, setAmount] = useState('')
  const [note, setNote] = useState('')
  const [showErrors, setShowErrors] = useState(false)
  const [dialog, setDialog] = useState<Dialog>(null)
  const [banner, setBanner] = useState<string | null>(null)
  const dealers = useDealers({ status: 'ACTIVE', sort: 'dealerCode', page: 0, size: 200 })
  const credit = useCreditStatus(dealerId ? Number(dealerId) : null)
  const bank = useFactoryBankAccount()
  const create = useCreatePaymentRequest()
  const dealer = dealers.data?.content.find(row => String(row.id) === dealerId)
  const value = /^\d+$/.test(amount) ? Number(amount) : NaN
  const debt = credit.data?.currentDebt ?? 0
  const back = fixedDealer ? generatePath(ROUTES.SALES_DEALER_DETAIL, { dealerId: fixedDealer }) : ROUTES.PAYMENT_REQUESTS

  const errors = {
    dealer: !dealerId ? tc('validation.required', { field: t('columns.dealer') }) : null,
    amount: !amount
      ? tc('validation.required', { field: t('columns.amount') })
      : !/^\d+$/.test(amount)
        ? tc('validation.wholeNumber', { field: t('columns.amount') })
        : value <= 0 || value > PAYMENT_AMOUNT_MAX
          ? tc('validation.range', { field: t('columns.amount'), min: '1', max: formatCurrency(PAYMENT_AMOUNT_MAX) })
          : null,
    note: note.length > PAYMENT_NOTE_MAX ? tc('validation.max', { max: PAYMENT_NOTE_MAX }) : null,
  }
  const valid = !errors.dealer && !errors.amount && !errors.note
  const dirty = (!fixedDealer && !!dealerId) || !!amount || !!note.trim()
  const submit = () => {
    setShowErrors(true)
    if (valid) setDialog('confirm')
  }
  const cancel = () => {
    if (dirty) setDialog('discard')
    else goBack(back)
  }
  const save = () =>
    create.mutate(
      { dealerId: Number(dealerId), amount: value, note: note.trim() || undefined, confirmAboveDebt: value > debt },
      {
        onSuccess: row => {
          showFeedback({ key: `payment-request:${row.id}`, status: 'success', message: t('create.created', { code: row.requestCode }) })
          navigate(generatePath(ROUTES.PAYMENT_REQUEST_DETAIL, { requestId: String(row.id) }), { replace: true })
        },
        onError: error => {
          setDialog(null)
          const code = error instanceof ApiError ? error.code : ''
          // MSG-SL-18: the debt dropped since the page was opened; reload it and ask again with the above-debt warning.
          if (code === 'AMOUNT_ABOVE_DEBT') {
            void credit.refetch().then(() => setDialog('confirm'))
            return
          }
          setBanner(
            code === 'RESOURCE_NOT_FOUND' || code === 'FORBIDDEN'
              ? tc('errors.FORBIDDEN')
              : code === 'BANK_ACCOUNT_NOT_SET'
                ? t('noBankAccount')
                : t('create.saveError'),
          )
        },
      },
    )

  return (
    <>
      <PageHeader title={t('create.title')} description={t('create.description')} back={{ to: back, label: t('detail.back') }} />
      {banner && (
        <div className="mb-5">
          <Alert status="danger">
            <Alert.Indicator />
            <Alert.Content>
              <Alert.Description>{banner}</Alert.Description>
            </Alert.Content>
          </Alert>
        </div>
      )}
      <Section title={t('create.dealer')}>
        <div className="grid gap-5 lg:grid-cols-[minmax(0,1fr)_minmax(0,1.4fr)]">
          {fixedDealer ? (
            <DescriptionList columns={2}>
              <DescriptionItem label={t('columns.dealer')} wide>
                {dealer ? `${dealer.dealerCode} · ${dealer.dealerName}` : '-'}
              </DescriptionItem>
            </DescriptionList>
          ) : (
            <SelectField
              label={t('columns.dealer')}
              value={dealerId}
              isRequired
              placeholder={t('create.dealerPlaceholder')}
              error={showErrors ? errors.dealer : null}
              options={(dealers.data?.content ?? []).map(row => ({
                id: String(row.id),
                label: `${row.dealerCode} · ${row.dealerName} · ${row.taxCode}`,
              }))}
              onChange={setDealerId}
            />
          )}
          <DescriptionList columns={3}>
            <DescriptionItem label={t('create.currentDebt')}>
              <span className="tabular-nums font-semibold text-foreground">
                {credit.data ? formatCurrency(credit.data.currentDebt) : '-'}
              </span>
            </DescriptionItem>
            {/* PENDING(minhpd): overdue = delivered orders past their due date (file 00 §6), no "> 3 months" any more. */}
            <DescriptionItem label={t('create.overdue')}>
              <span className={`tabular-nums ${credit.data && credit.data.overdueAmount > 0 ? 'font-semibold text-danger' : ''}`}>
                {credit.data ? formatCurrency(credit.data.overdueAmount) : '-'}
              </span>
            </DescriptionItem>
            <DescriptionItem label={t('create.creditLimit')}>
              <span className="tabular-nums">{credit.data ? formatCurrency(credit.data.creditLimit) : '-'}</span>
            </DescriptionItem>
          </DescriptionList>
        </div>
      </Section>
      <Section title={t('create.request')}>
        <div className="grid gap-5 lg:grid-cols-2">
          <div>
            <TextInput
              label={t('columns.amount')}
              value={amount}
              isRequired
              inputMode="numeric"
              maxLength={12}
              placeholder={t('create.amountPlaceholder')}
              error={errors.amount}
              forceError={showErrors}
              onChange={next => setAmount(next.replace(/[\s.,]/g, ''))}
            />
            <p className="mt-1.5 text-sm text-muted-foreground">
              {Number.isFinite(value) && value > 0 ? (
                <>
                  <span className="font-semibold tabular-nums text-foreground">{formatCurrency(value)}</span> ·{' '}
                  {amountInWords(value, i18n.language)}
                </>
              ) : (
                t('create.amountHint')
              )}
            </p>
          </div>
          <TextInput
            label={t('detail.note')}
            value={note}
            multiline
            maxLength={PAYMENT_NOTE_MAX}
            placeholder={t('create.notePlaceholder')}
            error={errors.note}
            forceError={showErrors}
            onChange={setNote}
          />
        </div>
      </Section>
      <Section title={t('create.bankAccount')} description={t('create.bankNote')}>
        {bank.isLoading ? (
          <p className="text-muted-foreground">{t('loading')}</p>
        ) : bank.data ? (
          <DescriptionList columns={3}>
            <DescriptionItem label={t('detail.bank')}>{bank.data.bankName}</DescriptionItem>
            <DescriptionItem label={t('detail.accountNumber')}>
              <span className="font-semibold tabular-nums text-foreground">{bank.data.accountNumber}</span>
            </DescriptionItem>
            <DescriptionItem label={t('detail.accountHolder')}>{bank.data.accountHolder}</DescriptionItem>
          </DescriptionList>
        ) : (
          <BankTransferInstructions account={null} transferContent="" copiedMessage="" />
        )}
      </Section>
      <div className="form-actions">
        <Button variant="outline" onPress={cancel}>
          {t('form.cancel')}
        </Button>
        <Button variant="primary" isDisabled={!bank.data} onPress={submit}>
          {t('create.submit')}
        </Button>
      </div>

      <ConfirmDialog
        open={dialog === 'confirm'}
        title={t('create.confirmTitle')}
        busy={create.isPending}
        message={
          value > debt
            ? t('create.aboveDebt', { debt: formatCurrency(debt) })
            : t('create.confirm', { amount: formatCurrency(value), dealer: dealer?.dealerName ?? '' })
        }
        confirmLabel={t('create.submit')}
        cancelLabel={t('form.back')}
        onConfirm={save}
        onClose={() => setDialog(null)}
      />
      <ConfirmDialog
        open={dialog === 'discard'}
        title={t('form.discardTitle')}
        tone="danger"
        message={t('create.discard')}
        confirmLabel={t('form.discard')}
        cancelLabel={t('form.keepEditing')}
        onConfirm={() => goBack(back)}
        onClose={() => setDialog(null)}
      />
    </>
  )
}
