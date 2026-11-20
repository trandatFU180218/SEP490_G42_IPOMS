import { StatusBadge, StatusText } from '@/components/common/StatusBadge'
import { useTranslation } from 'react-i18next'
import type { JobResponse } from '@/types/production'
import { jobDisplayStatus, type JobDisplayStatus } from '../constants/productionEnums'

const PRESENTATION = {
  NOT_STARTED: { tone: 'neutral' },
  IN_PROGRESS: { tone: 'info' },
  WAITING_QC: { tone: 'warning' },
  STOPPED: { tone: 'danger' },
  FAIL: { tone: 'danger' },
  FINISHED: { tone: 'success' },
  REPLACED: { tone: 'neutral' },
  CANCELLED: { tone: 'danger' },
} as const satisfies Record<JobDisplayStatus, { tone: string }>

/** Station status of a JOB (derived from the backend enums); a JOB waiting for QC or failed at QC also shows its gate (QC1 / QC2). */
export function JobStatusChip({ job }: { job: Pick<JobResponse, 'jobStatus' | 'stageStatus' | 'lensStatus' | 'qcGate'> }) {
  const { t } = useTranslation('production')
  const status = jobDisplayStatus(job)
  const item = PRESENTATION[status] ?? PRESENTATION.NOT_STARTED
  const label = t(`job.status.${status}`, { defaultValue: status })
  return <StatusBadge tone={item.tone}>{(status === 'WAITING_QC' || status === 'FAIL') && job.qcGate ? `${label} · ${job.qcGate}` : label}
  </StatusBadge>
}

/** Same status colour as text only, for the status filter options. */
export function JobStatusText({ status }: { status: JobDisplayStatus }) {
  const { t } = useTranslation('production')
  const item = PRESENTATION[status] ?? PRESENTATION.NOT_STARTED
  return <StatusText tone={item.tone}>{t(`job.status.${status}`, { defaultValue: status })}</StatusText>
}
