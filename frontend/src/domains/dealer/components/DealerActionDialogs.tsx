import { Alert, Button } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { DialogCancelButton } from '@/components/common/DialogFrame'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { SelectField, TextInput } from '@/components/common/FormFields'
import { creditLimitMax, creditLimitMin, creditStatusOf, defaultPaymentTermDays, FINANCE_REASON_MAX, PAYMENT_TERM_MAX, PAYMENT_TERM_MIN } from '@/constants/creditRules'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import type { DealerDetailResponse } from '@/types/dealer'
import { formatCurrency, formatDateTime } from '@/utils/format'
import { SALES_REASSIGN_REASON_MAX } from '../constants/dealerPolicy'
import { useActiveSales, useDealerPendingItems, useReassignSales, useUpdateCreditTerms } from '../hooks/useDealerAccount'
import { CreditStatusBadge } from './DealerBadges'

const Banner = ({ message, status = 'danger' }: { message: string | null; status?: 'danger' | 'warning' }) => message
  ? <div className="mb-4"><Alert status={status}><Alert.Indicator /><Alert.Content><Alert.Description>{message}</Alert.Description></Alert.Content></Alert></div> : null

/** MSG-AC-09 (changed by someone else), MSG-CM-24 (no longer editable), field errors of the server, MSG-AC-10 otherwise. */
function failureMessage(failure: unknown, t: (key: string, options?: Record<string, unknown>) => string) {
  if (failure instanceof ApiError) {
    // The server answers a version mismatch with 409 STALE_DATA (OPTIMISTIC_LOCK kept for older builds): MSG-AC-09.
    if (failure.code === 'STALE_DATA' || failure.code === 'OPTIMISTIC_LOCK') return t('actions.stale')
    if (failure.code === 'DEALER_STATUS_NOT_ALLOWED' || failure.code === 'RESOURCE_NOT_FOUND') return t('actions.notEditable')
    return failure.message
  }
  return t('actions.error')
}

/**
 * Update Dealer Credit Terms (AC-03 bản 15; GBR-AC-04), Active dealer only: new credit limit (whole VND, MIN…MAX_CREDIT_LIMIT)
 * and/or payment term (1–365, empty = default), reason ≤ 500. Preview of the available credit and credit status; a limit
 * below the current debt warns (MSG-AC-02) without blocking; confirmation MSG-AC-01 before saving.
 */
