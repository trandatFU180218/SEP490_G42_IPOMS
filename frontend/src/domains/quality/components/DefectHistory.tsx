import { useTranslation } from 'react-i18next'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { dispositionLabelKey } from '../constants/disposition'
import { useDefectReports } from '../hooks/useDefectReport'
import { DefectReportSummary } from './DefectReportSummary'
import { DateTime } from '@/components/common/DateTime'

/** Every defect report of one JOB, newest first, each expandable (UC-LL-07 / UC-QC-03 item detail). */
export function DefectHistory({ jobId }: { jobId: number }) {
  const { t } = useTranslation('quality')
  const errorMessage = useApiErrorMessage()
  const query = useDefectReports({ jobId, size: 50, sort: 'reportedAt,desc' })
  const reports = query.data?.content ?? []
  return <section aria-labelledby={`defects-${jobId}`}>
    <h3 id={`defects-${jobId}`} className="mb-3 text-sm font-medium">{t('history.title')}</h3>
    {query.error && <FeedbackNotice status="danger" message={errorMessage(query.error)} eventKey={query.errorUpdatedAt} />}
    {!query.isLoading && reports.length === 0 && <p className="text-sm text-muted-foreground">{t('history.empty')}</p>}
    <div className="grid gap-2">
      {reports.map(report => <details key={report.id} className="rounded-md border border-border p-3">
        <summary className="cursor-pointer text-sm">
          <span className="font-medium">{report.defectCode.code}</span>
          {' · '}{t(`qcList.status.${report.status}`)}
          {report.decision ? ` · ${t(dispositionLabelKey(report.decision.decision))}` : ''}
          <span className="ml-2 text-xs text-muted-foreground"><DateTime value={report.reportedAt} /></span>
        </summary>
        <div className="mt-4"><DefectReportSummary report={report} /></div>
      </details>)}
    </div>
  </section>
}
