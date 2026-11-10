import { Button, FieldError, Input, Label, TextField } from '@heroui/react'
import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { DetailPanel } from '@/components/common/DetailPanel'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import type { PricingType, WarrantyRequestDetail } from '@/types/warranty'
import { formatCurrency, formatDateTime } from '@/utils/format'
import { ChoiceCards } from '@/domains/warranty/components/ChoiceCards'
import { canRecordDealerResponse, quoteErrors, quoteFinalAmount, type QuoteForm } from '@/domains/warranty/constants/warrantyPolicy'
import { useDealerResponse, useQuoteWarranty } from '@/domains/warranty/hooks/useWarrantyRequests'

const conflict = (error: unknown) => error instanceof ApiError && error.status === 409

/**
 * UC-CS-14 Process Chargeable Rework: CS sets the price per eye (standard, or preferential for the Director to approve),
 * then records the dealer's answer on the final price. Agreed → the Lab Leader may release; Declined → CLOSED.
 * Price amounts appear only here for CS; other CS screens show no prices.
 */
export function ChargeableReworkDialog({ request, open, onClose }: { request: WarrantyRequestDetail; open: boolean; onClose: () => void }) {
  const { t } = useTranslation('warranty')
  return <DetailPanel size="lg" open={open} onClose={onClose} title={t('quote.title')}>
    {open && <div className="grid gap-6">
      <QuoteSection key={request.quote?.quotedAt ?? 'new'} request={request} />
      <DealerSection request={request} onDone={onClose} />
    </div>}
  </DetailPanel>
}