export function UpdateCreditTermsDialog({ dealer, onClose, onDone = onClose }: { dealer: DealerDetailResponse; onClose: () => void; onDone?: () => void }) {
  const { t } = useTranslation('dealer'); const { t: tc } = useTranslation(); const { t: tf } = useTranslation('finance')
  const update = useUpdateCreditTerms(dealer.id)
  // Version of the dealer the form was opened on: a refetch of the detail while the form is open must not refresh it,
  // otherwise a change by another user would be overwritten instead of answering MSG-AC-09.
  const [openedVersion] = useState(dealer.version)
  const [limit, setLimit] = useState(String(dealer.creditLimit))
  const [term, setTerm] = useState(dealer.paymentTermDays == null ? '' : String(dealer.paymentTermDays))
  const [debtNote, setDebtNote] = useState(dealer.debtNote ?? '')
  const [reason, setReason] = useState('')
  const [showErrors, setShowErrors] = useState(false)
  const [confirming, setConfirming] = useState(false)
  const [banner, setBanner] = useState<string | null>(null)
  const min = creditLimitMin(); const max = creditLimitMax()
  const limitValue = /^\d+$/.test(limit.trim()) ? Number(limit.trim()) : NaN
  const termValue = term.trim() === '' ? null : /^\d+$/.test(term.trim()) ? Number(term.trim()) : NaN
  const errors = {
    limit: !limit.trim() ? tc('validation.required', { field: t('actions.newLimit') }) : Number.isNaN(limitValue) ? t('actions.wholeNumber')
      : limitValue < min || limitValue > max ? t('actions.limitRange', { min: formatCurrency(min), max: formatCurrency(max) })
        : limitValue === dealer.creditLimit && termValue === (dealer.paymentTermDays ?? null)
          && debtNote.trim() === (dealer.debtNote ?? '') ? t('actions.unchanged') : null,
    term: Number.isNaN(termValue) || (termValue !== null && (termValue < PAYMENT_TERM_MIN || termValue > PAYMENT_TERM_MAX)) ? t('actions.termRange', { min: PAYMENT_TERM_MIN, max: PAYMENT_TERM_MAX }) : null,
    reason: !reason.trim() ? tc('validation.required', { field: t('actions.reason') }) : reason.length > FINANCE_REASON_MAX ? tc('validation.max', { max: FINANCE_REASON_MAX }) : null,
  }
  const valid = !errors.limit && !errors.term && !errors.reason
  const previewLimit = Number.isNaN(limitValue) ? dealer.creditLimit : limitValue
  const available = previewLimit - dealer.creditUsed
  const status = creditStatusOf(dealer.creditUsed, previewLimit)
  const save = () => update.mutate({ creditLimit: limitValue, paymentTermDays: termValue, debtNote: debtNote.trim(), reason: reason.trim(), version: openedVersion }, {
    onSuccess: result => {
      // MSG-AC-03, plus MSG-AC-42 when the higher limit released held orders (UC-AC-03 step 7.1, GBR-AC-16).
      const released = result.releasedOrderCodes ?? []
      const message = [t('actions.termsDone', { dealer: dealer.dealerName }),
        released.length > 0 ? tf('reconcile.heldOrdersReleased', { count: released.length, dealer: dealer.dealerName, codes: released.join(', ') }) : null]
        .filter(Boolean).join(' ')
      showFeedback({ key: `terms:${dealer.id}`, status: 'success', message }); onDone()
    },
    onError: failure => { setConfirming(false); setBanner(failureMessage(failure, t)) },
  })
  const dirty = limit !== String(dealer.creditLimit) || term !== (dealer.paymentTermDays == null ? '' : String(dealer.paymentTermDays))
    || debtNote !== (dealer.debtNote ?? '') || reason !== ''

  return <AppModal open onClose={() => { if (!update.isPending) onClose() }} title={t('actions.termsTitle')} form dismissible busy={update.isPending} dirty={dirty}
    discardMessage={t('actions.discardChanges')}>
    <Banner message={banner} />
    {!confirming ? <>
      <DescriptionList columns={3} className="mb-4">
        <DescriptionItem label={t('staff.columns.code')}><span className="tabular-nums">{dealer.dealerCode}</span><span className="block">{dealer.dealerName}</span></DescriptionItem>
        <DescriptionItem label={t('credit.limit')}><span className="tabular-nums">{formatCurrency(dealer.creditLimit)}</span></DescriptionItem>
        <DescriptionItem label={t('credit.debt')}><span className="tabular-nums">{formatCurrency(dealer.currentDebt)}</span></DescriptionItem>
        <DescriptionItem label={t('staff.creditUsed')}><span className="tabular-nums">{formatCurrency(dealer.creditUsed)}</span></DescriptionItem>
        <DescriptionItem label={t('credit.available')}><span className="tabular-nums">{formatCurrency(dealer.availableCredit)}</span></DescriptionItem>
        <DescriptionItem label={t('staff.paymentTerm')}>{dealer.paymentTermDays == null ? t('staff.defaultTerm', { days: defaultPaymentTermDays() }) : t('staff.days', { count: dealer.paymentTermDays })}</DescriptionItem>
      </DescriptionList>
      <div className="grid gap-4 sm:grid-cols-2">
        <TextInput label={t('actions.newLimit')} value={limit} isRequired inputMode="numeric" error={errors.limit} forceError={showErrors} onChange={setLimit} />
        <TextInput label={t('actions.newTerm')} value={term} inputMode="numeric" placeholder={t('actions.termDefault', { days: defaultPaymentTermDays() })} error={errors.term} forceError={showErrors} onChange={setTerm} />
      </div>
      <p className="mt-2 text-xs text-muted-foreground">{t('actions.termsHint')}</p>
      <div className="mt-4"><TextInput label={t('actions.debtNote')} value={debtNote} multiline maxLength={500} onChange={setDebtNote} /></div>
      <div className="mt-4 rounded-[9px] border border-separator p-3 text-sm">
        <span className="font-semibold">{t('actions.preview')}</span>
        <span className="ml-2 tabular-nums">{t('credit.available')}: <strong className={available < 0 ? 'text-danger' : 'text-foreground'}>{formatCurrency(available)}</strong></span>
        <span className="ml-3 inline-flex align-middle"><CreditStatusBadge status={status} /></span>
      </div>
      {!Number.isNaN(limitValue) && limitValue < dealer.currentDebt && <div className="mt-3"><Banner status="warning" message={t('actions.belowDebt', { debt: formatCurrency(dealer.currentDebt) })} /></div>}
      <div className="mt-4"><TextInput label={t('actions.reason')} value={reason} isRequired multiline maxLength={FINANCE_REASON_MAX} error={errors.reason} forceError={showErrors} onChange={setReason} /></div>
      <div className="mt-6 flex justify-end gap-3">
        {/* X, backdrop and Close share one Cancel path: MSG-AC-08 when data was entered (UC-AC-03 / 04 Alt Cancel). */}
        <DialogCancelButton>{tc('close')}</DialogCancelButton>
        <Button variant="primary" onPress={() => { setShowErrors(true); if (valid) setConfirming(true) }}>{t('actions.save')}</Button>
      </div>
    </> : <>
      <p className="text-sm leading-relaxed">{t('actions.termsConfirm', { dealer: dealer.dealerName, old: formatCurrency(dealer.creditLimit), new: formatCurrency(limitValue) })}</p>
      <div className="mt-6 flex justify-end gap-3">
        <Button variant="outline" isDisabled={update.isPending} onPress={() => setConfirming(false)}>{t('actions.back')}</Button>
        <Button variant="primary" isPending={update.isPending} onPress={save}>{t('actions.save')}</Button>
      </div>
    </>}
  </AppModal>
}

