import { PlayCircle, TriangleAlert } from 'lucide-react'
import { useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { DescriptionItem as Field } from '@/components/common/DescriptionList'
import { DetailGroup, DetailGroups, DetailRow, DetailRows } from '@/components/common/DetailGroups'
import { ReasonBlock } from '@/components/common/DetailLayout'
import { PowerTable } from '@/components/common/PowerTable'
import type { WarrantyMedia, WarrantyRequestDetail } from '@/types/warranty'
import { formatDate, formatDateTime } from '@/utils/format'
import { isWarrantyExpired } from '../constants/warrantyPolicy'
import { requestParties } from '../mappers/requestParties'
import { OldLensBadge, ProcessingStatusBadge, RequestStatusBadge } from './WarrantyStatusBadges'
import { DateTime } from '@/components/common/DateTime'

function Warning({ children }: { children: ReactNode }) {
  return <div role="status" className="rounded-md border border-danger/40 p-3 text-sm">
    <p className="flex items-start gap-2 font-medium text-danger"><TriangleAlert size={16} className="mt-0.5 shrink-0" aria-hidden="true" />{children}</p>
  </div>
}

/**
 * Read-only view of a warranty request, shared by CS, QC and the Lab Leader: warnings (repeat claim MSG-CS-01,
 * expired MSG-CS-02), original order and item, defective eyes, claim, photos / videos, CS reception, QC verification
 * and the Lab Leader decision. QC and the Lab Leader pass `hideParties`: no dealer, branch or submitter (file 00 §2).
 */
export function WarrantyRequestSummary({ request, hideParties = false }: { request: WarrantyRequestDetail; hideParties?: boolean }) {
  const { t } = useTranslation('warranty')
  const [opened, setOpened] = useState<WarrantyMedia | null>(null)
  const qc = request.qc
  const { dealer, submitter } = requestParties(request, hideParties)
  return <div className="grid gap-5">
    {request.repeatClaim && <Warning>
      <span className="grid gap-2">
        <span>{t('summary.repeatClaim')}</span>
        {(request.previousRequests ?? []).length > 0 && <ul className="grid gap-1 font-normal text-foreground">
          {(request.previousRequests ?? []).map(previous => <li key={previous.requestCode} className="flex flex-wrap items-center gap-2">
            <span className="font-medium">{previous.requestCode}</span>
            <span>{previous.eyes.join(' + ')}</span>
            <ProcessingStatusBadge status={previous.processingStatus} />
            {previous.decidedAt && <span className="text-xs text-muted-foreground"><DateTime value={previous.decidedAt} /></span>}
          </li>)}
        </ul>}
      </span>
    </Warning>}
    {isWarrantyExpired(request.warrantyValidUntil) && <Warning>{t('summary.expired', { date: formatDate(request.warrantyValidUntil) })}</Warning>}

    <DetailGroups>
      <DetailGroup title={t('summary.groups.ticket')}>
        <DetailRow label={t('summary.ticket')} numeric>{request.ticketCode} · {request.requestCode}</DetailRow>
        <DetailRow label={t('summary.order')} numeric>{request.orderCode}</DetailRow>
        {dealer && <DetailRow label={t('summary.dealer')}>{dealer}</DetailRow>}
        <DetailRow label={t('summary.originalJob')}><span className="tabular-nums">{request.originalJobNumber}</span> · {formatDate(request.jobRecordedAt)}</DetailRow>
        <DetailRow label={t('summary.validUntil')} numeric>{formatDate(request.warrantyValidUntil)}</DetailRow>
      </DetailGroup>
      <DetailGroup title={t('summary.groups.defect')}>
        <DetailRow label={t('summary.item')}>{request.itemLabel}</DetailRow>
        <DetailRow label={t('summary.defectEyes')}>{(request.defectEyes ?? []).map(eye => t(`eyes.${eye}`)).join(', ')}</DetailRow>
        <DetailRow label={t('summary.defectGroup')}>{t(`defectGroups.${request.defectGroup}`, { defaultValue: request.defectGroup || '-' })}</DetailRow>
        <DetailRow label={t('summary.oldLens')}><OldLensBadge status={request.oldLensStatus} /></DetailRow>
      </DetailGroup>
      <DetailGroup title={t('summary.groups.status')}>
        <DetailRow label={submitter ? t('summary.submitted') : t('summary.submittedAt')}>{submitter}<span className="block tabular-nums text-muted-foreground"><DateTime value={request.submittedAt} /></span></DetailRow>
        <DetailRow label={t('summary.requestStatus')}><RequestStatusBadge status={request.requestStatus} /></DetailRow>
        <DetailRow label={t('summary.status')}><ProcessingStatusBadge status={request.processingStatus} /></DetailRow>
      </DetailGroup>
    </DetailGroups>

    <PowerTable rows={request.prescription ?? []} highlight={request.defectEyes ?? []} />

    <div className="grid gap-2"><h4 className="detail-group__title">{t('summary.description')}</h4>
      <ReasonBlock empty="-" author={<>{submitter && `${submitter} · `}<DateTime value={request.submittedAt} /></>}>{request.description}</ReasonBlock></div>
    {(request.supplements ?? []).length > 0 && <Field label={t('summary.supplements')}>
      <ul className="grid gap-2">{(request.supplements ?? []).map(item => <li key={item.at}>
        <p className="whitespace-pre-line">{item.note}</p>
        <p className="text-xs text-muted-foreground">{item.by} · <DateTime value={item.at} /></p>
      </li>)}</ul>
    </Field>}

    <div>
      <p className="mb-2 text-xs text-muted-foreground">{t('summary.media')}</p>
      {(request.media ?? []).length === 0 ? <p className="text-sm text-muted-foreground">{t('summary.noMedia')}</p>
        : <ul className="flex flex-wrap gap-2">{(request.media ?? []).map((item, index) => <li key={item.id}>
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
    {request.physicalLensRequest && <Field label={request.physicalLensRequest.requestedBy
      ? t('summary.physicalLens', { by: request.physicalLensRequest.requestedBy, at: formatDateTime(request.physicalLensRequest.requestedAt) })
      : t('summary.physicalLensAt', { at: formatDateTime(request.physicalLensRequest.requestedAt) })}>
      {request.physicalLensRequest.reason}
    </Field>}

    {qc && <section className="grid gap-3 border-t border-border pt-4" aria-label={t('summary.qcConclusion')}>
      <p className="text-sm font-medium">{t('summary.qcConclusion')}</p>
      <DetailRows>
        {qc.inspectionMode && <DetailRow label={t('summary.inspection')}>{t(`inspectionMode.${qc.inspectionMode}`)}</DetailRow>}
        {qc.symptomGroup && <DetailRow label={t('summary.symptom')}>{t(`symptom.${qc.symptomGroup}`)}</DetailRow>}
        {qc.faultAttribution && <DetailRow label={t('summary.fault')}>{t(`fault.${qc.faultAttribution}`)}</DetailRow>}
        <DetailRow label={t('summary.qcResult')}>{t(`result.${qc.result}`)}</DetailRow>
        {qc.result !== 'REJECTED' && (qc.reworkEyes ?? []).length > 0 && <DetailRow label={t('summary.eyesToRework')}>{qc.reworkEyes.map(eye => t(`eyes.${eye}`)).join(', ') || '-'}</DetailRow>}
        <DetailRow label={t('summary.verified')}>{qc.verifiedBy}<span className="block tabular-nums text-muted-foreground"><DateTime value={qc.verifiedAt} /></span></DetailRow>
      </DetailRows>
      {(qc.measurements ?? []).length > 0 && <div><p className="mb-2 text-xs text-muted-foreground">{t('summary.measurements')}</p><PowerTable rows={qc.measurements} /></div>}
      <Field label={t('summary.conclusion')}><p className="whitespace-pre-line">{qc.conclusion}</p></Field>
      {qc.rejectReason && <Field label={t('summary.rejectReason')}><p className="whitespace-pre-line">{qc.rejectReason}</p></Field>}
    </section>}

    {request.closure && <p className="border-t border-border pt-4 text-sm">{t(`closure.${request.closure.outcome}`, { at: formatDateTime(request.closure.closedAt) })}</p>}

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
        <span className="text-xs text-muted-foreground">{entry.by} · <DateTime value={entry.at} /></span>
      </li>)}
    </ol>
  </section>
}
