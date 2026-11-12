import { StatusBadge, StatusText } from '@/components/common/StatusBadge'
import { useTranslation } from 'react-i18next'
import type { JobResponse } from '@/types/production'

const PRESENTATION = {
  NOT_STARTED: { tone: 'neutral' },
  IN_PROGRESS: { tone: 'info' },
  WAITING_QC: { tone: 'warning' },
  STOPPED: { tone: 'danger' },
  FAIL: { tone: 'danger' },
  FINISHED: { tone: 'success' },
  REPLACED: { tone: 'neutral' },
  REJECTED: { tone: 'danger' },
} as const

/** JOB status; a JOB waiting for QC or failed at QC also shows its gate (QC1 / QC2). */
export function JobStatusChip({ job }: { job: Pick<JobResponse, 'status' | 'qcGate'> }) {
  const { t } = useTranslation('production')
  const item = PRESENTATION[job.status] ?? PRESENTATION.NOT_STARTED
  const label = t(`job.status.${job.status}`, { defaultValue: job.status })
  return <StatusBadge tone={item.tone}>{(job.status === 'WAITING_QC' || job.status === 'FAIL') && job.qcGate ? `${label} · ${job.qcGate}` : label}
  </StatusBadge>
}

/** Same status colour as text only, for the status filter options. */
export function JobStatusText({ status }: { status: JobResponse['status'] }) {
  const { t } = useTranslation('production')
  const item = PRESENTATION[status] ?? PRESENTATION.NOT_STARTED
  return <StatusText tone={item.tone}>{t(`job.status.${status}`, { defaultValue: status })}</StatusText>
}