/**
 * Reassign Sales in Charge (AC-04 bản 15; GBR-AC-05), Active or Pending Approval dealer: new Sales (active, Sales role, not
 * the current one), reason ≤ 255 (sales_assignment.reason). Pending payments / credit requests warn (MSG-AC-34) without
 * blocking; confirmation MSG-AC-05 before saving.
 */
export function ReassignSalesDialog({ dealer, openOrders, onClose, onDone = onClose }: { dealer: DealerDetailResponse; openOrders: number | null; onClose: () => void; onDone?: () => void }) {
  const { t } = useTranslation('dealer'); const { t: tc } = useTranslation()
  const reassign = useReassignSales(dealer.id)
  // Dealer version and current Sales assignment when the form opened (UC-AC-04): kept even if the detail is reloaded meanwhile.
  const [opened] = useState(() => ({ version: dealer.version,
    assignmentId: dealer.salesAssignments.find(row => row.endedAt === null)?.id ?? null }))
  const sales = useActiveSales(true)
  const pending = useDealerPendingItems(dealer.id, true)
  const [salesId, setSalesId] = useState('')
  const [reason, setReason] = useState('')
  const [showErrors, setShowErrors] = useState(false)
  const [confirming, setConfirming] = useState(false)
  const [banner, setBanner] = useState<string | null>(null)
  const current = dealer.salesAssignments.find(row => row.endedAt === null)
  const options = (sales.data?.content ?? []).filter(row => row.id !== dealer.salesEmployeeId)
    .map(row => ({ id: String(row.id), label: row.salesCode ? `${row.fullName} (${row.salesCode})` : row.fullName }))
  const chosen = options.find(row => row.id === salesId)
  const errors = {
    sales: !salesId ? tc('validation.required', { field: t('actions.newSales') }) : null,
    reason: !reason.trim() ? tc('validation.required', { field: t('actions.reason') }) : reason.length > SALES_REASSIGN_REASON_MAX ? tc('validation.max', { max: SALES_REASSIGN_REASON_MAX }) : null,
  }
  const save = () => reassign.mutate({ salesEmployeeId: Number(salesId), reason: reason.trim(), version: opened.version, currentAssignmentId: opened.assignmentId }, {
    onSuccess: () => { showFeedback({ key: `reassign:${dealer.id}`, status: 'success', message: t('actions.reassignDone', { sales: chosen?.label ?? '', dealer: dealer.dealerName }) }); onDone() },
    onError: failure => { setConfirming(false); setBanner(failureMessage(failure, t)) },
  })
  const items = pending.data
  return <AppModal open onClose={() => { if (!reassign.isPending) onClose() }} title={t('actions.reassignTitle')} form dismissible busy={reassign.isPending} dirty={salesId !== '' || reason !== ''}
    discardMessage={t('actions.discardChanges')}>
    <Banner message={banner} />
    {!confirming ? <>
      <DescriptionList columns={3} className="mb-4">
        <DescriptionItem label={t('staff.columns.code')}><span className="tabular-nums">{dealer.dealerCode}</span><span className="block">{dealer.dealerName}</span></DescriptionItem>
        <DescriptionItem label={t('actions.currentSales')}>{dealer.salesName ?? '-'}<span className="block tabular-nums text-muted-foreground">{t('actions.since', { at: formatDateTime(current?.startedAt) })}</span></DescriptionItem>
        <DescriptionItem label={t('actions.pendingItems')}><span className="tabular-nums">{t('actions.pendingSummary', { orders: openOrders ?? '-', payments: items?.pendingPayments ?? '-', credits: items?.pendingCredits ?? '-' })}</span></DescriptionItem>
      </DescriptionList>
      {items && items.pendingPayments + items.pendingCredits > 0 && <Banner status="warning" message={t('actions.pendingWarning', { dealer: dealer.dealerName, payments: items.pendingPayments, credits: items.pendingCredits })} />}
      <SelectField label={t('actions.newSales')} value={salesId} options={options} isRequired placeholder={t('actions.chooseSales')} error={showErrors ? errors.sales : null} onChange={setSalesId} />
      <div className="mt-4"><TextInput label={t('actions.reason')} value={reason} isRequired multiline maxLength={SALES_REASSIGN_REASON_MAX} error={errors.reason} forceError={showErrors} onChange={setReason} /></div>
      <div className="mt-6 flex justify-end gap-3">
        {/* X, backdrop and Close share one Cancel path: MSG-AC-08 when data was entered (UC-AC-03 / 04 Alt Cancel). */}
        <DialogCancelButton>{tc('close')}</DialogCancelButton>
        <Button variant="primary" onPress={() => { setShowErrors(true); if (!errors.sales && !errors.reason) setConfirming(true) }}>{t('actions.save')}</Button>
      </div>
    </> : <>
      <p className="text-sm leading-relaxed">{t('actions.reassignConfirm', { dealer: dealer.dealerName, old: dealer.salesName ?? '-', new: chosen?.label ?? '' })}</p>
      <div className="mt-6 flex justify-end gap-3">
        <Button variant="outline" isDisabled={reassign.isPending} onPress={() => setConfirming(false)}>{t('actions.back')}</Button>
        <Button variant="primary" isPending={reassign.isPending} onPress={save}>{t('actions.save')}</Button>
      </div>
    </>}
  </AppModal>
}
