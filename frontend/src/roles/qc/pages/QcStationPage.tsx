import { Button, Label, TextArea, TextField } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { OrderCodeLabel } from '@/components/common/OrderCodeLabel'
import { AppModal } from '@/components/common/AppModal'
import { DetailPanel } from '@/components/common/DetailPanel'
import { Section } from '@/components/common/Section'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { StatusBadge } from '@/components/common/StatusBadge'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { type JobDetailResponse, type JobResponse } from '@/types/production'
import { DEFECT_STATUS, type DefectReportDetailResponse } from '@/types/quality'
import { formatDateTime } from '@/utils/format'
import { JobDetailPanel } from '@/domains/production/components/JobDetailPanel'
import { ScanJobInput } from '@/domains/production/components/ScanJobInput'
import { qcScanBlock } from '@/domains/production/constants/jobRules'
import { useQcPass } from '@/domains/production/hooks/useJobActions'
import { useJobDetail, useJobList } from '@/domains/production/hooks/useJobs'
import { isQcStageCode } from '@/domains/production/constants/orderStages'
import { useProductionStages } from '@/domains/production/hooks/useOrderSetup'
import { useProcessLogs } from '@/domains/production/hooks/useProcessLogs'
import { lastCompletedStageId, responsibleFromLog } from '@/domains/production/utils/stageLog'
import { DefectReportSummary } from '@/domains/quality/components/DefectReportSummary'
import { QcReportForm, type QcReportValues } from '@/domains/quality/components/QcReportForm'
import { DISMISS_REASON_MAX_LENGTH, QC_CAN_DISMISS_SELF_CHECK } from '@/domains/quality/constants/qcPolicy'
import { useConfirmDefect, useDefectReports, useDismissDefect, useReportDefect } from '@/domains/quality/hooks/useDefectReport'
import { JOB_DISPLAY_STATUS, jobDisplayStatus } from '@/domains/production/constants/productionEnums'

const QUEUE_STATUSES = [JOB_DISPLAY_STATUS.WAITING_QC, JOB_DISPLAY_STATUS.STOPPED]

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
  const rows = (queue.data?.content ?? []).filter(job => !qcScanBlock(job))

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
  const [mode, setMode] = useState<'fail' | 'confirm' | 'dismiss' | null>(null)

  if (detail.isLoading) return <p className="text-sm text-muted-foreground">{t('qc.loading')}</p>
  if (!detail.data) return detail.error ? <FeedbackNotice status="danger" message={errorMessage(detail.error)} eventKey={detail.errorUpdatedAt} /> : null
  const job = detail.data
  const atGate = jobDisplayStatus(job) === JOB_DISPLAY_STATUS.WAITING_QC
  // A defect comes from a production stage, never from the QC stages themselves (8 stages, develop 2c472b6).
  const stageIds = job.orderStageIds ?? (job as any).routeStageIds ?? []
  const orderStages = stages.filter(stage => stageIds.includes(stage.id) && !isQcStageCode(stage.stageCode))
    .map(stage => ({ id: stage.id, name: tp(`stages.${stage.stageCode}`, { defaultValue: stage.stageName }) }))

  const doPass = () => pass.mutate(job.id, {
    onSuccess: updated => onDone(t(job.qcGate === 'QC2' ? 'qc.passedQc2' : 'qc.passedQc1', { job: updated.jobNumber })),
  })

  return <section className="section-panel p-5 sm:p-6" aria-labelledby="qc-job-heading">
    <header className="mb-5 flex flex-wrap items-center justify-between gap-3">
      <h2 id="qc-job-heading" className="text-lg font-semibold tabular-nums">
        {t('qc.jobTitle', { job: job.jobNumber })} · {atGate ? job.qcGate : t('qc.selfCheck')}
      </h2>
      <Button size="sm" variant="ghost" onPress={onClose}>{t('disposition.close')}</Button>
    </header>
    {pass.error && <FeedbackNotice status="danger" message={errorMessage(pass.error)} eventKey={pass.failureCount} />}
    <JobDetailPanel job={job} stages={stages} logs={logs} />

    {!atGate && openReport && <div className="mt-6 rounded-md border border-warning/40 p-4">
      <h3 className="mb-3 text-sm font-medium">{t('qc.selfCheckReport')}</h3>
      <DefectReportSummary report={openReport} />
    </div>}

    <div className="mt-6 flex flex-wrap justify-end gap-3">
      {atGate && <>
        <Button variant="danger" onPress={() => setMode('fail')} isDisabled={pass.isPending}>{t('qc.fail')}</Button>
        <Button variant="primary" onPress={doPass} isPending={pass.isPending}>{t('qc.pass', { gate: job.qcGate })}</Button>
      </>}
      {!atGate && openReport && <>
        {/* PENDING: chờ DN chốt - xem qcPolicy.ts (QC_CAN_DISMISS_SELF_CHECK) */}
        {QC_CAN_DISMISS_SELF_CHECK && <Button variant="outline" onPress={() => setMode('dismiss')}>{t('qc.dismiss')}</Button>}
        <Button variant="danger" onPress={() => setMode('confirm')}>{t('qc.confirm')}</Button>
      </>}
    </div>

    <DetailPanel size="lg" form open={mode === 'fail' || mode === 'confirm'} onClose={() => setMode(null)} title={t(mode === 'confirm' ? 'qc.confirmTitle' : 'qc.failTitle', { job: job.jobNumber })}>
      <div>
        {mode === 'fail' && <FailForm job={job} stages={orderStages} logs={logs} onCancel={() => setMode(null)} onDone={onDone} />}
        {mode === 'confirm' && openReport && <ConfirmForm job={job} report={openReport} stages={orderStages} logs={logs} onCancel={() => setMode(null)} onDone={onDone} />}
      </div>
    </DetailPanel>
    <AppModal form open={mode === 'dismiss'} onClose={() => setMode(null)} title={t('qc.dismissTitle', { job: job.jobNumber })}>
      {mode === 'dismiss' && openReport && <DismissForm report={openReport} onCancel={() => setMode(null)} onDone={onDone} />}
    </AppModal>
  </section>
}

