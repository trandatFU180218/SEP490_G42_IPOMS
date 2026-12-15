import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import type { DefectReportDetailResponse } from '@/types/quality'
import { formatPrism, hasPrism } from '@/utils/prism'
import { defectSourceKey, dispositionDescriptionKey, dispositionLabelKey } from '../constants/disposition'
import { DefectPhotoGallery } from './DefectPhotoGallery'
import { DateTime } from '@/components/common/DateTime'

const signed = (value: number | null) => value === null ? '-' : `${value > 0 ? '+' : ''}${value.toFixed(2)}`

function Field({ label, children }: { label: string; children: ReactNode }) {
  return <div className="min-w-0"><dt className="text-xs text-muted-foreground">{label}</dt><dd className="mt-0.5 text-sm">{children}</dd></div>
}

/**
 * Read-only view of a defect report for the Lab Leader (UC-LL-04/06/08): prescription, JOB, blank, defect,
 * QC proposal and the decision once taken. Shows no price, dealer or customer data.
 */
export function DefectReportSummary({ report }: { report: DefectReportDetailResponse }) {
  const { t } = useTranslation('quality')
  const stage = (ref: { stageCode: string; stageName: string } | null) =>
    ref ? t(`stages.${ref.stageCode}`, { ns: 'production', defaultValue: ref.stageName }) : '-'
  const showPrism = report.prescription.some(hasPrism)
  const inspections = report.inspections ?? []
  return <div className="grid gap-5">
    <dl className="grid grid-cols-2 gap-x-4 gap-y-3 sm:grid-cols-3">
      <Field label={t('disposition.fields.order')}>{report.orderCode}</Field>
      <Field label={t('disposition.fields.job')}><span className="tabular-nums">{report.jobNumber}</span></Field>
      <Field label={t('disposition.fields.lens')}>{report.lensName} · {report.coatingName}</Field>
      <Field label={t('disposition.fields.currentStage')}>{stage(report.jobStage)}{report.arCoated ? ` · ${t('disposition.fields.arCoated')}` : ''}</Field>
      <Field label={t('disposition.fields.blank')}>{report.blankCode ?? '-'}</Field>
      <Field label={t('disposition.fields.reworkCount')}>{report.reworkCount}</Field>
    </dl>

    <div className="overflow-x-auto rounded-md border border-border">
      <table className="table-banded min-w-full text-sm tabular-nums">
        <thead className="bg-background text-muted-foreground"><tr>
          {['eye', 'sph', 'cyl', 'axis', 'add'].map(column => <th key={column} scope="col" className="px-3 py-2 text-left font-medium">{t(`eye.${column}`, { ns: 'production' })}</th>)}
          {showPrism && <th scope="col" className="px-3 py-2 text-left font-medium">{t('eye.prism', { ns: 'production' })}</th>}
        </tr></thead>
        <tbody>{report.prescription.map(eye => <tr key={eye.eye} className="border-t border-border">
          <th scope="row" className="px-3 py-2 text-left font-medium">{eye.eye}</th>
          <td className="px-3 py-2">{signed(eye.sph)}</td><td className="px-3 py-2">{signed(eye.cyl)}</td>
          <td className="px-3 py-2">{eye.axis ?? '-'}</td><td className="px-3 py-2">{signed(eye.add)}</td>
          {showPrism && <td className="px-3 py-2">{formatPrism(eye)}</td>}
        </tr>)}</tbody>
      </table>
    </div>

    {/* QC results per lens at the gate (qc_inspection): result and lensmeter readings. */}
    {inspections.length > 0 && <div className="overflow-x-auto rounded-md border border-border">
      <table className="table-banded min-w-full text-sm tabular-nums" aria-label={t('qc.inspection.title')}>
        <thead className="bg-background text-muted-foreground"><tr>
          <th scope="col" className="px-3 py-2 text-left font-medium">{t('eye.eye', { ns: 'production' })}</th>
          <th scope="col" className="px-3 py-2 text-left font-medium">{t('qc.inspection.result')}</th>
          {(['sph', 'cyl', 'axis'] as const).map(field => <th key={field} scope="col" className="px-3 py-2 text-left font-medium">{t('qc.inspection.measured', { field: t(`eye.${field}`, { ns: 'production' }) })}</th>)}
          <th scope="col" className="px-3 py-2 text-left font-medium">{t('qc.inspection.remarks')}</th>
        </tr></thead>
        <tbody>{inspections.map(row => <tr key={`${row.checkpoint}-${row.eye}-${row.inspectedAt}`} className="border-t border-border">
          <th scope="row" className="px-3 py-2 text-left font-medium">{row.eye} · {row.checkpoint}</th>
          <td className={`px-3 py-2 ${row.result === 'FAIL' ? 'text-destructive' : ''}`}>{t(`qc.inspection.${row.result}`)}</td>
          <td className="px-3 py-2">{signed(row.measuredSph)}</td><td className="px-3 py-2">{signed(row.measuredCyl)}</td>
          <td className="px-3 py-2">{row.measuredAxis ?? '-'}</td><td className="px-3 py-2">{row.remarks || '-'}</td>
        </tr>)}</tbody>
      </table>
    </div>}

    <dl className="grid grid-cols-2 gap-x-4 gap-y-3 sm:grid-cols-3">
      <Field label={t('disposition.fields.source')}>{t(defectSourceKey(report))}{report.failLevel ? ` · ${t(`disposition.failLevel.${report.failLevel}`)}` : ''}</Field>
      <Field label={t('defect.code')}>{report.defectCode.code} - {t(`defectCodes.${report.defectCode.code}`, { defaultValue: report.defectCode.name })}</Field>
      <Field label={t('defect.eye')}>{t(`defect.eyes.${report.eye}`)}</Field>
      <Field label={t('defect.originStage')}>{stage(report.originStage)}</Field>
      <Field label={t('defect.responsible')}>{report.responsible?.name ?? '-'}</Field>
      <Field label={t('disposition.fields.photos')}>{report.photoCount}</Field>
      <Field label={t('disposition.fields.reported')}>{report.reportedBy} · <DateTime value={report.reportedAt} /></Field>
      {report.confirmedBy && <Field label={t('disposition.fields.confirmed')}>{report.confirmedBy} · <DateTime value={report.confirmedAt} /></Field>}
      <Field label={t('disposition.fields.qcRecommendation')}>{report.qcRecommendation ? t(dispositionLabelKey(report.qcRecommendation)) : '-'}</Field>
    </dl>
    <Field label={t('defect.details')}><p className="whitespace-pre-line">{report.description || '-'}</p></Field>
    <DefectPhotoGallery reportId={report.id} photos={report.photos ?? []} />

    {report.decision && <div className="rounded-md border border-border bg-background p-4">
      <p className="text-sm font-medium">{t(dispositionLabelKey(report.decision.decision))}</p>
      <p className="mt-1 text-xs text-muted-foreground">{t(dispositionDescriptionKey(report.decision.decision))}</p>
      <dl className="mt-3 grid grid-cols-2 gap-x-4 gap-y-3 sm:grid-cols-3">
        {report.decision.eye && <Field label={t('disposition.fields.decidedEye')}>{t(`defect.eyes.${report.decision.eye}`)}</Field>}
        {report.decision.reworkStage && <Field label={t('disposition.fields.reworkStage')}>{stage(report.decision.reworkStage)}</Field>}
        {report.decision.newJobNumber && <Field label={t('disposition.fields.newJob')}><span className="tabular-nums">{report.decision.newJobNumber}</span></Field>}
        {report.decision.newBlankCode && <Field label={t('disposition.fields.newBlank')}>{report.decision.newBlankCode}</Field>}
        <Field label={t('disposition.fields.decided')}>{report.decision.decidedBy} · <DateTime value={report.decision.decidedAt} /></Field>
      </dl>
      {report.decision.reason && <p className="mt-3 whitespace-pre-line text-sm">{report.decision.reason}</p>}
    </div>}
  </div>
}
