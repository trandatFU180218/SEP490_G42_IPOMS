import { CircleCheck as FinishedIcon, CircleDashed as NotStartedIcon, ClipboardCheck as WaitingQcJobIcon, Play as InProgressIcon } from 'lucide-react'
import { Button, Label, ListBox, Select } from '@heroui/react'
import { useMemo, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { DetailPanel } from '@/components/common/DetailPanel'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { StatStrip, StatTile } from '@/components/common/StatStrip'
import { SearchField } from '@/components/common/SearchField'
import { MotionSurface } from '@/components/common/MotionSurface'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useAuth } from '@/hooks/useAuth'
import { type JobResponse } from '@/types/production'
import { ScanJobInput } from '@/domains/production/components/ScanJobInput'
import { JobStatusText } from '@/domains/production/components/JobStatusChip'
import { batchBlock, isBatchStage, scanBlock } from '@/domains/production/constants/jobRules'
import { useBatchCompleteJobs, useBatchStartJobs, useCompleteJob, useStartJob } from '@/domains/production/hooks/useJobActions'
import { useStationTimeout } from '@/domains/production/hooks/useStationTimeout'
import { useJobDetail, useJobsByIds } from '@/domains/production/hooks/useJobs'
import { useProductionStages } from '@/domains/production/hooks/useOrderSetup'
import { useProcessLogs } from '@/domains/production/hooks/useProcessLogs'
import { useScanList } from '@/domains/production/hooks/useScanList'
import { responsibleFromLog } from '@/domains/production/utils/stageLog'
import { QcReportForm, type QcReportValues } from '@/domains/quality/components/QcReportForm'
import { useReportDefect } from '@/domains/quality/hooks/useDefectReport'
import { StationJobTable } from '../components/StationJobTable'
import { JOB_DISPLAY_STATUS, jobDisplayStatus, type JobDisplayStatus } from '@/domains/production/constants/productionEnums'

const ALL = 'ALL'
const STATUS_FILTERS = [ALL, ...Object.values(JOB_DISPLAY_STATUS)] as const

interface Notice { status: 'success' | 'danger'; message: string; key: number }

