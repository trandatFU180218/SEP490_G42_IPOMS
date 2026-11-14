import { Button } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { type JobDetailResponse } from '@/types/production'
import { DEFECT_STATUS, type DefectReportDetailResponse } from '@/types/quality'
import { ItemLookupPage } from '@/domains/production/pages/ItemLookupPage'
import { DefectHistory } from '@/domains/quality/components/DefectHistory'
import { useDefectReports } from '@/domains/quality/hooks/useDefectReport'
import { DispositionDialog } from '../components/DispositionDialog'
import { JOB_DISPLAY_STATUS, jobDisplayStatus } from '@/domains/production/constants/productionEnums'

/** UC-LL-07: item detail; a FAIL item offers the decision (Remake / Rework / Reject) right here (Case A). */
export function LabItemDetailPage() {
  return <ItemLookupPage renderExtra={job => <>
    {jobDisplayStatus(job) === JOB_DISPLAY_STATUS.FAIL && <FailDecision job={job} />}
    <DefectHistory jobId={job.id} />
  </>} />
}

function FailDecision({ job }: { job: JobDetailResponse }) {
  const { t } = useTranslation('quality')
  const report = useDefectReports({ jobId: job.id, statusCodes: [DEFECT_STATUS.AWAITING_LAB_DECISION], size: 1 }).data?.content[0] ?? null
  const [open, setOpen] = useState<DefectReportDetailResponse | null>(null)
  const [notice, setNotice] = useState<{ message: string; key: number } | null>(null)
  if (!report) return null
  return <div className="flex flex-wrap items-center justify-between gap-3 rounded-md border border-warning/40 p-4">
    {notice && <FeedbackNotice status="success" message={notice.message} eventKey={notice.key} />}
    <p className="text-sm">{t('itemDetail.failNotice', { level: report.failLevel === 'FAIL_2' ? 'FAIL 2' : 'FAIL 1', code: report.defectCode.code })}</p>
    <Button variant="primary" onPress={() => setOpen(report)}>{t('disposition.decide')}</Button>
    <DispositionDialog report={open} onClose={() => setOpen(null)} onDecided={message => setNotice(current => ({ message, key: (current?.key ?? 0) + 1 }))} />
  </div>
}
