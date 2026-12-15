import { Button } from '@heroui/react'
import { useRef, useState } from 'react'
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
import { type DefectEye, type QcInspectionRequest } from '@/types/quality'
import { StatStrip, StatTile } from '@/components/common/StatStrip'
import { JobDetailPanel } from '@/domains/production/components/JobDetailPanel'
import { ScanJobInput } from '@/domains/production/components/ScanJobInput'
import { qcScanBlock } from '@/domains/production/constants/jobRules'
import { useQcPass } from '@/domains/production/hooks/useJobActions'
import { useJobDetail, useJobList } from '@/domains/production/hooks/useJobs'
import { useProductionStages } from '@/domains/production/hooks/useOrderSetup'
import { useProcessLogs } from '@/domains/production/hooks/useProcessLogs'
import { lastCompletedStageId, responsibleFromLog } from '@/domains/production/utils/stageLog'
import { QcEyeInspectionTable } from '@/domains/quality/components/QcEyeInspectionTable'
import { QcReportForm, type QcReportValues } from '@/domains/quality/components/QcReportForm'
import { EMPTY_EYE_DRAFT, allPassed, failedEye, inspectionRequest, readingErrors, toEyeInspection, type EyeInspectionDraft } from '@/domains/quality/constants/qcPolicy'
import { useReportDefect } from '@/domains/quality/hooks/useDefectReport'
import { JOB_DISPLAY_STATUS } from '@/domains/production/constants/productionEnums'
import { DateTime } from '@/components/common/DateTime'
import { QcOrderSpecs } from '../components/QcOrderSpecs'

const QUEUE_STATUSES = [JOB_DISPLAY_STATUS.WAITING_QC]
/** Queue filters: QC1 (stage 2 finished), QC2 (stage 4 finished). */
const QUEUES = ['QC1', 'QC2'] as const
type Queue = (typeof QUEUES)[number]
const queueOf = (job: JobResponse): Queue => job.qcGate ?? 'QC1'

/**
 * UC-QC-01/02 at the shared QC station: scan or pick a JOB waiting at QC1 / QC2 and record Pass or Fail (with a QC
 * report). No offline mode (GBR-QC-04): a failed save is entered again.
 */
export function QcStationPage() {
  const { t } = useTranslation('quality')
  const { t: tp } = useTranslation('production')
  const errorMessage = useApiErrorMessage()
  const [selectedId, setSelectedId] = useState<number | null>(null)
  const [notice, setNotice] = useState<{ status: 'success' | 'danger'; message: string; key: number } | null>(null)
  const notify = (status: 'success' | 'danger', message: string) => setNotice(current => ({ status, message, key: (current?.key ?? 0) + 1 }))
  const queue = useJobList({ displayStatuses: QUEUE_STATUSES, size: 50 })
  const waiting = (queue.data?.content ?? []).filter(job => !qcScanBlock(job))
  const [filter, setFilter] = useState<Queue | null>(null)
  const rows = filter ? waiting.filter(job => queueOf(job) === filter) : waiting

  const columns: DataTableColumn<JobResponse>[] = [
    { key: 'job', header: tp('job.columns.job'), cell: job => <span className="font-medium tabular-nums">{job.jobNumber}</span> },
    { key: 'order', header: t('disposition.fields.order'), cell: job => <OrderCodeLabel size="sm" code={job.orderCode} /> },
    { key: 'lens', header: t('disposition.fields.lens'), cell: job => job.lensName },
    {
      key: 'gate', header: t('qc.columns.checkpoint'), cell: job => <StatusBadge tone="info">{job.qcGate ?? 'QC1'}</StatusBadge>,
    },
    { key: 'since', header: t('qc.columns.since'), cell: job => <DateTime value={job.finishedAt} /> },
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
        tone="info" selected={filter === code} onPress={() => setFilter(filter === code ? null : code)} />)}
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
  const pass = useQcPass()
  const [failTarget, setFailTarget] = useState<{ eye: DefectEye; inspection: QcInspectionRequest } | null>(null)

  if (detail.isLoading) return <p className="text-sm text-muted-foreground">{t('qc.loading')}</p>
  if (!detail.data) return detail.error ? <FeedbackNotice status="danger" message={errorMessage(detail.error)} eventKey={detail.errorUpdatedAt} /> : null
  const job = detail.data
  const gate: QcGate = job.qcGate ?? 'QC1'
  const orderStages = stages.filter(stage => job.orderStageIds.includes(stage.id))
    .map(stage => ({ id: stage.id, name: tp(`stages.${stage.stageCode}`, { defaultValue: stage.stageName }) }))

  return <QcJobView job={job} gate={gate} orderStages={orderStages} logs={logs} stages={stages}
    pass={pass} failTarget={failTarget} setFailTarget={setFailTarget} onDone={onDone} onClose={onClose} />
}

/** Lenses of the JOB that wait at the gate (one row each); the prescription rows give the ordered values. */
function gateEyes(job: JobDetailResponse): EyeSide[] {
  const waiting = (job.lenses ?? []).filter(lens => lens.lensStatus === 'WAITING_QC1' || lens.lensStatus === 'WAITING_QC2').map(lens => lens.eye)
  return waiting.length ? waiting : job.eyes
}

