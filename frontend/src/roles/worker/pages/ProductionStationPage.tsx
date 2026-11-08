import { Alert, Button, Input, Label, ListBox, Select } from '@heroui/react'
import { CheckCheck, Play, Search, TriangleAlert, UserRound } from 'lucide-react'
import { useMemo, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useAuth } from '@/hooks/useAuth'
import { JOB_STATUS, type JobResponse, type JobStatus } from '@/types/production'
import { CompleteJobDialog } from '@/domains/production/components/CompleteJobDialog'
import { ScanJobInput } from '@/domains/production/components/ScanJobInput'
import { batchBlock } from '@/domains/production/constants/jobRules'
import { useBatchStartJobs, useStartJob } from '@/domains/production/hooks/useJobActions'
import { useJobsByIds } from '@/domains/production/hooks/useJobs'
import { useProductionStages } from '@/domains/production/hooks/useOrderSetup'
import { useScanList } from '@/domains/production/hooks/useScanList'
import { DefectReportDialog, type DefectTarget } from '@/domains/quality/components/DefectReportDialog'
import { StationIdleGuard } from '../components/StationIdleGuard'
import { StationJobTable } from '../components/StationJobTable'

const ALL = 'ALL'
const STATUS_FILTERS = [ALL, ...Object.values(JOB_STATUS)] as const

interface Notice { status: 'success' | 'danger'; message: string; key: number; defectJobs?: JobResponse[] }

