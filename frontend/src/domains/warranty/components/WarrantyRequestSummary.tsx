import { TriangleAlert } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import type { WarrantyRequestResponse } from '@/types/warranty'
import { formatDate, formatDateTime } from '@/utils/format'

const signed = (value: number | null) => value === null ? '—' : `${value > 0 ? '+' : ''}${value.toFixed(2)}`

function Field({ label, children }: { label: string; children: ReactNode }) {
  return <div className="min-w-0"><dt className="text-xs text-muted-foreground">{label}</dt><dd className="mt-0.5 text-sm">{children}</dd></div>
}

/** Read-only warranty request for the Lab Leader: prescription, original JOB, 1-month rule, QC conclusion. No price. */
export function WarrantyRequestSummary({ request }: { request: WarrantyRequestResponse }) {
  const { t } = useTranslation('warranty')
  return <div className="grid gap-5">
    {request.repeatClaim && <p className="flex items-center gap-2 rounded-md border border-danger/40 px-3 py-2 text-sm text-danger">
      <TriangleAlert size={16} aria-hidden="true" />{t('summary.repeatClaim', { status: t(`oldLens.${request.oldLensStatus}`) })}
    </p>}
    <dl className="grid grid-cols-2 gap-x-4 gap-y-3 sm:grid-cols-3">
      <Field label={t('summary.order')}>{request.orderCode}</Field>
      <Field label={t('summary.originalJob')}><span className="tabular-nums">{request.originalJobNumber}</span></Field>
      <Field label={t('summary.jobRecordedAt')}>{formatDate(request.jobRecordedAt)}</Field>
      <Field label={t('summary.lens')}>{request.lensName} · {request.coatingName}</Field>
      <Field label={t('summary.eye')}>{t(`eyes.${request.eye}`)}</Field>
      <Field label={t('summary.processing')}>{t(`processing.${request.processingStatus}`)}</Field>
      <Field label={t('summary.where')}>{t(request.withinOneMonth ? 'summary.sameOrder' : 'summary.newOrder', { code: request.orderCode })}</Field>
      <Field label={t('summary.oldLens')}>{t(`oldLens.${request.oldLensStatus}`)}</Field>
      {request.processingStatus === 'CHARGEABLE' && <Field label={t('summary.fee')}>{t(request.dealerAccepted ? 'summary.feeAccepted' : 'summary.feePending')}</Field>}
    </dl>
    <div className="overflow-x-auto rounded-md border border-border">
      <table className="min-w-full text-sm tabular-nums">
        <thead className="bg-background text-muted-foreground"><tr>
          {(['eye', 'sph', 'cyl', 'axis', 'add'] as const).map(column => <th key={column} scope="col" className="px-3 py-2 text-left font-medium">{t(`eye.${column}`, { ns: 'production' })}</th>)}
        </tr></thead>
        <tbody>{request.prescription.map(eye => <tr key={eye.eye} className="border-t border-border">
          <th scope="row" className="px-3 py-2 text-left font-medium">{eye.eye}</th>
          <td className="px-3 py-2">{signed(eye.sph)}</td><td className="px-3 py-2">{signed(eye.cyl)}</td>
          <td className="px-3 py-2">{eye.axis ?? '—'}</td><td className="px-3 py-2">{signed(eye.add)}</td>
        </tr>)}</tbody>
      </table>
    </div>
    <Field label={t('summary.claim')}><p className="whitespace-pre-line">{request.claimDescription}</p></Field>
    {request.qcConclusion && <Field label={t('summary.qc')}>
      {request.qcConclusion.defectCode} · {request.qcConclusion.note} ({request.qcConclusion.verifiedBy}, {formatDateTime(request.qcConclusion.verifiedAt)})
    </Field>}
    {request.decision?.reason && <Field label={t('summary.decisionReason')}>{request.decision.reason}</Field>}
    {request.release && <Field label={t('summary.released')}>
      {t('summary.releasedText', { order: request.release.orderCode, job: request.release.jobNumber, by: request.release.releasedBy, at: formatDateTime(request.release.releasedAt) })}
    </Field>}
  </div>
}