function QcJobView({ job, gate, orderStages, logs, stages, pass, failTarget, setFailTarget, onDone, onClose }: {
  job: JobDetailResponse; gate: QcGate
  orderStages: { id: number; name: string }[]; logs: Parameters<typeof responsibleFromLog>[0]; stages: Parameters<typeof JobDetailPanel>[0]['stages']
  pass: ReturnType<typeof useQcPass>
  failTarget: { eye: DefectEye; inspection: QcInspectionRequest } | null
  setFailTarget: (target: { eye: DefectEye; inspection: QcInspectionRequest } | null) => void
  onDone: (message: string) => void; onClose: () => void
}) {
  const { t } = useTranslation('quality')
  const errorMessage = useApiErrorMessage()
  const eyes = gateEyes(job)
  const [drafts, setDrafts] = useState<Partial<Record<EyeSide, EyeInspectionDraft>>>({})
  const [checked, setChecked] = useState(false)
  const rows = job.prescription.filter(row => eyes.includes(row.eye))
  const inspections = eyes.map(eye => toEyeInspection(eye, drafts[eye] ?? EMPTY_EYE_DRAFT))
  const incomplete = eyes.some(eye => (drafts[eye] ?? EMPTY_EYE_DRAFT).result === null) || inspections.some(row => Object.keys(readingErrors(row)).length > 0)
  const request: QcInspectionRequest = inspectionRequest(gate, inspections)
  const failEye: DefectEye | null = failedEye(inspections)

  const passed = (body: QcInspectionRequest) => pass.mutate({ jobId: job.id, ...body }, {
    onSuccess: updated => onDone((gate === 'QC2' ? t('qc.passedQc2', { job: updated.jobNumber }) : t('qc.passedQc1', { job: updated.jobNumber }))),
  })
  // The buttons sit far below the table that shows the errors, so bring the table back into view.
  const inspectionRef = useRef<HTMLDivElement>(null)
  const showInspectionErrors = () => {
    setChecked(true)
    inspectionRef.current?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  }
  // "Đạt cả cặp": PASS for every eye at once, keeping any readings already typed.
  const passPair = () => {
    const next = Object.fromEntries(eyes.map(eye => [eye, { ...(drafts[eye] ?? EMPTY_EYE_DRAFT), result: 'PASS' as const }]))
    setDrafts(next)
    const all = eyes.map(eye => toEyeInspection(eye, next[eye]))
    if (all.some(row => Object.keys(readingErrors(row)).length > 0)) { showInspectionErrors(); return }
    passed(inspectionRequest(gate, all))
  }
  const save = () => {
    setChecked(true)
    if (incomplete) { showInspectionErrors(); return }
    if (allPassed(inspections)) passed(request)
    else if (failEye) setFailTarget({ eye: failEye, inspection: request })
  }

  return <section className="section-panel p-5 sm:p-6" aria-labelledby="qc-job-heading">
    <header className="mb-5 flex flex-wrap items-center justify-between gap-3">
      <h2 id="qc-job-heading" className="text-lg font-semibold tabular-nums">
        {t('qc.jobTitle', { job: job.jobNumber })} · {gate}
      </h2>
      <Button size="sm" variant="ghost" onPress={onClose}>{t('disposition.close')}</Button>
    </header>
    {pass.error && <FeedbackNotice status="danger" message={errorMessage(pass.error)} eventKey={pass.failureCount} />}
    {/* UC-QC-01/02: one result per eye (qc_inspection per job_lens) with the readings next to the ordered prescription and prism. */}
    <div ref={inspectionRef} className="mb-6 grid gap-3">
      <h3 className="text-sm font-medium">{t('qc.inspection.heading', { gate })}</h3>
      <QcEyeInspectionTable prescription={rows} value={drafts} onChange={(eye, draft) => setDrafts(current => ({ ...current, [eye]: draft }))}
        disabled={pass.isPending} showErrors={checked} />
      <p className="text-xs text-muted-foreground">{t('qc.inspection.hint')}</p>
    </div>
    <JobDetailPanel job={job} stages={stages} logs={logs} />
    {/* User 29/11: the same specifications as the item detail, without the defect history. */}
    <div className="mt-6"><QcOrderSpecs orderId={job.orderId} itemId={job.itemId} /></div>

    {/* User 30/11: the result buttons close the panel, after all the data to be read. */}
    <div className="mt-6 flex flex-wrap justify-end gap-3">
      <Button variant="outline" onPress={save} isDisabled={pass.isPending}>{t('qc.inspection.save')}</Button>
      <Button variant="primary" onPress={passPair} isPending={pass.isPending}>{t('qc.inspection.passPair', { gate })}</Button>
    </div>

    <DetailPanel size="lg" form open={failTarget !== null} onClose={() => setFailTarget(null)} title={t('qc.failTitle', { job: job.jobNumber })}>
      <div>
        {failTarget && <FailForm job={job} gate={gate} eye={failTarget.eye} inspection={failTarget.inspection} stages={orderStages} logs={logs} onCancel={() => setFailTarget(null)} onDone={message => { setFailTarget(null); onDone(message) }} />}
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
  return <QcReportForm stages={stages} suggestResponsible={stageId => responsibleFromLog(logs, stageId, eye)} arCoated={job.arCoated} fixedEye={eye} requireResponsible allowPhotos
    initial={{ originStageId: origin, responsibleEmployeeId: responsibleFromLog(logs, origin, eye) ?? undefined }}
    submitLabel={t('qc.saveFail')} isPending={report.isPending} error={report.error} failureCount={report.failureCount} onSubmit={submit} onCancel={onCancel} />
}
