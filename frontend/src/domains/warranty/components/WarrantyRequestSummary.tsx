import { PlayCircle, TriangleAlert } from 'lucide-react'
import { useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { DescriptionItem as Field, DescriptionList } from '@/components/common/DescriptionList'
import { PowerTable } from '@/components/common/PowerTable'
import type { WarrantyMedia, WarrantyRequestDetail } from '@/types/warranty'
import { formatDate, formatDateTime } from '@/utils/format'
import { isWarrantyExpired } from '../constants/warrantyPolicy'
import { OldLensBadge, ProcessingStatusBadge, RequestStatusBadge } from './WarrantyStatusBadges'

function Warning({ children }: { children: ReactNode }) {
  return <div role="status" className="rounded-md border border-danger/40 p-3 text-sm">
    <p className="flex items-start gap-2 font-medium text-danger"><TriangleAlert size={16} className="mt-0.5 shrink-0" aria-hidden="true" />{children}</p>
  </div>
}

/**
 * Read-only view of a warranty request, shared by CS, QC and the Lab Leader: warnings (repeat claim MSG-CS-01,
 * expired MSG-CS-02), original order and item, defective eyes, claim, photos / videos, CS reception, QC verification
 * and the Lab Leader decision. Dealer / branch names appear only when the server sends them (CS); factory roles never
 * get them (file 00 §2).
 */
export function WarrantyRequestSummary({ request }: { request: WarrantyRequestDetail }) {
  const { t } = useTranslation('warranty')
  const [opened, setOpened] = useState<WarrantyMedia | null>(null)
  const qc = request.qc
  return <div className="grid gap-5">
    {request.repeatClaim && <Warning>
      <span className="grid gap-2">
        <span>{t('summary.repeatClaim')}</span>
        {request.previousRequests.length > 0 && <ul className="grid gap-1 font-normal text-foreground">
          {request.previousRequests.map(previous => <li key={previous.requestCode} className="flex flex-wrap items-center gap-2">
            <span className="font-medium">{previous.requestCode}</span>
            <span>{previous.eyes.join(' + ')}</span>
            <ProcessingStatusBadge status={previous.processingStatus} />
            {previous.decidedAt && <span className="text-xs text-muted-foreground">{formatDateTime(previous.decidedAt)}</span>}
          </li>)}
        </ul>}
      </span>
    </Warning>}
    {isWarrantyExpired(request.warrantyValidUntil) && <Warning>{t('summary.expired', { date: formatDate(request.warrantyValidUntil) })}</Warning>}

    <DescriptionList columns={3}>
      <Field label={t('summary.ticket')}>{request.ticketCode} · {request.requestCode}</Field>
      <Field label={t('summary.order')}>{request.orderCode}</Field>
      {request.dealerName && <Field label={t('summary.dealer')}>{request.dealerName}{request.branchName ? ` · ${request.branchName}` : ''}</Field>}
      <Field label={t('summary.item')}>{request.itemLabel}</Field>
      <Field label={t('summary.defectEyes')}>{request.defectEyes.map(eye => t(`eyes.${eye}`)).join(', ')}</Field>
      <Field label={t('summary.defectGroup')}>{request.defectGroup}</Field>
      <Field label={t('summary.originalJob')}><span className="tabular-nums">{request.originalJobNumber}</span> · {formatDate(request.jobRecordedAt)}</Field>
      <Field label={t('summary.submitted')}>{request.submittedBy} · {formatDateTime(request.submittedAt)}</Field>
      <Field label={t('summary.validUntil')}>{formatDate(request.warrantyValidUntil)}</Field>
      <Field label={t('summary.requestStatus')}><RequestStatusBadge status={request.requestStatus} /></Field>
      <Field label={t('summary.status')}><ProcessingStatusBadge status={request.processingStatus} /></Field>
      <Field label={t('summary.oldLens')}><OldLensBadge status={request.oldLensStatus} /></Field>
    </DescriptionList>

    <PowerTable rows={request.prescription} highlight={request.defectEyes} />

    <Field label={t('summary.description')}><p className="whitespace-pre-line">{request.description}</p></Field>
    {request.supplements.length > 0 && <Field label={t('summary.supplements')}>
      <ul className="grid gap-2">{request.supplements.map(item => <li key={item.at}>
        <p className="whitespace-pre-line">{item.note}</p>
        <p className="text-xs text-muted-foreground">{item.by} · {formatDateTime(item.at)}</p>
      </li>)}</ul>
    </Field>}

    <div>
      <p className="mb-2 text-xs text-muted-foreground">{t('summary.media')}</p>
      {request.media.length === 0 ? <p className="text-sm text-muted-foreground">{t('summary.noMedia')}</p>
        : <ul className="flex flex-wrap gap-2">{request.media.map((item, index) => <li key={item.id}>
          <button type="button" onClick={() => setOpened(item)} aria-label={t('summary.openMedia', { number: index + 1 })}
            className="relative block size-20 overflow-hidden rounded-md border border-border bg-background">
            {item.type === 'IMAGE' ? <img src={item.url} alt="" className="size-full object-cover" />
              : <span className="flex size-full items-center justify-center"><PlayCircle size={28} aria-hidden="true" /></span>}
          </button>
        </li>)}</ul>}
    </div>

    {request.csReview?.result === 'REJECTED' && <Field label={t('summary.csRejected', { by: request.csReview.reviewedBy, at: formatDateTime(request.csReview.reviewedAt) })}>
      {request.csReview.reason}
    </Field>}
    {request.physicalLensRequest && <Field label={t('summary.physicalLens', { by: request.physicalLensRequest.requestedBy, at: formatDateTime(request.physicalLensRequest.requestedAt) })}>
      {request.physicalLensRequest.reason}
    </Field>}

    {qc && <section className="grid gap-3 rounded-lg border border-border bg-background/60 p-4" aria-label={t('summary.qcConclusion')}>
      <p className="text-sm font-medium">{t('summary.qcConclusion')}</p>
      <DescriptionList columns={3}>
        <Field label={t('summary.inspection')}>{t(`inspectionMode.${qc.inspectionMode}`)}</Field>
        <Field label={t('summary.symptom')}>{t(`symptom.${qc.symptomGroup}`)}</Field>
        <Field label={t('summary.fault')}>{t(`fault.${qc.faultAttribution}`)}</Field>
        <Field label={t('summary.recommended')}>{t(`result.${qc.recommendedResult}`)}</Field>
        <Field label={t('summary.verified')}>{qc.verifiedBy} · {formatDateTime(qc.verifiedAt)}</Field>
      </DescriptionList>
      {qc.measurements.length > 0 && <div><p className="mb-2 text-xs text-muted-foreground">{t('summary.measurements')}</p><PowerTable rows={qc.measurements} /></div>}
      <Field label={t('summary.conclusion')}><p className="whitespace-pre-line">{qc.conclusion}</p></Field>
    </section>}

    {request.decision && <section className="grid gap-3 rounded-lg border border-border bg-background/60 p-4" aria-label={t('summary.decision')}>
      <p className="text-sm font-medium">{t('summary.decision')}</p>
      <DescriptionList columns={3}>
        <Field label={t('summary.result')}>{t(`result.${request.decision.result}`)}</Field>
        <Field label={t('summary.eyesToRework')}>{(request.eyesToRework ?? []).map(eye => t(`eyes.${eye}`)).join(', ') || '—'}</Field>
        <Field label={t('summary.decided')}>{request.decision.decidedBy} · {formatDateTime(request.decision.decidedAt)}</Field>
        {request.decision.reason && <Field label={t('summary.reason')}>{request.decision.reason}</Field>}
        {request.decision.note && <Field label={t('summary.note')}>{request.decision.note}</Field>}
      </DescriptionList>
    </section>}

    {request.closure && <p className="rounded-lg border border-border bg-background/60 p-4 text-sm">{t(`closure.${request.closure.outcome}`, { at: formatDateTime(request.closure.closedAt) })}</p>}

    <AppModal size="lg" open={!!opened} onClose={() => setOpened(null)} title={t('summary.mediaTitle')}>
      {opened && (opened.type === 'IMAGE'
        ? <img src={opened.url} alt={t('summary.mediaTitle')} className="max-h-[70svh] w-full rounded-md object-contain" />
        : <video src={opened.url} controls className="max-h-[70svh] w-full rounded-md" />)}
    </AppModal>
  </div>
}

/** Who did what and when, newest first (request or ticket history). */
export function WarrantyHistory({ entries }: { entries: WarrantyRequestDetail['history'] }) {
  const { t } = useTranslation('warranty')
  if (!entries.length) return null
  return <section aria-label={t('history.title')}>
    <p className="mb-2 text-sm font-medium">{t('history.title')}</p>
    <ol className="grid gap-2 border-s border-border ps-4 text-sm">
      {entries.map((entry, index) => <li key={`${entry.at}-${index}`} className="grid">
        <span>{t(`history.${entry.action}`, { defaultValue: entry.action })}{entry.detail ? <span className="text-muted-foreground"> · {entry.detail}</span> : null}</span>
        <span className="text-xs text-muted-foreground">{entry.by} · {formatDateTime(entry.at)}</span>
      </li>)}
    </ol>
  </section>
}