/** UC-WK-01…04: scan JOB tickets, Start / Complete stages (per JOB or as a batch), report defective lenses, remove JOBs from the list. */
export function ProductionStationPage() {
  const { t } = useTranslation('production')
  const { user } = useAuth()
  const employeeId = user?.employeeId
  const errorMessage = useApiErrorMessage()
  const scanList = useScanList(employeeId)
  const jobsQuery = useJobsByIds(scanList.ids)
  const stages = useProductionStages()
  const start = useStartJob()
  const batchStart = useBatchStartJobs()

  const [keyword, setKeyword] = useState('')
  const [statusFilter, setStatusFilter] = useState<JobStatus | typeof ALL>(ALL)
  const [selectedIds, setSelectedIds] = useState<number[]>([])
  const [completing, setCompleting] = useState<{ jobs: JobResponse[]; batch: boolean } | null>(null)
  const [defectTarget, setDefectTarget] = useState<DefectTarget | null>(null)
  const [removing, setRemoving] = useState<JobResponse | null>(null)
  const [notice, setNotice] = useState<Notice | null>(null)
  const notify = (status: Notice['status'], message: string, defectJobs?: JobResponse[]) =>
    setNotice(current => ({ status, message, key: (current?.key ?? 0) + 1, defectJobs }))

  // Keep the scan order; JOBs the server no longer returns are simply not shown.
  const jobs = useMemo(() => {
    const byId = new Map((jobsQuery.data ?? []).map(job => [job.id, job]))
    return scanList.ids.map(id => byId.get(id)).filter((job): job is JobResponse => !!job)
  }, [jobsQuery.data, scanList.ids])
  const term = keyword.trim().toLowerCase()
  const visible = jobs.filter(job => (statusFilter === ALL || job.status === statusFilter)
    && (!term || [job.jobNumber, job.orderCode, job.stage.stageName].some(value => value.toLowerCase().includes(term))))
  const selected = jobs.filter(job => selectedIds.includes(job.id))
  const startReason = selected.length ? batchBlock(selected, 'start', employeeId) : null
  const completeReason = selected.length ? batchBlock(selected, 'complete', employeeId) : null

  const toggle = (jobId: number, value: boolean) => setSelectedIds(current => value ? [...current, jobId] : current.filter(id => id !== jobId))
  const openDefect = (job: JobResponse) => setDefectTarget({ jobId: job.id, jobNumber: job.jobNumber, stageId: job.stage.id })

  const startOne = (job: JobResponse) => start.mutate(job.id, {
    onSuccess: updated => notify('success', t('worker.notice.started', { job: updated.jobNumber, stage: updated.stage.stageName })),
    onError: error => notify('danger', errorMessage(error)),
  })
  const startSelected = () => batchStart.mutate(selected.map(job => job.id), {
    onSuccess: updated => { setSelectedIds([]); notify('success', t('worker.notice.batchStarted', { count: updated.length })) },
    onError: error => notify('danger', errorMessage(error)),
  })
  const completed = (updated: JobResponse[], withNg: JobResponse[]) => {
    setCompleting(null)
    setSelectedIds(current => current.filter(id => !updated.some(job => job.id === id)))
    notify('success', updated.length > 1 ? t('worker.notice.batchCompleted', { count: updated.length }) : t('worker.notice.completed', { job: updated[0]?.jobNumber }), withNg)
  }
  const confirmRemove = () => {
    if (!removing) return
    scanList.remove(removing.id)
    setSelectedIds(current => current.filter(id => id !== removing.id))
    notify('success', t('worker.notice.removed', { job: removing.jobNumber }))
    setRemoving(null)
  }

  return <>
    <PageHeader title={t('worker.title')} description={t('worker.description')} />
    <StationIdleGuard />

    <section className="mb-5 grid gap-4 rounded-md border border-border bg-card p-4 lg:grid-cols-[auto_1fr] lg:items-end">
      <div className="flex items-center gap-3 lg:pr-6">
        <span className="flex size-10 items-center justify-center rounded-full bg-info-soft text-info"><UserRound size={20} aria-hidden="true" /></span>
        <div className="grid">
          <span className="text-xs text-muted-foreground">{t('worker.signedInAs')}</span>
          <span className="font-medium">{user?.fullName}</span>
        </div>
      </div>
      <ScanJobInput employeeId={employeeId} listedIds={scanList.ids}
        onAccepted={job => { scanList.add(job.id); notify('success', t('worker.notice.added', { job: job.jobNumber })) }} />
    </section>

    {notice && <FeedbackNotice className="mb-5" status={notice.status} message={notice.message} eventKey={notice.key} autoDismiss={!notice.defectJobs?.length}>
      {!!notice.defectJobs?.length && <div className="mt-2 flex flex-wrap gap-2">
        {notice.defectJobs.map(job => <Button key={job.id} size="sm" variant="outline" onPress={() => { openDefect(job); setNotice(null) }}>
          <TriangleAlert size={14} aria-hidden="true" />{t('worker.notice.reportNg', { job: job.jobNumber })}
        </Button>)}
      </div>}
    </FeedbackNotice>}

    <section className="mb-4 flex flex-wrap items-end gap-3 rounded-md border border-border bg-card p-4">
      <div className="relative w-full max-w-xs">
        <Search className="absolute top-1/2 left-3 size-4 -translate-y-1/2 text-steel" aria-hidden="true" />
        <Input className="pl-9" placeholder={t('worker.list.search')} aria-label={t('worker.list.search')} maxLength={60}
          value={keyword} onChange={event => setKeyword(event.target.value)} />
      </div>
      <Select className="w-48" aria-label={t('worker.list.statusFilter')} value={statusFilter} onChange={value => setStatusFilter((value ?? ALL) as JobStatus | typeof ALL)}>
        <Label className="sr-only">{t('worker.list.statusFilter')}</Label>
        <Select.Trigger className="min-h-10"><Select.Value /><Select.Indicator /></Select.Trigger>
        <Select.Popover><ListBox aria-label={t('worker.list.statusFilter')}>
          {STATUS_FILTERS.map(code => {
            const label = code === ALL ? t('worker.list.allStatuses') : t(`job.status.${code}`)
            return <ListBox.Item key={code} id={code} textValue={label}><Label>{label}</Label><ListBox.ItemIndicator /></ListBox.Item>
          })}
        </ListBox></Select.Popover>
      </Select>
      <div className="ml-auto flex flex-wrap items-center gap-2">
        {/* PENDING: chờ DN chốt – xem workerPolicy.ts (BATCH_STAGE_CODES) */}
        <Button variant="primary" isDisabled={!selected.length || !!startReason} isPending={batchStart.isPending} onPress={startSelected}>
          <Play size={16} aria-hidden="true" />{t('worker.list.startSelected', { count: selected.length })}
        </Button>
        <Button variant="primary" isDisabled={!selected.length || !!completeReason} onPress={() => setCompleting({ jobs: selected, batch: true })}>
          <CheckCheck size={16} aria-hidden="true" />{t('worker.list.completeSelected', { count: selected.length })}
        </Button>
      </div>
      {selected.length > 0 && startReason && completeReason && <p className="w-full text-sm text-muted-foreground">{t(startReason)}</p>}
    </section>

    {jobsQuery.error && <Alert status="danger" role="alert" className="mb-4"><Alert.Indicator /><Alert.Content>
      <Alert.Description>{errorMessage(jobsQuery.error)}</Alert.Description>
      <Button className="mt-3" size="sm" variant="outline" isPending={jobsQuery.isFetching} onPress={() => { void jobsQuery.refetch() }}>{t('retry')}</Button>
    </Alert.Content></Alert>}

    <StationJobTable jobs={visible} employeeId={employeeId} isLoading={jobsQuery.isLoading} selectedIds={selectedIds} onToggle={toggle}
      pendingJobId={start.isPending ? start.variables ?? null : null} onStart={startOne}
      onComplete={job => setCompleting({ jobs: [job], batch: false })} onReport={openDefect} onRemove={setRemoving} />

    <CompleteJobDialog jobs={completing?.jobs ?? null} batch={completing?.batch ?? false} onClose={() => setCompleting(null)} onCompleted={completed} />
    <DefectReportDialog target={defectTarget} defaultResponsibleId={employeeId}
      stages={(stages.data ?? []).map(stage => ({ id: stage.id, name: stage.stageName }))}
      onClose={() => setDefectTarget(null)} onSuccess={message => notify('success', message)} />
    <AppModal open={!!removing} onClose={() => setRemoving(null)} title={t('worker.remove.title')}>
      <div className="grid gap-5">
        <p className="text-sm leading-6 text-muted-foreground">{t('worker.remove.description', { job: removing?.jobNumber })}</p>
        <div className="flex justify-end gap-3">
          <Button variant="outline" onPress={() => setRemoving(null)}>{t('worker.remove.keep')}</Button>
          <Button variant="danger" onPress={confirmRemove}>{t('worker.remove.confirm')}</Button>
        </div>
      </div>
    </AppModal>
  </>
}
