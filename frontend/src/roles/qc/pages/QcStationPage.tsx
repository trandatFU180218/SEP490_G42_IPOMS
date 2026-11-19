import { Button } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { OrderCodeLabel } from '@/components/common/OrderCodeLabel'
import { DetailPanel } from '@/components/common/DetailPanel'
import { Section } from '@/components/common/Section'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { StatusBadge } from '@/components/common/StatusBadge'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { type EyeSide, type JobDetailResponse, type JobResponse, type QcGate } from '@/types/production'
import { DEFECT_STATUS, type DefectEye, type DefectReportDetailResponse, type DispositionCode, type QcInspectionRequest } from '@/types/quality'
import { StatStrip, StatTile } from '@/components/common/StatStrip'
import { formatDateTime } from '@/utils/format'
import { JobDetailPanel } from '@/domains/production/components/JobDetailPanel'
import { ScanJobInput } from '@/domains/production/components/ScanJobInput'
import { qcScanBlock } from '@/domains/production/constants/jobRules'
import { useQcPass } from '@/domains/production/hooks/useJobActions'
import { useJobDetail, useJobList } from '@/domains/production/hooks/useJobs'
import { useProductionStages } from '@/domains/production/hooks/useOrderSetup'
import { useProcessLogs } from '@/domains/production/hooks/useProcessLogs'
import { lastCompletedStageId, responsibleFromLog } from '@/domains/production/utils/stageLog'
import { DefectReportSummary } from '@/domains/quality/components/DefectReportSummary'
import { QcEyeInspectionTable } from '@/domains/quality/components/QcEyeInspectionTable'
import { QcReportForm, type QcReportValues } from '@/domains/quality/components/QcReportForm'
import { EMPTY_EYE_DRAFT, allPassed, failedEye, inspectionRequest, readingErrors, toEyeInspection, type EyeInspectionDraft } from '@/domains/quality/constants/qcPolicy'
import { useConfirmDefect, useDefectReports, useDismissDefect, useReportDefect } from '@/domains/quality/hooks/useDefectReport'
import { JOB_DISPLAY_STATUS, jobDisplayStatus } from '@/domains/production/constants/productionEnums'

const QUEUE_STATUSES = [JOB_DISPLAY_STATUS.WAITING_QC, JOB_DISPLAY_STATUS.STOPPED]
/** Queue filters: QC1 (stage 2 finished), QC2 (stage 5 finished), worker self-check reports (PENDING flow). */
const QUEUES = ['QC1', 'QC2', 'SELF_CHECK'] as const
type Queue = (typeof QUEUES)[number]
const queueOf = (job: JobResponse): Queue => jobDisplayStatus(job) === JOB_DISPLAY_STATUS.WAITING_QC ? job.qcGate ?? 'QC1' : 'SELF_CHECK'

/**
 * UC-QC-01/02 at the shared QC station: scan or pick a JOB waiting at QC1 / QC2 and record Pass or Fail (with a QC
 * report), or confirm / dismiss a worker's self-check report. No offline mode (GBR-QC-04): a failed save is entered again.
 */
