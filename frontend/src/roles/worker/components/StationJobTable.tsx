import { Button, Checkbox } from '@heroui/react'
import { X } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { OrderCodeLabel } from '@/components/common/OrderCodeLabel'
import type { DataTableColumn } from '@/components/common/DataTable'
import { WorkerWorklist } from './WorkerWorklist'
import type { JobResponse } from '@/types/production'
import { JobStatusChip } from '@/domains/production/components/JobStatusChip'
import { StatusBadge } from '@/components/common/StatusBadge'
import { canReportDefect, completeBlock, isBatchStage, startBlock, waitingQcGate } from '@/domains/production/constants/jobRules'
import { DateTime } from '@/components/common/DateTime'

interface StationJobTableProps {
  jobs: JobResponse[]
  employeeId: number | null | undefined
  isLoading: boolean
  emptyText: string
  selectedIds: readonly number[]
  onToggle: (jobId: number, selected: boolean) => void
  pendingJobId: number | null
  onStart: (job: JobResponse) => void
  onComplete: (job: JobResponse) => void
  onReport: (job: JobResponse) => void
  onRemove: (job: JobResponse) => void
}

/** "My JOB list": batch-stage rows are ticked and run with the toolbar; other stages run per row. */
export function StationJobTable({ jobs, employeeId, isLoading, emptyText, selectedIds, onToggle, pendingJobId, onStart, onComplete, onReport, onRemove }: StationJobTableProps) {
  const { t } = useTranslation('production')

  const columns: DataTableColumn<JobResponse>[] = [
    {
      key: 'select', className: 'station-select-column', header: <span className="sr-only">{t('job.columns.select')}</span>, cell: job => isBatchStage(job.stage.stageCode)
        ? <Checkbox aria-label={t('job.columns.selectJob', { job: job.jobNumber })} isSelected={selectedIds.includes(job.id)} onChange={value => onToggle(job.id, value)}>
          <Checkbox.Content><Checkbox.Control><Checkbox.Indicator /></Checkbox.Control></Checkbox.Content>
        </Checkbox>
        : null,
    },
    {
      key: 'job', className: 'station-job-column', header: t('job.columns.job'), cell: job => <div className="grid gap-1">
        <span className="text-sm font-medium tabular-nums text-foreground">{job.jobNumber}</span>
        <OrderCodeLabel size="sm" code={job.orderCode} />
        <span className="text-xs text-muted-foreground whitespace-normal">{job.lensName}</span>
      </div>,
    },
    { key: 'eyes', header: t('job.columns.eyes'), cell: job => <span className="station-eyes">{job.eyes.join(' + ')}</span> },
    { key: 'stage', header: t('job.columns.stage'), cell: job => <div className="flex items-center gap-2"><span className="station-stage-number">{job.stage.stageNo ?? job.stage.seqNo}</span><span>{t(`stages.${job.stage.stageCode}`, { defaultValue: job.stage.stageName })}</span></div> },
    { key: 'status', header: t('job.columns.status'), cell: job => <JobStatusChip job={job} /> },
    { key: 'owner', header: t('job.columns.owner'), cell: job => job.owner?.name ?? '-' },
    { key: 'time', header: t('worker.layout.time'), cell: job => <div className="grid gap-1.5 text-xs"><div className="flex items-center justify-between gap-4"><span className="text-muted-foreground">{t('job.columns.startedAt')}</span><span><DateTime value={job.startedAt} /></span></div><div className="flex items-center justify-between gap-4"><span className="text-muted-foreground">{t('job.columns.finishedAt')}</span><span><DateTime value={job.finishedAt} /></span></div></div> },
    {
      key: 'actions', className: 'table-action-column', header: t('job.columns.actions'), cell: job => {
        const batch = isBatchStage(job.stage.stageCode)
        const startReason = startBlock(job)
        const completeReason = completeBlock(job, employeeId)
        const pending = pendingJobId === job.id
        // G2 / G4: the stage is done and the lenses wait for QC; Start comes back once QC passes them (G3 / next stage).
        const gate = waitingQcGate(job)
        return <div className="table-actions station-row-actions">
          {gate && <StatusBadge tone="warning">{t('job.waitingGate', { gate })}</StatusBadge>}
          {!batch && !startReason && <Button size="sm" variant="primary" isPending={pending} onPress={() => onStart(job)}>
            {t('job.actions.start')}
          </Button>}
          {!batch && !completeReason && <Button size="sm" variant="primary" isPending={pending} onPress={() => onComplete(job)}>
            {t('job.actions.complete')}
          </Button>}
          {canReportDefect(job) && <Button size="sm" variant="outline" className="action-warning" onPress={() => onReport(job)}>
            {t('job.actions.report')}
          </Button>}
          <Button size="sm" variant="ghost" isIconOnly className="station-remove-job" aria-label={t('job.actions.removeJob', { job: job.jobNumber })} onPress={() => onRemove(job)}>
            <X size={16} aria-hidden="true" />
          </Button>
        </div>
      },
    },
  ]

  return <div className="station-job-table"><WorkerWorklist columns={columns} rows={jobs} rowKey={job => job.id} isLoading={isLoading} emptyText={emptyText} /></div>
}
