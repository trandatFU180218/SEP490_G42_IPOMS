import { Alert, Button } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { AppModal } from '@/components/common/AppModal'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DateInput } from '@/components/common/DateInput'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { TextInput } from '@/components/common/FormFields'
import { factoryToday } from '@/constants/dateRules'
import { useDebounce } from '@/hooks/useDebounce'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import type { PaymentAllocationPreview, PaymentRequestResponse } from '@/types/finance'
import { formatCurrency, formatDate } from '@/utils/format'
import { BANK_REFERENCE_MAX, PAYMENT_AMOUNT_MAX, PAYMENT_REASON_MAX } from '../constants/paymentPolicy'
import { useConfirmPaymentRequest, usePaymentAllocationPreview, useRejectPaymentRequest } from '../hooks/usePaymentRequests'

type PreviewRow = PaymentAllocationPreview['rows'][number]

/** Errors the dialogs explain themselves; the rest goes to the banner with the server message. */
function failureMessage(failure: unknown, t: (key: string, options?: Record<string, unknown>) => string): string {
  if (failure instanceof ApiError) {
    // UC-AC-10 Exc 6.2: changed (409 STALE_DATA) or already decided (PAYMENT_REQUEST_STATE_CHANGED) → MSG-AC-22.
    if (failure.code === 'STALE_DATA' || failure.code === 'OPTIMISTIC_LOCK' || failure.code === 'PAYMENT_REQUEST_STATE_CHANGED') return t('reconcile.stale')
    if (failure.code === 'PAYMENT_SELF_DECISION') return t('reconcile.ownPayment')
    if (failure.code === 'DUPLICATE_RESOURCE') return t('reconcile.duplicateRef')
    return failure.message
  }
  return t('reconcile.error')
}
const Banner = ({ message }: { message: string | null }) => message
  ? <div className="mb-4"><Alert status="danger"><Alert.Indicator /><Alert.Content><Alert.Description>{message}</Alert.Description></Alert.Content></Alert></div> : null

/**
 * Confirm a payment request (Reconcile Payment Request, AC-10 bản 15; GBR-AC-09). Actual amount (whole VND > 0, default =
 * requested), receipt date (not after today), bank reference (required, ≤ 50; starts from the one the Sales declared with
 * the evidence, UC-SL-10). The allocation preview (FIFO, chốt 19/11: earliest delivery time first, then the smaller order
 * code; the rest is a prepayment) and the debt after it are shown before "Confirm". PENDING: no confirmation note
 * (payment_request has no column for it).
 * Chốt 19/11: the actual amount is the RX part only; the Sales note (total of a transfer that also pays commercial goods) is
 * shown here, and an amount above the RX debt gets a warning (confirming stays possible: the rest becomes a prepayment).
 */