export function QcStationPage() {
  const { t } = useTranslation('quality')
  const { t: tp } = useTranslation('production')
  const errorMessage = useApiErrorMessage()
  const [selectedId, setSelectedId] = useState<number | null>(null)
  const [notice, setNotice] = useState<{ status: 'success' | 'danger'; message: string; key: number } | null>(null)
  const notify = (status: 'success' | 'danger', message: string) => setNotice(current => ({ status, message, key: (current?.key ?? 0) + 1 }))
  // STOPPED JOBs without an open report are not QC work; the list keeps only the ones QC can act on.
  const queue = useJobList({ displayStatuses: QUEUE_STATUSES, size: 50 })
  // "Chờ QC1" = stage 2 finished, lenses IN_PRODUCTION / REWORK / WAITING_QC1; "Chờ QC2" = stage 5 finished, lenses PASS_1 /
  // WAITING_QC2 (QC_QUEUE_LENS). The server lists them as WAITING_QC with qcGate; TODO(BE-MISSING): a qcGate filter on GET /jobs.
  const waiting = (queue.data?.content ?? []).filter(job => !qcScanBlock(job))
  const [filter, setFilter] = useState<Queue | null>(null)
  const rows = filter ? waiting.filter(job => queueOf(job) === filter) : waiting

  const columns: DataTableColumn<JobResponse>[] = [
    { key: 'job', header: tp('job.columns.job'), cell: job => <span className="font-medium tabular-nums">{job.jobNumber}</span> },
    { key: 'order', header: t('disposition.fields.order'), cell: job => <OrderCodeLabel size="sm" code={job.orderCode} /> },
    { key: 'lens', header: t('disposition.fields.lens'), cell: job => job.lensName },
    {
      key: 'gate', header: t('qc.columns.checkpoint'), cell: job => jobDisplayStatus(job) === JOB_DISPLAY_STATUS.WAITING_QC
        ? <StatusBadge tone="info">{job.qcGate}</StatusBadge>
        : <StatusBadge tone="warning">{t('qc.selfCheck')}</StatusBadge>,
    },
    { key: 'since', header: t('qc.columns.since'), cell: job => formatDateTime(job.finishedAt) },
    { key: 'actions', header: '', cell: job => <Button size="sm" variant={job.id === selectedId ? 'primary' : 'outline'} onPress={() => setSelectedId(job.id)}>{t('qc.open')}</Button> },
  ]

  return <>
    <PageHeader title={t('qc.title')} description={t('qc.description')} />
    <section className="station-capture" aria-labelledby="qc-scan-heading">
      <div className="station-capture-intro">
        <div>
          <h2 id="qc-scan-heading" className="text-base">{tp('job.scan.label')}</h2>
          <p className="mt-1 text-sm leading-5 text-muted-foreground">{t('qc.scanHint')}</p>
        </div>
      </div>
      <ScanJobInput validate={qcScanBlock} onAccepted={job => setSelectedId(job.id)} />
    </section>
    {notice && <FeedbackNotice status={notice.status} message={notice.message} eventKey={notice.key} />}
    <StatStrip label={t('qc.queue')}>
      {QUEUES.map(code => <StatTile key={code} label={t(`qc.queues.${code}`)} value={waiting.filter(job => queueOf(job) === code).length}
        tone={code === 'SELF_CHECK' ? 'warning' : 'info'} selected={filter === code} onPress={() => setFilter(filter === code ? null : code)} />)}
    </StatStrip>

    <div className={selectedId !== null ? 'split-layout split-layout--wide-aside' : undefined}>
      <Section title={t('qc.queue')} flush actions={<span className="station-count tabular-nums">{rows.length}</span>}>
        {queue.error && <FeedbackNotice status="danger" message={errorMessage(queue.error)} eventKey={queue.errorUpdatedAt} />}
        <DataTable columns={columns} data={rows} getRowKey={job => job.id} selectedKey={selectedId} onRowClick={job => setSelectedId(job.id)} isLoading={queue.isLoading} emptyText={t('qc.emptyQueue')} />
      </Section>
      {selectedId !== null && <aside className="split-layout__aside min-w-0">
        <QcJobPanel key={selectedId} jobId={selectedId} onDone={message => { notify('success', message); setSelectedId(null) }} onClose={() => setSelectedId(null)} />
      </aside>}
    </div>
  </>
}

function QcJobPanel({ jobId, onDone, onClose }: { jobId: number; onDone: (message: string) => void; onClose: () => void }) {
  const { t } = useTranslation('quality')
  const { t: tp } = useTranslation('production')
  const errorMessage = useApiErrorMessage()
  const detail = useJobDetail(jobId)
  const stages = useProductionStages().data ?? []
  const logs = useProcessLogs({ jobId, size: 100 }).data?.content ?? []
  const openReport = useDefectReports({ jobId, statusCodes: [DEFECT_STATUS.WAITING_QC_CONFIRMATION], size: 1 }).data?.content[0] ?? null
  const pass = useQcPass()
  const [mode, setMode] = useState<'fail' | null>(null)

  if (detail.isLoading) return <p className="text-sm text-muted-foreground">{t('qc.loading')}</p>
  if (!detail.data) return detail.error ? <FeedbackNotice status="danger" message={errorMessage(detail.error)} eventKey={detail.errorUpdatedAt} /> : null
  const job = detail.data
  const atGate = jobDisplayStatus(job) === JOB_DISPLAY_STATUS.WAITING_QC
  const gate: QcGate = job.qcGate ?? 'QC1'
  const orderStages = stages.filter(stage => job.orderStageIds.includes(stage.id))
    .map(stage => ({ id: stage.id, name: tp(`stages.${stage.stageCode}`, { defaultValue: stage.stageName }) }))

  return <QcJobView job={job} atGate={atGate} gate={gate} openReport={openReport} orderStages={orderStages} logs={logs} stages={stages}
    pass={pass} mode={mode} setMode={setMode} onDone={onDone} onClose={onClose} />
}

