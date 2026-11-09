import { PlayCircle, TriangleAlert } from 'lucide-react'
import { useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import type { WarrantyMedia, WarrantyRequestDetail } from '@/types/warranty'
import { formatDate, formatDateTime } from '@/utils/format'
import { ProcessingStatusBadge } from './ProcessingStatusBadge'

const signed = (value: number | null) => value === null ? '—' : `${value > 0 ? '+' : ''}${value.toFixed(2)}`

function Field({ label, children }: { label: string; children: ReactNode }) {
  return <div className="min-w-0"><dt className="text-xs text-muted-foreground">{label}</dt><dd className="mt-0.5 text-sm">{children}</dd></div>
}

/**
 * Read-only part of the Decide / Release dialogs: original order, item, defective eyes, defect group, description,
 * photos / videos, QC conclusion, old lens status and the repeat-claim warning with earlier requests on the same
 * item and eye. No price, discount or dealer / branch name (file 00 §2).
 */
export function WarrantyRequestSummary({ request }: { request: WarrantyRequestDetail }) {
  const { t } = useTranslation('warranty')
  const [opened, setOpened] = useState<WarrantyMedia | null>(null)
  return <div className="grid gap-5">
    {request.repeatClaim && <div className="rounded-md border border-danger/40 p-3 text-sm">
      <p className="flex items-center gap-2 font-medium text-danger"><TriangleAlert size={16} aria-hidden="true" />{t('summary.repeatClaim')}</p>
      {request.previousRequests.length > 0 && <ul className="mt-2 grid gap-1">
        {request.previousRequests.map(previous => <li key={previous.requestCode} className="flex flex-wrap items-center gap-2">
          <span className="font-medium">{previous.requestCode}</span>
          <span>{previous.eyes.join(' + ')}</span>
          <ProcessingStatusBadge status={previous.processingStatus} />
          {previous.decidedAt && <span className="text-xs text-muted-foreground">{formatDateTime(previous.decidedAt)}</span>}
        </li>)}
      </ul>}
    </div>}

    <dl className="grid grid-cols-2 gap-x-4 gap-y-3 sm:grid-cols-3">
      <Field label={t('summary.ticket')}>{request.ticketCode} · {request.requestCode}</Field>
      <Field label={t('summary.order')}>{request.orderCode}</Field>
      <Field label={t('summary.item')}>{request.itemLabel}</Field>
      <Field label={t('summary.defectEyes')}>{request.defectEyes.map(eye => t(`eyes.${eye}`)).join(', ')}</Field>
      <Field label={t('summary.defectGroup')}>{request.defectGroup}</Field>
      <Field label={t('summary.oldLens')}>{t(`oldLens.${request.oldLensStatus}`)}</Field>
      <Field label={t('summary.originalJob')}><span className="tabular-nums">{request.originalJobNumber}</span> · {formatDate(request.jobRecordedAt)}</Field>
      <Field label={t('summary.status')}><ProcessingStatusBadge status={request.processingStatus} /></Field>
    </dl>

    <div className="overflow-x-auto rounded-md border border-border">
      <table className="min-w-full text-sm tabular-nums">
        <thead className="bg-background text-muted-foreground"><tr>
          {(['eye', 'sph', 'cyl', 'axis', 'add'] as const).map(column => <th key={column} scope="col" className="px-3 py-2 text-left font-medium">{t(`eye.${column}`, { ns: 'production' })}</th>)}
        </tr></thead>
        <tbody>{request.prescription.map(eye => <tr key={eye.eye} className={`border-t border-border ${request.defectEyes.includes(eye.eye) ? 'bg-warning/10' : ''}`}>
          <th scope="row" className="px-3 py-2 text-left font-medium">{eye.eye}</th>
          <td className="px-3 py-2">{signed(eye.sph)}</td><td className="px-3 py-2">{signed(eye.cyl)}</td>
          <td className="px-3 py-2">{eye.axis ?? '—'}</td><td className="px-3 py-2">{signed(eye.add)}</td>
        </tr>)}</tbody>
      </table>
    </div>

    <Field label={t('summary.description')}><p className="whitespace-pre-line">{request.description}</p></Field>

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

    {request.qc && <div className="rounded-md border border-border p-3">
      <p className="mb-2 text-sm font-medium">{t('summary.qcConclusion')}</p>
      <dl className="grid grid-cols-2 gap-x-4 gap-y-3 sm:grid-cols-3">
        <Field label={t('summary.fault')}>{t(`fault.${request.qc.faultAttribution}`)}</Field>
        <Field label={t('summary.recommended')}>{t(`result.${request.qc.recommendedResult}`)}</Field>
        <Field label={t('summary.verified')}>{request.qc.verifiedBy} · {formatDateTime(request.qc.verifiedAt)}</Field>
        {request.qc.measurements && <Field label={t('summary.measurements')}>{request.qc.measurements}</Field>}
        {request.qc.note && <Field label={t('summary.qcNote')}>{request.qc.note}</Field>}
      </dl>
    </div>}

    <AppModal size="lg" open={!!opened} onClose={() => setOpened(null)} title={t('summary.mediaTitle')}>
      {opened && (opened.type === 'IMAGE'
        ? <img src={opened.url} alt={t('summary.mediaTitle')} className="max-h-[70svh] w-full rounded-md object-contain" />
        : <video src={opened.url} controls className="max-h-[70svh] w-full rounded-md" />)}
    </AppModal>
  </div>
}