export function ConfirmPaymentDialog({ request, onClose, onDone = onClose }: { request: PaymentRequestResponse; onClose: () => void; onDone?: () => void }) {
  const { t } = useTranslation('finance'); const { t: tc } = useTranslation()
  const confirm = useConfirmPaymentRequest(request.id)
  const today = factoryToday()
  const [amount, setAmount] = useState(String(request.amount))
  // UC-AC-10: actual receipt date is required and read from the bank statement; never prefilled from a transfer date (GBR-SL-21).
  const [receivedDate, setReceivedDate] = useState('')
  // Entered by the Accountant from the bank statement; the evidence carries files only (UC-SL-10, ĐX-22).
  const [bankRef, setBankRef] = useState('')
  const [showErrors, setShowErrors] = useState(false)
  const [banner, setBanner] = useState<string | null>(null)
  // UC-AC-10 step 5: MSG-AC-25 before saving; closing it returns to the form with the values kept (Alt 5.1).
  const [asking, setAsking] = useState(false)
  const value = /^\d+$/.test(amount.trim()) ? Number(amount.trim()) : NaN
  const errors = {
    amount: !amount.trim() ? tc('validation.required', { field: t('reconcile.actualAmount') })
      : !Number.isInteger(value) || value <= 0 || value > PAYMENT_AMOUNT_MAX ? t('reconcile.amountRule') : null,
    receivedDate: !receivedDate ? tc('validation.required', { field: t('reconcile.receivedDate') }) : receivedDate > today ? t('reconcile.dateRule') : null,
    bankRef: !bankRef.trim() ? tc('validation.required', { field: t('reconcile.bankRef') }) : bankRef.trim().length > BANK_REFERENCE_MAX ? tc('validation.max', { max: BANK_REFERENCE_MAX }) : null,
  }
  const valid = !errors.amount && !errors.receivedDate && !errors.bankRef
  const previewAmount = useDebounce(errors.amount ? null : value, 300)
  const preview = usePaymentAllocationPreview(request.id, previewAmount)

  const review = () => {
    setShowErrors(true)
    if (valid) setAsking(true)
  }
  const submit = () => {
    if (!valid) return
    confirm.mutate({ actualAmount: value, receivedDate, bankRef: bankRef.trim(), version: request.version }, {
      onSuccess: result => {
        // MSG-AC-27, plus MSG-AC-42 when the payment released orders held for credit (GBR-AC-16).
        const released = result.releasedOrderCodes ?? []
        // UC-AC-10 Alt 8.2: overdue orders paid off by this payment, shown in the result.
        const overduePaid = result.overduePaidOrders ?? []
        const message = [t('reconcile.confirmed', { code: request.requestCode, amount: formatCurrency(value) }),
          overduePaid.length > 0 ? t('reconcile.overduePaid', { count: overduePaid.length,
            orders: overduePaid.map(row => `${row.orderCode} (${formatCurrency(row.amount)})`).join(', ') }) : null,
          released.length > 0 ? t('reconcile.heldOrdersReleased', { count: released.length, dealer: request.dealerName, codes: released.join(', ') }) : null]
          .filter(Boolean).join(' ')
        showFeedback({ key: `confirm:${request.id}`, status: 'success', message }); onDone()
      },
      onError: failure => { setAsking(false); setBanner(failureMessage(failure, t)) },
    })
  }
  const columns: DataTableColumn<PreviewRow>[] = [
    { key: 'order', header: t('reconcile.order'), cell: row => <span className="order-code tabular-nums">{row.orderCode ?? row.orderId}</span> },
    { key: 'due', header: t('reconcile.dueDate'), cell: row => <span className="tabular-nums">{formatDate(row.dueDate)}{row.overdueDays > 0 && <small className="block text-danger">{t('reconcile.overdueDays', { count: row.overdueDays })}</small>}</span> },
    { key: 'before', header: t('reconcile.owedBefore'), className: 'text-right', cell: row => <span className="tabular-nums">{formatCurrency(row.owedBefore)}</span> },
    { key: 'amount', header: t('reconcile.allocated'), className: 'text-right', cell: row => <span className="font-semibold tabular-nums text-foreground">{formatCurrency(row.amount)}</span> },
    { key: 'after', header: t('reconcile.owedAfter'), className: 'text-right', cell: row => <span className="tabular-nums">{formatCurrency(row.owedAfter)}</span> },
  ]
  const data = preview.data
  return <AppModal open size="lg" onClose={() => { if (!confirm.isPending) onClose() }} title={t('reconcile.confirmTitle', { code: request.requestCode })} form busy={confirm.isPending}>
    <Banner message={banner} />
    {request.note && <DescriptionList className="mb-4">
      <DescriptionItem label={t('reconcile.salesNote')}><span className="whitespace-pre-line">{request.note}</span></DescriptionItem>
    </DescriptionList>}
    <div className="grid gap-4 sm:grid-cols-3">
      <TextInput label={t('reconcile.actualAmount')} value={amount} isRequired inputMode="numeric" error={errors.amount} forceError={showErrors} onChange={setAmount} />
      <DateInput label={t('reconcile.receivedDate')} value={receivedDate} max={today} isInvalid={showErrors && !!errors.receivedDate}
        errorMessage={showErrors ? errors.receivedDate ?? undefined : undefined} onChange={setReceivedDate} />
      <TextInput label={t('reconcile.bankRef')} value={bankRef} isRequired maxLength={BANK_REFERENCE_MAX} error={errors.bankRef} forceError={showErrors} onChange={setBankRef} />
    </div>
    <p className="mt-2 text-xs text-muted-foreground">{t('reconcile.amountHint', { amount: formatCurrency(request.amount) })}</p>
    {data && !errors.amount && value > data.before.currentDebt && <div className="mt-3"><Alert status="warning"><Alert.Indicator /><Alert.Content>
      <Alert.Description>{t('reconcile.amountOverDebt', { amount: formatCurrency(value), debt: formatCurrency(Math.max(0, data.before.currentDebt)) })}</Alert.Description>
    </Alert.Content></Alert></div>}
    <h3 className="mt-5 mb-2 text-sm font-semibold">{t('reconcile.previewTitle')}</h3>
    <p className="mb-3 text-sm text-muted-foreground">{t('reconcile.previewHint')}</p>
    <DataTable columns={columns} data={data?.rows} getRowKey={row => row.orderId} isLoading={preview.isFetching} label={t('reconcile.previewTitle')} emptyText={t('reconcile.nothingOwed')} />
    {data && <DescriptionList columns={3} className="mt-4">
      <DescriptionItem label={t('reconcile.prepayment')}><span className="tabular-nums">{formatCurrency(data.prepayment)}</span></DescriptionItem>
      <DescriptionItem label={t('reconcile.debtAfter')}><span className="tabular-nums">{formatCurrency(data.before.currentDebt)} → <strong className="text-foreground">{formatCurrency(data.after.currentDebt)}</strong></span></DescriptionItem>
      <DescriptionItem label={t('reconcile.availableAfter')}><span className="tabular-nums">{formatCurrency(data.before.availableCredit)} → <strong className="text-foreground">{formatCurrency(data.after.availableCredit)}</strong></span></DescriptionItem>
    </DescriptionList>}
    {data && data.before.overdueCount > 0 && data.after.overdueCount === 0 && <p className="mt-3 text-sm text-success">{t('reconcile.overdueCleared')}</p>}
    <div className="mt-6 flex justify-end gap-3">
      <Button variant="outline" isDisabled={confirm.isPending} onPress={onClose}>{tc('close')}</Button>
      <Button variant="primary" className="button--success" onPress={review}>{t('reconcile.confirm')}</Button>
    </div>
    <ConfirmDialog open={asking} title={t('reconcile.questionTitle')} tone="success" busy={confirm.isPending}
      message={t('reconcile.confirmQuestion', { code: request.requestCode, amount: formatCurrency(value), dealer: request.dealerName })}
      confirmLabel={t('reconcile.confirm')} cancelLabel={tc('back')} onConfirm={submit} onClose={() => setAsking(false)} />
  </AppModal>
}