/** Lenses of the JOB that wait at the gate (one row each); the prescription rows give the ordered values. */
function gateEyes(job: JobDetailResponse): EyeSide[] {
  const waiting = (job.lenses ?? []).filter(lens => lens.lensStatus === 'WAITING_QC1' || lens.lensStatus === 'WAITING_QC2').map(lens => lens.eye)
  return waiting.length ? waiting : job.eyes
}

function QcJobView({ job, atGate, gate, openReport, orderStages, logs, stages, pass, mode, setMode, onDone, onClose }: {
  job: JobDetailResponse; atGate: boolean; gate: QcGate; openReport: DefectReportDetailResponse | null
  orderStages: { id: number; name: string }[]; logs: Parameters<typeof responsibleFromLog>[0]; stages: Parameters<typeof JobDetailPanel>[0]['stages']
  pass: ReturnType<typeof useQcPass>; mode: 'fail' | null; setMode: (mode: 'fail' | null) => void
  onDone: (message: string) => void; onClose: () => void
}) {
  const { t } = useTranslation('quality')
  const errorMessage = useApiErrorMessage()
  const confirm = useConfirmDefect()
  const dismiss = useDismissDefect()
  const eyes = gateEyes(job)
  const [drafts, setDrafts] = useState<Partial<Record<EyeSide, EyeInspectionDraft>>>({})
  const [checked, setChecked] = useState(false)
  const rows = job.prescription.filter(row => eyes.includes(row.eye))
  const inspections = eyes.map(eye => toEyeInspection(eye, drafts[eye] ?? EMPTY_EYE_DRAFT))
  const incomplete = eyes.some(eye => (drafts[eye] ?? EMPTY_EYE_DRAFT).result === null) || inspections.some(row => Object.keys(readingErrors(row)).length > 0)
  const request: QcInspectionRequest = inspectionRequest(gate, inspections)
  const failEye: DefectEye | null = failedEye(inspections)

  const passed = (body: QcInspectionRequest) => pass.mutate({ jobId: job.id, ...body }, {
    onSuccess: updated => onDone(t(gate === 'QC2' ? 'qc.passedQc2' : 'qc.passedQc1', { job: updated.jobNumber })),
  })
  // "Đạt cả cặp": PASS for every eye at once, keeping any readings already typed.
  const passPair = () => {
    const next = Object.fromEntries(eyes.map(eye => [eye, { ...(drafts[eye] ?? EMPTY_EYE_DRAFT), result: 'PASS' as const }]))
    setDrafts(next)
    const all = eyes.map(eye => toEyeInspection(eye, next[eye]))
    if (all.some(row => Object.keys(readingErrors(row)).length > 0)) { setChecked(true); return }
    passed(inspectionRequest(gate, all))
  }
  const save = () => {
    setChecked(true)
    if (incomplete) return
    if (allPassed(inspections)) passed(request)
    else setMode('fail')
  }

  const handleDismiss = () => {
    if (!openReport) return
    dismiss.mutate({ reportId: openReport.id, reason: 'Không phải lỗi' }, {
      onSuccess: () => onDone(t('qc.dismissed', { job: job.jobNumber })),
    })
  }

  const handleConfirm = () => {
    if (!openReport) return
    confirm.mutate({
      reportId: openReport.id,
      defectCodeId: openReport.defectCode?.id ?? 1,
      eye: openReport.eye,
      originStageId: openReport.originStage?.id ?? job.stage.id,
      responsibleEmployeeId: openReport.responsible?.employeeId ?? null,
      description: openReport.description ?? '',
      qcRecommendation: (openReport.qcRecommendation as DispositionCode) || 'REWORK',
    }, {
      onSuccess: () => onDone(t('qc.confirmed', { job: job.jobNumber, level: 'FAIL 1' })),
    })
  }

  return <section className="section-panel p-5 sm:p-6" aria-labelledby="qc-job-heading">
    <header className="mb-5 flex flex-wrap items-center justify-between gap-3">
      <h2 id="qc-job-heading" className="text-lg font-semibold tabular-nums">
        {t('qc.jobTitle', { job: job.jobNumber })} · {atGate ? job.qcGate : t('qc.selfCheck')}
      </h2>
      <Button size="sm" variant="ghost" onPress={onClose}>{t('disposition.close')}</Button>
    </header>
    {pass.error && <FeedbackNotice status="danger" message={errorMessage(pass.error)} eventKey={pass.failureCount} />}
    {confirm.error && <FeedbackNotice status="danger" message={errorMessage(confirm.error)} eventKey={confirm.failureCount} />}
    {dismiss.error && <FeedbackNotice status="danger" message={errorMessage(dismiss.error)} eventKey={dismiss.failureCount} />}
    {/* UC-QC-01/02: one result per eye (qc_inspection per job_lens) with the readings next to the ordered prescription and prism. */}
    {atGate && <div className="mb-6 grid gap-3">
      <h3 className="text-sm font-medium">{t('qc.inspection.heading', { gate })}</h3>
      <QcEyeInspectionTable prescription={rows} value={drafts} onChange={(eye, draft) => setDrafts(current => ({ ...current, [eye]: draft }))}
        disabled={pass.isPending} showErrors={checked} />
      <p className="text-xs text-muted-foreground">{t('qc.inspection.hint')}</p>
    </div>}
    <JobDetailPanel job={job} stages={stages} logs={logs} />

    {!atGate && openReport && <div className="mt-6 rounded-md border border-warning/40 p-4">
      <h3 className="mb-3 text-sm font-medium">{t('qc.selfCheckReport')}</h3>
      <DefectReportSummary report={openReport} />
    </div>}

    <div className="mt-6 flex flex-wrap justify-end gap-3">
      {atGate && <>
        <Button variant="outline" onPress={save} isDisabled={pass.isPending}>{t('qc.inspection.save')}</Button>
        <Button variant="primary" onPress={passPair} isPending={pass.isPending}>{t('qc.inspection.passPair', { gate })}</Button>
      </>}
      {!atGate && openReport && <>
        <Button variant="outline" onPress={handleDismiss} isPending={dismiss.isPending} isDisabled={confirm.isPending}>
          {t('qc.dismiss')}
        </Button>
        <Button variant="danger" onPress={handleConfirm} isPending={confirm.isPending} isDisabled={dismiss.isPending}>
          {t('qc.confirm')}
        </Button>
      </>}
    </div>

    <DetailPanel size="lg" form open={mode === 'fail'} onClose={() => setMode(null)} title={t('qc.failTitle', { job: job.jobNumber })}>
      <div>
        {mode === 'fail' && failEye && <FailForm job={job} gate={gate} eye={failEye} inspection={request} stages={orderStages} logs={logs} onCancel={() => setMode(null)} onDone={onDone} />}
      </div>
    </DetailPanel>
  </section>
}