/** UC-WK-01…04: scan JOB tickets, Start / Complete stages (per JOB or as a batch), report defective lenses, remove JOBs from the list. */
export function ProductionStationPage() {
  const { t } = useTranslation('production')
  const { user } = useAuth()
  const employeeId = user?.employeeId
  const errorMessage = useApiErrorMessage()
  const scanList = useScanList(employeeId)
  // UC-WK-01 step 5.4: the next worker starts with an empty scan list.
  useStationTimeout(scanList.clear)
  const jobsQuery = useJobsByIds(scanList.ids)
  const stages = useProductionStages()
  const start = useStartJob()
  const batchStart = useBatchStartJobs()
  const complete = useCompleteJob()
  const batchComplete = useBatchCompleteJobs()

  const [keyword, setKeyword] = useState('')
  const [statusFilter, setStatusFilter] = useState<JobDisplayStatus | typeof ALL>(ALL)
  const [selectedIds, setSelectedIds] = useState<number[]>([])
  const [defectJob, setDefectJob] = useState<JobResponse | null>(null)
  const [removing, setRemoving] = useState<JobResponse | null>(null)
  const [clearing, setClearing] = useState(false)
  const [notice, setNotice] = useState<Notice | null>(null)
  const notify = (status: Notice['status'], message: string) =>
    setNotice(current => ({ status, message, key: (current?.key ?? 0) + 1 }))

  // Keep the scan order; JOBs the server no longer returns are simply not shown.
  const jobs = useMemo(() => {
    const byId = new Map((jobsQuery.data ?? []).map(job => [job.id, job]))
    return scanList.ids.map(id => byId.get(id)).filter((job): job is JobResponse => !!job)
  }, [jobsQuery.data, scanList.ids])
  const term = keyword.trim().toLowerCase()
  const visible = jobs.filter(job => (statusFilter === ALL || jobDisplayStatus(job) === statusFilter)
    && (!term || [job.jobNumber, job.orderCode, job.stage.stageName, t(`stages.${job.stage.stageCode}`, { defaultValue: job.stage.stageName })].some(value => value.toLowerCase().includes(term))))
  const selected = jobs.filter(job => selectedIds.includes(job.id))
  const showBatchActions = selected.length > 0 || visible.some(job => isBatchStage(job.stage.stageCode))
  const startReason = selected.length ? batchBlock(selected, 'start', employeeId) : null
  const completeReason = selected.length ? batchBlock(selected, 'complete', employeeId) : null

  const toggle = (jobId: number, value: boolean) => setSelectedIds(current => value ? [...current, jobId] : current.filter(id => id !== jobId))
  const openDefect = (job: JobResponse) => setDefectJob(job)

  const startOne = (job: JobResponse) => start.mutate(job.id, {
    onSuccess: updated => notify('success', t('worker.notice.started', { job: updated.jobNumber, stage: t(`stages.${updated.stage.stageCode}`, { defaultValue: updated.stage.stageName }) })),
    onError: error => notify('danger', errorMessage(error)),
  })
  // The ticks stay after Start, so the same batch is still selected for Complete (which unticks the completed JOBs).
  const startSelected = () => batchStart.mutate(selected.map(job => job.id), {
    onSuccess: updated => notify('success', t('worker.notice.batchStarted', { count: updated.length })),
    onError: error => notify('danger', errorMessage(error)),
  })
  // UC-WK-02: no OK / NG input; the server counts NG from this worker's defect reports of the stage (chốt 17/11).
  const completeOne = (job: JobResponse) => complete.mutate(job.id, {
    onSuccess: updated => {
      setSelectedIds(current => current.filter(id => id !== job.id))
      notify('success', t('worker.notice.completed', { job: updated.jobNumber }))
    },
    onError: error => notify('danger', errorMessage(error)),
  })
  const completeSelected = () => batchComplete.mutate(
    { jobIds: selected.map(job => job.id) },
    {
      onSuccess: updated => {
        setSelectedIds(current => current.filter(id => !updated.some(j => j.id === id)))
        notify('success', t('worker.notice.batchCompleted', { count: updated.length }))
      },
      onError: error => notify('danger', errorMessage(error)),
    }
  )
  const confirmRemove = () => {
    if (!removing) return
    scanList.remove(removing.id)
    setSelectedIds(current => current.filter(id => id !== removing.id))
    notify('success', t('worker.notice.removed', { job: removing.jobNumber }))
    setRemoving(null)
  }
  // UC-WK-04 alt 1.1: only the local list is emptied; JOB status and stage times stay unchanged.
  const confirmClear = () => {
    scanList.clear()
    setSelectedIds([])
    notify('success', t('worker.clear.done'))
    setClearing(false)
  }

  return <>
    <PageHeader title={t('worker.title')} description={t('worker.description')} />
    {jobs.length > 0 && <StatStrip label={t('worker.layout.listTitle')}>
      {([JOB_DISPLAY_STATUS.NOT_STARTED, JOB_DISPLAY_STATUS.IN_PROGRESS, JOB_DISPLAY_STATUS.WAITING_QC, JOB_DISPLAY_STATUS.FINISHED] as const).map(status => <StatTile key={status}
        label={t(`job.status.${status}`)} value={jobs.filter(job => jobDisplayStatus(job) === status).length}
        tone={status === JOB_DISPLAY_STATUS.IN_PROGRESS ? 'info' : status === JOB_DISPLAY_STATUS.WAITING_QC ? 'warning' : status === JOB_DISPLAY_STATUS.FINISHED ? 'success' : 'neutral'}
        icon={status === JOB_DISPLAY_STATUS.IN_PROGRESS ? InProgressIcon : status === JOB_DISPLAY_STATUS.WAITING_QC ? WaitingQcJobIcon : status === JOB_DISPLAY_STATUS.FINISHED ? FinishedIcon : NotStartedIcon}
        selected={statusFilter === status} onPress={() => setStatusFilter(statusFilter === status ? ALL : status)} />)}
    </StatStrip>}

    <MotionSurface><section className="station-capture mb-6" aria-labelledby="station-scan-heading">
      <div className="station-capture-intro">
        <div>
          <h2 id="station-scan-heading" className="text-base">{t('job.scan.label')}</h2>
          <p className="mt-1 text-sm leading-5 text-muted-foreground">{t('worker.layout.scanHint')}</p>
        </div>
      </div>
      <ScanJobInput validate={job => scanBlock(job, employeeId, scanList.ids)}
        onAccepted={job => { scanList.add(job.id); notify('success', t('worker.notice.added', { job: job.jobNumber })) }} />
    </section></MotionSurface>

    {notice && <FeedbackNotice status={notice.status} message={notice.message} eventKey={notice.key} />}

    <section className="station-worklist" aria-labelledby="station-jobs-heading">
      <div className="station-list-heading">
        <div className="flex items-center gap-3">
          
          <h2 id="station-jobs-heading" className="text-base">{t('worker.layout.listTitle')}</h2>
          <span className="station-count tabular-nums">{jobs.length}</span>
        </div>
        <div className="flex items-center gap-3">
          <p className="text-xs text-muted-foreground" aria-live="polite">{t('worker.layout.showing', { count: visible.length, total: jobs.length })}</p>
          {scanList.ids.length > 0 && <Button size="sm" variant="outline" onPress={() => setClearing(true)}>{t('worker.clear.action')}</Button>}
        </div>
      </div>
      <div className="station-list-filters">
        <SearchField className="flex-1 basis-[240px]" label={t('worker.list.search')} maxLength={60}
          value={keyword} onChange={event => setKeyword(event.target.value)} />
      <Select className="w-full sm:w-52" aria-label={t('worker.list.statusFilter')} value={statusFilter} onChange={value => setStatusFilter((value ?? ALL) as JobDisplayStatus | typeof ALL)}>
        <Label className="sr-only">{t('worker.list.statusFilter')}</Label>
        <Select.Trigger><Select.Value /><Select.Indicator /></Select.Trigger>
        <Select.Popover><ListBox aria-label={t('worker.list.statusFilter')}>
          {STATUS_FILTERS.map(code => {
            const label = code === ALL ? t('worker.list.allStatuses') : t(`job.status.${code}`)
            return <ListBox.Item key={code} id={code} textValue={label}><Label>{code === ALL ? label : <JobStatusText status={code} />}</Label><ListBox.ItemIndicator /></ListBox.Item>
          })}
        </ListBox></Select.Popover>
      </Select>
      </div>
      {showBatchActions && <div className="station-batch-bar">
        <p className="text-sm text-muted-foreground">{selected.length ? t('worker.layout.selected', { count: selected.length }) : t('worker.layout.batchHint')}</p>
        <div className="toolbar-actions">
        <Button variant="outline" isDisabled={!selected.length || !!startReason} isPending={batchStart.isPending} onPress={startSelected}>
          {t('worker.list.startSelected', { count: selected.length })}
        </Button>
        <Button variant="primary" isDisabled={!selected.length || !!completeReason} isPending={batchComplete.isPending} onPress={completeSelected}>
          {t('worker.list.completeSelected', { count: selected.length })}
        </Button>
      </div>
      {selected.length > 0 && startReason && completeReason && <p className="w-full text-sm text-muted-foreground">{t(startReason)}</p>}
      </div>}

    {jobsQuery.error && <FeedbackNotice status="danger" message={errorMessage(jobsQuery.error)} eventKey={jobsQuery.errorUpdatedAt} />}

    <StationJobTable jobs={visible} employeeId={employeeId} isLoading={jobsQuery.isLoading}
      emptyText={jobs.length ? t('worker.list.noMatches') : t('worker.list.empty')} selectedIds={selectedIds} onToggle={toggle}
      pendingJobId={start.isPending ? start.variables ?? null : (complete.isPending ? complete.variables ?? null : null)} onStart={startOne}
      onComplete={completeOne} onReport={openDefect} onRemove={setRemoving} />
    </section>

    <DetailPanel size="lg" form open={!!defectJob} onClose={() => setDefectJob(null)} title={defectJob ? t('defect.title', { ns: 'quality' }) + ` - JOB ${defectJob.jobNumber}` : ''}>
      <div>
        {defectJob && <WorkerDefectForm jobId={defectJob.id} jobNumber={defectJob.jobNumber} fallbackStageId={defectJob.stage.id}
          employeeId={employeeId} allStages={stages.data ?? []} onCancel={() => setDefectJob(null)}
          onDone={message => { notify('success', message); setDefectJob(null) }} />}
      </div>
    </DetailPanel>
    <AppModal open={!!removing} onClose={() => setRemoving(null)} title={t('worker.remove.title')}>
      <div className="grid gap-5">
        <p className="text-sm leading-6 text-muted-foreground">{t('worker.remove.description', { job: removing?.jobNumber })}</p>
        <div className="flex justify-end gap-3">
          <Button variant="outline" onPress={() => setRemoving(null)}>{t('worker.remove.keep')}</Button>
          <Button variant="danger" onPress={confirmRemove}>{t('worker.remove.confirm')}</Button>
        </div>
      </div>
    </AppModal>
    <AppModal open={clearing} onClose={() => setClearing(false)} title={t('worker.clear.title')}>
      <div className="grid gap-5">
        <p className="text-sm leading-6 text-muted-foreground">{t('worker.clear.description', { count: scanList.ids.length })}</p>
        <div className="flex justify-end gap-3">
          <Button variant="outline" onPress={() => setClearing(false)}>{t('worker.remove.keep')}</Button>
          <Button variant="danger" onPress={confirmClear}>{t('worker.clear.confirm')}</Button>
        </div>
      </div>
    </AppModal>
  </>
}

