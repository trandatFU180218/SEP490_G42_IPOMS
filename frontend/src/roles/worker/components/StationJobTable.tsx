import { Button, Checkbox } from '@heroui/react'
import { CheckCheck, Play, TriangleAlert, X } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import type { JobResponse } from '@/types/production'
import { formatDateTime } from '@/utils/format'
import { JobStatusChip } from '@/domains/production/components/JobStatusChip'
import { canReportDefect, completeBlock, isBatchStage, startBlock } from '@/domains/production/constants/jobRules'

interface StationJobTableProps {
  jobs: JobResponse[]
  employeeId: number | null | undefined
  isLoading: boolean
  selectedIds: readonly number[]
  onToggle: (jobId: number, selected: boolean) => void
  pendingJobId: number | null
  onStart: (job: JobResponse) => void
  onComplete: (job: JobResponse) => void
  onReport: (job: JobResponse) => void
  onRemove: (job: JobResponse) => void
}

/** "My JOB list": batch-stage rows are ticked and run with the toolbar; other stages run per row. */
export function StationJobTable({ jobs, employeeId, isLoading, selectedIds, onToggle, pendingJobId, onStart, onComplete, onReport, onRemove }: StationJobTableProps) {
  const { t } = useTranslation('production')

  const columns: DataTableColumn<JobResponse>[] = [
    {
      key: 'select', header: <span className="sr-only">{t('job.columns.select')}</span>, cell: job => isBatchStage(job.stage.stageCode)
        ? <Checkbox aria-label={t('job.columns.selectJob', { job: job.jobNumber })} isSelected={selectedIds.includes(job.id)} onChange={value => onToggle(job.id, value)}>
          <Checkbox.Content><Checkbox.Control><Checkbox.Indicator /></Checkbox.Control></Checkbox.Content>
        </Checkbox>
        : null,
    },
    {
      key: 'job', header: t('job.columns.job'), cell: job => <div className="grid">
        <span className="font-medium tabular-nums">{job.jobNumber}</span>
        <span className="text-xs text-muted-foreground">{job.orderCode} · {job.lensName}</span>
      </div>,
    },
    { key: 'eyes', header: t('job.columns.eyes'), cell: job => job.eyes.join(' + ') },
    { key: 'stage', header: t('job.columns.stage'), cell: job => `${job.stage.seqNo}. ${job.stage.stageName}` },
    { key: 'status', header: t('job.columns.status'), cell: job => <JobStatusChip job={job} /> },
    { key: 'owner', header: t('job.columns.owner'), cell: job => job.owner?.name ?? '—' },
    { key: 'startedAt', header: t('job.columns.startedAt'), cell: job => formatDateTime(job.startedAt) },
    { key: 'finishedAt', header: t('job.columns.finishedAt'), cell: job => formatDateTime(job.finishedAt) },
    {
      key: 'actions', header: t('job.columns.actions'), cell: job => {
        const batch = isBatchStage(job.stage.stageCode)
        const startReason = startBlock(job)
        const completeReason = completeBlock(job, employeeId)
        const pending = pendingJobId === job.id
        return <div className="flex items-center gap-1.5">
          {!batch && !startReason && <Button size="sm" variant="primary" isPending={pending} onPress={() => onStart(job)}>
            <Play size={14} aria-hidden="true" />{t('job.actions.start')}
          </Button>}
          {!batch && !completeReason && <Button size="sm" variant="primary" onPress={() => onComplete(job)}>
            <CheckCheck size={14} aria-hidden="true" />{t('job.actions.complete')}
          </Button>}
          {canReportDefect(job) && <Button size="sm" variant="outline" onPress={() => onReport(job)}>
            <TriangleAlert size={14} aria-hidden="true" />{t('job.actions.report')}
          </Button>}
          <Button size="sm" variant="ghost" isIconOnly aria-label={t('job.actions.removeJob', { job: job.jobNumber })} onPress={() => onRemove(job)}>
            <X size={16} aria-hidden="true" />
          </Button>
        </div>
      },
    },
  ]

  return <DataTable columns={columns} data={jobs} getRowKey={job => job.id} isLoading={isLoading} emptyText={t('worker.list.empty')} />
}