function QuoteSection({ request }: { request: WarrantyRequestDetail }) {
  const { t } = useTranslation('warranty')
  const errorMessage = useApiErrorMessage()
  const save = useQuoteWarranty()
  const basis = request.quoteBasis
  const current = request.quote
  const [form, setForm] = useState<QuoteForm>({
    pricingType: current?.pricingType ?? null,
    preferentialBy: current?.discountPercent === null && current?.pricingType === 'PREFERENTIAL' ? 'AMOUNT' : 'PERCENT',
    discountPercent: current?.discountPercent?.toString() ?? '',
    finalAmount: current?.pricingType === 'PREFERENTIAL' && current.discountPercent === null ? String(current.finalAmount) : '',
  })
  const [submitted, setSubmitted] = useState(false)
  if (!basis) return <p className="text-sm text-muted-foreground">{t('quote.noBasis')}</p>
  const errors = quoteErrors(form, basis.standardTotal)
  const final = quoteFinalAmount(form, basis.standardTotal)
  const show = (key: keyof typeof errors) => (submitted && errors[key] ? t(errors[key] as string) : null)

  const submit = (event: FormEvent) => {
    event.preventDefault()
    setSubmitted(true)
    if (!form.pricingType || Object.keys(errors).length) return
    save.mutate({
      requestId: request.id, pricingType: form.pricingType,
      ...(form.pricingType === 'PREFERENTIAL' && (form.preferentialBy === 'PERCENT' ? { discountPercent: Number(form.discountPercent) } : { finalAmount: Number(form.finalAmount) })),
    }, {
      onSuccess: () => showFeedback({ key: `warranty-quote-${request.id}-${Date.now()}`, status: 'success', message: t('saved') }),
      onError: error => { if (conflict(error)) showFeedback({ key: `warranty-quote-conflict-${Date.now()}`, status: 'danger', message: errorMessage(error) }) },
    })
  }

  return <form onSubmit={submit} noValidate className="grid gap-5">
    {save.error && !conflict(save.error) && <FeedbackNotice status="danger" message={errorMessage(save.error)} eventKey={save.failureCount} />}
    <div className="overflow-x-auto rounded-md border border-border">
      <table className="min-w-full text-sm tabular-nums">
        <thead className="bg-background text-muted-foreground"><tr>
          <th scope="col" className="px-3 py-2 text-left font-medium">{t('quote.eye')}</th>
          <th scope="col" className="px-3 py-2 text-right font-medium">{t('quote.standardPrice')}</th>
        </tr></thead>
        <tbody>
          {basis.eyes.map(eye => <tr key={eye.eye} className="border-t border-border"><td className="px-3 py-2">{t(`eyes.${eye.eye}`)}</td><td className="px-3 py-2 text-right">{formatCurrency(eye.standardPrice)}</td></tr>)}
          <tr className="border-t border-border font-medium"><td className="px-3 py-2">{t('quote.standardTotal')}</td><td className="px-3 py-2 text-right">{formatCurrency(basis.standardTotal)}</td></tr>
        </tbody>
      </table>
    </div>

    <ChoiceCards<PricingType> legend={t('quote.method')} required columns={2} value={form.pricingType} disabled={save.isPending} error={show('pricingType')}
      onChange={pricingType => setForm(value => ({ ...value, pricingType }))}
      choices={(['STANDARD', 'PREFERENTIAL'] as const).map(value => ({ value, label: t(`pricing.${value}`), hint: t(`quote.methodHint.${value}`) }))} />

    {form.pricingType === 'PREFERENTIAL' && <div className="grid gap-3">
      <ChoiceCards<QuoteForm['preferentialBy']> legend={t('quote.preferentialBy')} columns={2} value={form.preferentialBy} disabled={save.isPending}
        onChange={preferentialBy => setForm(value => ({ ...value, preferentialBy }))}
        choices={[{ value: 'PERCENT', label: t('quote.byPercent') }, { value: 'AMOUNT', label: t('quote.byAmount') }]} />
      {form.preferentialBy === 'PERCENT'
        ? <TextField className="w-full max-w-xs gap-2" isInvalid={!!show('value')} isDisabled={save.isPending} validationBehavior="aria"
          value={form.discountPercent} onChange={discountPercent => setForm(value => ({ ...value, discountPercent }))}>
          <Label className="text-sm font-medium">{t('quote.discountPercent')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></Label>
          <Input inputMode="decimal" maxLength={5} className="tabular-nums" />
          {show('value') && <FieldError>{show('value')}</FieldError>}
        </TextField>
        : <TextField className="w-full max-w-xs gap-2" isInvalid={!!show('value')} isDisabled={save.isPending} validationBehavior="aria"
          value={form.finalAmount} onChange={finalAmount => setForm(value => ({ ...value, finalAmount: finalAmount.replace(/\D/g, '') }))}>
          <Label className="text-sm font-medium">{t('quote.finalAmount')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></Label>
          <Input inputMode="numeric" maxLength={12} className="tabular-nums" />
          {show('value') && <FieldError>{show('value')}</FieldError>}
        </TextField>}
      <p className="text-xs text-muted-foreground">{t('quote.preferentialNote')}</p>
    </div>}

    <div className="flex flex-wrap items-center justify-between gap-3 rounded-md border border-border p-3 text-sm">
      <span>{t('quote.final')}: <strong className="tabular-nums">{final === null ? '—' : formatCurrency(final)}</strong></span>
      {current && <span className="text-xs text-muted-foreground">{t('quote.lastSaved', { by: current.quotedBy, at: formatDateTime(current.quotedAt) })}</span>}
    </div>
    {current && request.dealerResponse === 'AGREED' && <p className="text-xs text-warning">{t('quote.revisionNote')}</p>}
    <div className="flex justify-end">
      <Button type="submit" variant="primary" isPending={save.isPending}>{t('quote.save')}</Button>
    </div>
  </form>
}

function DealerSection({ request, onDone }: { request: WarrantyRequestDetail; onDone: () => void }) {
  const { t } = useTranslation('warranty')
  const errorMessage = useApiErrorMessage()
  const respond = useDealerResponse()
  const [declining, setDeclining] = useState(false)
  const quote = request.quote
  const allowed = canRecordDealerResponse(request)

  const send = (response: 'AGREED' | 'DECLINED') => respond.mutate({ requestId: request.id, response }, {
    onSuccess: () => { showFeedback({ key: `warranty-dealer-${request.id}-${Date.now()}`, status: 'success', message: t('saved') }); onDone() },
    onError: error => { if (conflict(error)) showFeedback({ key: `warranty-dealer-conflict-${Date.now()}`, status: 'danger', message: errorMessage(error) }) },
  })

  return <section className="grid gap-3 border-t border-border pt-5" aria-label={t('quote.dealerTitle')}>
    <p className="text-sm font-medium">{t('quote.dealerTitle')}</p>
    {quote && <dl className="grid grid-cols-2 gap-x-4 gap-y-3 text-sm sm:grid-cols-4">
      <div><dt className="text-xs text-muted-foreground">{t('quote.method')}</dt><dd className="mt-0.5">{t(`pricing.${quote.pricingType}`)}</dd></div>
      <div><dt className="text-xs text-muted-foreground">{t('quote.final')}</dt><dd className="mt-0.5 tabular-nums">{formatCurrency(quote.finalAmount)}</dd></div>
      {quote.preferentialApproval && <div><dt className="text-xs text-muted-foreground">{t('quote.approval')}</dt>
        <dd className="mt-0.5">{t(`preferential.${quote.preferentialApproval}`)}{quote.approvedBy && quote.approvedAt ? ` · ${quote.approvedBy}, ${formatDateTime(quote.approvedAt)}` : ''}</dd></div>}
      <div><dt className="text-xs text-muted-foreground">{t('release.dealer')}</dt><dd className="mt-0.5">{request.dealerResponse ? t(`dealerResponse.${request.dealerResponse}`) : '—'}</dd></div>
    </dl>}
    {respond.error && !conflict(respond.error) && <FeedbackNotice status="danger" message={errorMessage(respond.error)} eventKey={respond.failureCount} />}
    {!allowed ? <p className="text-sm text-muted-foreground">{t(quote ? 'quote.waitingApproval' : 'quote.saveFirst')}</p>
      : declining ? <div className="grid gap-3 rounded-md border border-danger/40 p-3">
        <p className="text-sm">{t('quote.declineConfirm')}</p>
        <div className="flex justify-end gap-3">
          <Button variant="outline" onPress={() => setDeclining(false)} isDisabled={respond.isPending}>{t('back')}</Button>
          <Button variant="danger" onPress={() => send('DECLINED')} isPending={respond.isPending}>{t('quote.declined')}</Button>
        </div>
      </div>
      : <div className="flex flex-wrap justify-end gap-3">
        <Button variant="outline" onPress={() => setDeclining(true)} isDisabled={respond.isPending}>{t('quote.declined')}</Button>
        <Button variant="primary" onPress={() => send('AGREED')} isPending={respond.isPending} isDisabled={request.dealerResponse === 'AGREED'}>{t('quote.agreed')}</Button>
      </div>}
  </section>
}