interface FormProps {
  job: JobDetailResponse
  stages: { id: number; name: string }[]
  logs: Parameters<typeof responsibleFromLog>[0]
  onCancel: () => void
  onDone: (message: string) => void
}

/** QC FAIL at QC1 / QC2: the report is confirmed at once, FAIL 1 / FAIL 2, and the JOB is locked for the Lab Leader. */
function FailForm({ job, stages, logs, onCancel, onDone }: FormProps) {
  const { t } = useTranslation('quality')
  const report = useReportDefect()
  const origin = lastCompletedStageId(logs)
  const submit = (values: QcReportValues, photos: File[]) => report.mutate({ jobId: job.id, photos, ...values }, {
    onSuccess: () => onDone(t('qc.failed', { job: job.jobNumber, level: job.qcGate === 'QC2' ? 'FAIL 2' : 'FAIL 1' })),
  })
  return <QcReportForm stages={stages} suggestResponsible={stageId => responsibleFromLog(logs, stageId)} arCoated={job.arCoated} allowPhotos
    initial={{ originStageId: origin ?? undefined, responsibleEmployeeId: origin !== null ? responsibleFromLog(logs, origin) ?? undefined : undefined }}
    submitLabel={t('qc.saveFail')} isPending={report.isPending} error={report.error} failureCount={report.failureCount} onSubmit={submit} onCancel={onCancel} />
}

/** Confirm a worker's self-check report; QC may correct every field. */
function ConfirmForm({ job, report, stages, logs, onCancel, onDone }: FormProps & { report: DefectReportDetailResponse }) {
  const { t } = useTranslation('quality')
  const confirm = useConfirmDefect()
  const submit = (values: QcReportValues) => confirm.mutate({ reportId: report.id, ...values }, {
    onSuccess: updated => onDone(t('qc.confirmed', { job: job.jobNumber, level: updated.failLevel === 'FAIL_2' ? 'FAIL 2' : 'FAIL 1' })),
  })
  return <QcReportForm stages={stages} suggestResponsible={stageId => responsibleFromLog(logs, stageId)} arCoated={job.arCoated} allowPhotos={false}
    initial={{
      defectCodeId: report.defectCode.id, eye: report.eye, originStageId: report.originStage?.id, responsibleEmployeeId: report.responsible?.employeeId,
      description: report.description, measurements: report.measurements,
    }}
    submitLabel={t('qc.confirm')} isPending={confirm.isPending} error={confirm.error} failureCount={confirm.failureCount} onSubmit={submit} onCancel={onCancel} />
}

function DismissForm({ report, onCancel, onDone }: { report: DefectReportDetailResponse; onCancel: () => void; onDone: (message: string) => void }) {
  const { t } = useTranslation('quality')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const dismiss = useDismissDefect()
  const [reason, setReason] = useState('')
  const [submitted, setSubmitted] = useState(false)
  const invalid = !reason.trim()
  return <form noValidate className="grid gap-5" onSubmit={event => {
    event.preventDefault()
    setSubmitted(true)
    if (invalid) return
    dismiss.mutate({ reportId: report.id, reason: reason.trim() }, { onSuccess: () => onDone(t('qc.dismissed', { job: report.jobNumber })) })
  }}>
    <p className="text-sm leading-6 text-muted-foreground">{t('qc.dismissDescription')}</p>
    {dismiss.error && <FeedbackNotice status="danger" message={errorMessage(dismiss.error)} eventKey={dismiss.failureCount} />}
    <TextField className="w-full gap-2" isInvalid={submitted && invalid} isDisabled={dismiss.isPending} validationBehavior="aria" value={reason} onChange={setReason}>
      <Label className="text-sm font-medium">{t('qc.dismissReason')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></Label>
      <TextArea rows={3} maxLength={DISMISS_REASON_MAX_LENGTH} />
      {submitted && invalid && <p role="alert" className="text-sm text-destructive">{t('qc.validation.reasonRequired')}</p>}
    </TextField>
    <div className="dialog-actions flex justify-end gap-3">
      <Button variant="outline" onPress={onCancel} isDisabled={dismiss.isPending}>{tc('cancel')}</Button>
      <Button type="submit" variant="primary" isPending={dismiss.isPending}>{t('qc.dismiss')}</Button>
    </div>
  </form>
}