/** Reject a payment request (AC-10): reason required, ≤ 255 (payment_request.reject_reason); the debt does not change. */
export function RejectPaymentDialog({ request, onClose, onDone = onClose }: { request: PaymentRequestResponse; onClose: () => void; onDone?: () => void }) {
  const { t } = useTranslation('finance'); const { t: tc } = useTranslation()
  const reject = useRejectPaymentRequest(request.id)
  const [reason, setReason] = useState('')
  const [showErrors, setShowErrors] = useState(false)
  const [banner, setBanner] = useState<string | null>(null)
  // UC-AC-10 Alt 2.1: MSG-AC-26 before saving; closing it returns to the form with the reason kept.
  const [asking, setAsking] = useState(false)
  const error = !reason.trim() ? tc('validation.required', { field: t('reconcile.rejectReason') }) : reason.length > PAYMENT_REASON_MAX ? tc('validation.max', { max: PAYMENT_REASON_MAX }) : null
  const review = () => {
    setShowErrors(true)
    if (!error) setAsking(true)
  }
  const submit = () => {
    if (error) return
    reject.mutate({ reason: reason.trim(), version: request.version }, {
      onSuccess: () => { showFeedback({ key: `reject:${request.id}`, status: 'success', message: t('reconcile.rejected', { code: request.requestCode }) }); onDone() },
      onError: failure => { setAsking(false); setBanner(failureMessage(failure, t)) },
    })
  }
  return <AppModal open onClose={() => { if (!reject.isPending) onClose() }} title={t('reconcile.rejectTitle', { code: request.requestCode })} form busy={reject.isPending}>
    <Banner message={banner} />
    <p className="mb-4 text-sm text-muted-foreground">{t('reconcile.rejectHint')}</p>
    <TextInput label={t('reconcile.rejectReason')} value={reason} isRequired multiline maxLength={PAYMENT_REASON_MAX} error={error} forceError={showErrors} onChange={setReason} />
    <div className="mt-6 flex justify-end gap-3">
      <Button variant="outline" isDisabled={reject.isPending} onPress={onClose}>{tc('close')}</Button>
      <Button variant="danger" onPress={review}>{t('reconcile.reject')}</Button>
    </div>
    <ConfirmDialog open={asking} title={t('reconcile.questionTitle')} tone="danger" busy={reject.isPending}
      message={t('reconcile.rejectQuestion', { code: request.requestCode })}
      confirmLabel={t('reconcile.reject')} cancelLabel={tc('back')} onConfirm={submit} onClose={() => setAsking(false)} />
  </AppModal>
}
