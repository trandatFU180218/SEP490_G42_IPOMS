import { Button } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { DetailPanel } from '@/components/common/DetailPanel'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { StatusBadge } from '@/components/common/StatusBadge'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import type { WarrantyRequestDetail } from '@/types/warranty'
import { formatCurrency, formatDateTime } from '@/utils/format'
import { PREFERENTIAL_PRESENTATION, canRecordDealerResponse, canRecordStandardPrice } from '@/domains/warranty/constants/warrantyPolicy'
import { useDealerResponse, useQuoteWarranty } from '@/domains/warranty/hooks/useWarrantyRequests'

const conflict = (error: unknown) => error instanceof ApiError && error.status === 409

/**
 * UC-CS-14 Process Chargeable Rework: CS records the standard price of each eye to rework (price of that eye on the
 * original order), reads the preferential price proposed by Sales and its approval, then records the dealer's answer on
 * the final price. Agreed → the Lab Leader may release; Declined → CLOSED. CS never sets a preferential price (mục A3).
 */
export function ChargeableReworkDialog({ request, open, onClose }: { request: WarrantyRequestDetail; open: boolean; onClose: () => void }) {
  const { t } = useTranslation('warranty')
  return <DetailPanel size="lg" open={open} onClose={onClose} title={t('quote.title')}>
    {open && <div className="grid gap-6">
      <StandardPriceSection request={request} />
      <ProposalSection request={request} />
      <DealerSection request={request} onDone={onClose} />
    </div>}
  </DetailPanel>
}

function StandardPriceSection({ request }: { request: WarrantyRequestDetail }) {
  const { t } = useTranslation('warranty')
  const errorMessage = useApiErrorMessage()
  const save = useQuoteWarranty()
  const quote = request.quote
  const eyes = quote?.eyes ?? request.quoteBasis?.eyes
  const total = quote?.standardTotal ?? request.quoteBasis?.standardTotal
  if (!eyes || total === undefined) return <p className="text-sm text-muted-foreground">{t('quote.noBasis')}</p>

  const record = () => save.mutate({ requestId: request.id }, {
    onSuccess: () => showFeedback({ key: `warranty-quote-${request.id}-${Date.now()}`, status: 'success', message: t('saved') }),
    onError: error => { if (conflict(error)) showFeedback({ key: `warranty-quote-conflict-${Date.now()}`, status: 'danger', message: errorMessage(error) }) },
  })

  return <section className="grid gap-3" aria-label={t('quote.standardTitle')}>
    <p className="text-sm font-medium">{t('quote.standardTitle')}</p>
    {save.error && !conflict(save.error) && <FeedbackNotice status="danger" message={errorMessage(save.error)} eventKey={save.failureCount} />}
    <div className="overflow-x-auto rounded-md border border-border">
      <table className="table-banded min-w-full text-sm tabular-nums">
        <thead className="bg-background text-muted-foreground"><tr>
          <th scope="col" className="px-3 py-2 text-left font-medium">{t('quote.eye')}</th>
          <th scope="col" className="px-3 py-2 text-right font-medium">{t('quote.standardPrice')}</th>
        </tr></thead>
        <tbody>
          {eyes.map(eye => <tr key={eye.eye} className="border-t border-border"><td className="px-3 py-2">{t(`eyes.${eye.eye}`)}</td><td className="px-3 py-2 text-right">{formatCurrency(eye.standardPrice)}</td></tr>)}
          <tr className="border-t border-border font-medium"><td className="px-3 py-2">{t('quote.standardTotal')}</td><td className="px-3 py-2 text-right">{formatCurrency(total)}</td></tr>
        </tbody>
      </table>
    </div>
    <p className="text-xs text-muted-foreground">{t('quote.standardNote')}</p>
    {quote ? <p className="text-xs text-muted-foreground">{t('quote.recordedBy', { by: quote.quotedBy, at: formatDateTime(quote.quotedAt) })}</p>
      : canRecordStandardPrice(request) && <div className="flex justify-end">
        <Button variant="primary" isPending={save.isPending} onPress={record}>{t('quote.recordStandard')}</Button>
      </div>}
  </section>
}

/** Preferential price proposed by Sales (read-only for CS) and who approved it. */
function ProposalSection({ request }: { request: WarrantyRequestDetail }) {
  const { t } = useTranslation('warranty')
  const proposal = request.preferentialProposal
  return <section className="grid gap-3 border-t border-border pt-5" aria-label={t('quote.proposalTitle')}>
    <p className="text-sm font-medium">{t('quote.proposalTitle')}</p>
    {!proposal ? <p className="text-sm text-muted-foreground">{t('quote.proposalNone')}</p> : <>
      <DescriptionList columns={3}>
        <DescriptionItem label={t('quote.proposedAmount')}>
          <span className="tabular-nums">{formatCurrency(proposal.proposedAmount)}</span>
          {proposal.discountPercent !== null && <span className="text-muted-foreground"> · {t('quote.discount', { percent: proposal.discountPercent })}</span>}
        </DescriptionItem>
        <DescriptionItem label={t('quote.proposedBy')}>{proposal.proposedBy} · {formatDateTime(proposal.proposedAt)}</DescriptionItem>
        <DescriptionItem label={t('quote.approval')}>
          <StatusBadge tone={PREFERENTIAL_PRESENTATION[proposal.approval].tone}>{t(PREFERENTIAL_PRESENTATION[proposal.approval].labelKey)}</StatusBadge>
          {proposal.approvedBy && proposal.approvedAt && <span className="mt-1 block text-xs text-muted-foreground">{proposal.approvedBy} · {formatDateTime(proposal.approvedAt)}</span>}
        </DescriptionItem>
      </DescriptionList>
      {proposal.approval === 'REJECTED' && <p className="text-xs text-muted-foreground">{t('quote.rejectedFallback')}</p>}
    </>}
  </section>
}

function DealerSection({ request, onDone }: { request: WarrantyRequestDetail; onDone: () => void }) {
  const { t } = useTranslation('warranty')
  const errorMessage = useApiErrorMessage()
  const respond = useDealerResponse()
  const [declining, setDeclining] = useState(false)
  const allowed = canRecordDealerResponse(request)

  const send = (response: 'AGREED' | 'DECLINED') => respond.mutate({ requestId: request.id, response }, {
    onSuccess: () => { showFeedback({ key: `warranty-dealer-${request.id}-${Date.now()}`, status: 'success', message: t('saved') }); onDone() },
    onError: error => { if (conflict(error)) showFeedback({ key: `warranty-dealer-conflict-${Date.now()}`, status: 'danger', message: errorMessage(error) }) },
  })

  return <section className="grid gap-3 border-t border-border pt-5" aria-label={t('quote.dealerTitle')}>
    <p className="text-sm font-medium">{t('quote.dealerTitle')}</p>
    <DescriptionList columns={2}>
      <DescriptionItem label={t('quote.final')}><span className="tabular-nums font-medium">{request.finalAmount === null ? '-' : formatCurrency(request.finalAmount)}</span></DescriptionItem>
      <DescriptionItem label={t('release.dealer')}>{request.dealerResponse ? t(`dealerResponse.${request.dealerResponse}`) : '-'}</DescriptionItem>
    </DescriptionList>
    {respond.error && !conflict(respond.error) && <FeedbackNotice status="danger" message={errorMessage(respond.error)} eventKey={respond.failureCount} />}
    {!allowed ? <p className="text-sm text-muted-foreground">{t(request.quote ? 'quote.waitingApproval' : 'quote.saveFirst')}</p>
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
