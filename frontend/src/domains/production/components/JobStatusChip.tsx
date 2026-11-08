import { StatusBadge } from '@/components/common/StatusBadge'
import { Ban, CheckCircle2, CircleDashed, CirclePause, LoaderCircle, Repeat, ShieldAlert, ShieldCheck } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import type { JobResponse } from '@/types/production'

const PRESENTATION = {
  NOT_STARTED: { icon: CircleDashed, tone: 'neutral' },
  IN_PROGRESS: { icon: LoaderCircle, tone: 'info' },
  WAITING_QC: { icon: ShieldCheck, tone: 'warning' },
  STOPPED: { icon: CirclePause, tone: 'danger' },
  FAIL: { icon: ShieldAlert, tone: 'danger' },
  FINISHED: { icon: CheckCircle2, tone: 'success' },
  REPLACED: { icon: Repeat, tone: 'neutral' },
  REJECTED: { icon: Ban, tone: 'danger' },
} as const

/** JOB status; a JOB waiting for QC also shows its gate (QC1 / QC2). */
export function JobStatusChip({ job }: { job: Pick<JobResponse, 'status' | 'qcGate'> }) {
  const { t } = useTranslation('production')
  const item = PRESENTATION[job.status] ?? PRESENTATION.NOT_STARTED
  const Icon = item.icon
  const label = t(`job.status.${job.status}`, { defaultValue: job.status })
  return <StatusBadge tone={item.tone} icon={Icon}>{job.status === 'WAITING_QC' && job.qcGate ? `${label} · ${job.qcGate}` : label}
  </StatusBadge>
}