/**
 * UC-WK-03: Worker defect report — identical workflow to QC report (QcReportForm) and sent directly to the Lab Leader
 * for disposition without QC confirmation.
 */
function WorkerDefectForm({ jobId, jobNumber, fallbackStageId, employeeId, allStages, onCancel, onDone }: {
  jobId: number; jobNumber: string; fallbackStageId: number; employeeId: number | null | undefined
  allStages: { id: number; stageCode: string; stageName: string }[]
  onCancel: () => void; onDone: (message: string) => void
}) {
  const { t } = useTranslation('quality')
  const { t: tp } = useTranslation('production')
  const detail = useJobDetail(jobId)
  const logs = useProcessLogs({ jobId, size: 100 }).data?.content ?? []
  const report = useReportDefect()

  const job = detail.data
  const routeIds = job?.orderStageIds ?? []
  const stages = (routeIds.length ? allStages.filter(stage => routeIds.includes(stage.id)) : allStages)
    .map(stage => ({ id: stage.id, name: tp(`stages.${stage.stageCode}`, { defaultValue: stage.stageName }) }))
  const originStageId = job?.stage.id ?? fallbackStageId
  const submit = (values: QcReportValues, photos: File[]) => report.mutate({ jobId, photos, ...values }, {
    onSuccess: () => onDone(t('defect.success', { job: jobNumber })),
  })

  if (detail.isLoading) return <p className="text-sm text-muted-foreground">{t('qc.loading')}</p>
  return <QcReportForm stages={stages} suggestResponsible={stageId => responsibleFromLog(logs, stageId)} arCoated={job?.arCoated ?? false} allowPhotos
    initial={{ originStageId, responsibleEmployeeId: responsibleFromLog(logs, originStageId) ?? employeeId ?? undefined }}
    submitLabel={t('defect.submit')} isPending={report.isPending} error={report.error} failureCount={report.failureCount}
    onSubmit={submit} onCancel={onCancel} />
}