interface FormProps {
  job: JobDetailResponse
  stages: { id: number; name: string }[]
  logs: Parameters<typeof responsibleFromLog>[0]
  onCancel: () => void
  onDone: (message: string) => void
}

/**
 * QC FAIL at QC1 / QC2: defect_report of the JOB for the FAIL eye(s) with the per-eye results; the failed lenses become
 * FAIL_1 / FAIL_2, a passed lens PASS_1 / PASS_2, and the JOB waits for the Lab Leader.
 */
function FailForm({ job, gate, eye, inspection, stages, logs, onCancel, onDone }: FormProps & { gate: QcGate; eye: DefectEye; inspection: QcInspectionRequest }) {
  const { t } = useTranslation('quality')
  const report = useReportDefect()
  const origin = lastCompletedStageId(logs) ?? job.stage.id
  const submit = (values: QcReportValues, photos: File[]) => report.mutate({ jobId: job.id, photos, ...values, eye, inspection }, {
    onSuccess: () => onDone(t('qc.failed', { job: job.jobNumber, level: gate === 'QC2' ? 'FAIL 2' : 'FAIL 1' })),
  })
  return <QcReportForm stages={stages} suggestResponsible={stageId => responsibleFromLog(logs, stageId)} arCoated={job.arCoated} fixedEye={eye} allowPhotos
    initial={{ originStageId: origin, responsibleEmployeeId: responsibleFromLog(logs, origin) ?? undefined }}
    submitLabel={t('qc.saveFail')} isPending={report.isPending} error={report.error} failureCount={report.failureCount} onSubmit={submit} onCancel={onCancel} />
}
