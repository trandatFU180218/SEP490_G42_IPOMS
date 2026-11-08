import { Chip } from '@heroui/react'
import { Ban, CheckCircle2, CircleDashed, CirclePause, LoaderCircle, Repeat, ShieldAlert, ShieldCheck } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import type { JobResponse } from '@/types/production'

const PRESENTATION = {
  NOT_STARTED: { icon: CircleDashed, tone: 'bg-muted-surface text-muted-foreground' },
  IN_PROGRESS: { icon: LoaderCircle, tone: 'bg-info-soft text-info' },
  WAITING_QC: { icon: ShieldCheck, tone: 'bg-warning-soft text-warning-text' },
  STOPPED: { icon: CirclePause, tone: 'bg-danger-soft text-destructive' },
  FAIL: { icon: ShieldAlert, tone: 'bg-danger-soft text-destructive' },
  FINISHED: { icon: CheckCircle2, tone: 'bg-success-soft text-success-text' },
  REPLACED: { icon: Repeat, tone: 'bg-muted-surface text-muted-foreground' },
  REJECTED: { icon: Ban, tone: 'bg-danger-soft text-destructive' },
} as const

/** JOB status; a JOB waiting for QC also shows its gate (QC1 / QC2). */
export function JobStatusChip({ job }: { job: Pick<JobResponse, 'status' | 'qcGate'> }) {
  const { t } = useTranslation('production')
  const item = PRESENTATION[job.status] ?? PRESENTATION.NOT_STARTED
  const Icon = item.icon
  const label = t(`job.status.${job.status}`, { defaultValue: job.status })
  return <Chip className={`${item.tone} gap-1.5 whitespace-nowrap`} size="sm" variant="soft">
    <Icon size={13} aria-hidden="true" />{job.status === 'WAITING_QC' && job.qcGate ? `${label} · ${job.qcGate}` : label}
  </Chip>
}
