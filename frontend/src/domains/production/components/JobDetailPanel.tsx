import { useTranslation } from 'react-i18next'
import { DescriptionItem as Field, DescriptionList } from '@/components/common/DescriptionList'
import { PowerTable } from '@/components/common/PowerTable'
import { StatusBadge } from '@/components/common/StatusBadge'
import { type JobDetailResponse, type ProcessLogResponse, type ProductionStageResponse } from '@/types/production'
import { formatDateTime } from '@/utils/format'
import { sortStages } from '../constants/orderStages'
import { JOB_DISPLAY_STATUS, jobDisplayStatus } from '../constants/productionEnums'

type StepState = 'done' | 'current' | 'pending' | 'skipped'

/** Progress over the stages of the order (rx_order_stage): stages before the current one are done; a finished JOB has every stage done. */
function stageStates(job: JobDetailResponse, stages: readonly ProductionStageResponse[]): { stage: ProductionStageResponse; state: StepState }[] {
  const orderStages = sortStages(stages).filter(stage => job.orderStageIds.includes(stage.id))
  const current = orderStages.findIndex(stage => stage.id === job.stage.id)
  return sortStages(stages).map(stage => {
    const index = orderStages.findIndex(item => item.id === stage.id)
    if (index < 0) return { stage, state: 'skipped' }
    if (jobDisplayStatus(job) === JOB_DISPLAY_STATUS.FINISHED || index < current) return { stage, state: 'done' }
    return { stage, state: index === current ? 'current' : 'pending' }
  })
}

/**
 * Read-only JOB view shared by the item detail (UC-LL-07 / UC-QC-03) and the QC station: prescription (R / L in
 * separate rows, GBR-LL-05), blank, progress over the order stages with QC1 / QC2, stage history with worker, machine and times.
 * No price, dealer or customer data.
 */
export function JobDetailPanel({ job, stages, logs }: { job: JobDetailResponse; stages: readonly ProductionStageResponse[]; logs: readonly ProcessLogResponse[] }) {
  const { t } = useTranslation('production')
  const stageName = (stage: { stageCode: string; stageName: string }) => t(`stages.${stage.stageCode}`, { defaultValue: stage.stageName })
  return <div className="grid gap-6">
    <DescriptionList columns={4}>
      <Field label={t('jobDetail.order')}>{job.orderCode}</Field>
      <Field label={t('jobDetail.lens')}>{job.lensName} · {job.refractiveIndex}</Field>
      <Field label={t('jobDetail.coating')}>{job.coatingName}</Field>
      <Field label={t('jobDetail.blank')}>{job.blankCode ?? '-'}</Field>
      <Field label={t('jobDetail.status')}>{t(`job.status.${jobDisplayStatus(job)}`)}{job.qcGate ? ` · ${job.qcGate}` : ''}</Field>
      <Field label={t('jobDetail.owner')}>{job.owner ? `${job.owner.name} · ${formatDateTime(job.startedAt)}` : '-'}</Field>
      <Field label={t('jobDetail.reworkCount')}>{job.reworkCount}</Field>
      <Field label={t('jobDetail.attempts')}>
        {job.replacesJob ? t('jobDetail.replaces', { job: job.replacesJob.jobNumber }) : null}
        {job.replacedBy ? t('jobDetail.replacedBy', { job: job.replacedBy.jobNumber }) : null}
        {!job.replacesJob && !job.replacedBy ? '-' : null}
      </Field>
    </DescriptionList>

    <PowerTable rows={job.prescription} showQuantity label={t('jobDetail.jobTitle', { job: job.jobNumber })} />

    <section aria-labelledby={`stages-${job.id}`}>
      <h3 id={`stages-${job.id}`} className="mb-3 text-sm font-medium">{t('jobDetail.stages')}</h3>
      {/* Columns follow the width of the panel / dialog (job-route container in globals.css), not the screen. */}
      <div className="job-route"><ol className="job-route__steps">
        {stageStates(job, stages).map(({ stage, state }) => {
          return <li key={stage.id} className={`rounded-lg border px-3 py-2.5 text-sm ${state === 'current' ? 'border-brand bg-brand/5 shadow-[inset_3px_0_0_var(--brand)]' : state === 'skipped' ? 'border-dashed border-border text-muted-foreground' : 'border-border'}`}>
            <span className="flex items-center gap-2"><span className="font-medium">{stage.seqNo}. {stageName(stage)}</span></span>
            <span className="mt-1 block text-xs text-muted-foreground">
              {t(`jobDetail.state.${state}`)}
            </span>
          </li>
        })}
      </ol></div>
    </section>

    <section aria-labelledby={`history-${job.id}`}>
      <h3 id={`history-${job.id}`} className="mb-3 text-sm font-medium">{t('jobDetail.history')}</h3>
      {logs.length === 0 ? <p className="text-sm text-muted-foreground">{t('jobDetail.noHistory')}</p>
        : <div className="overflow-x-auto">
          <table className="power-table">
            <thead><tr>
              {(['stage', 'worker', 'time', 'machine', 'qty'] as const).map(column => <th key={column} scope="col">{t(`jobDetail.columns.${column}`)}</th>)}
            </tr></thead>
            <tbody>{logs.map(log => <tr key={log.id}>
              <td>{stageName(log.stage)}</td>
              <td>{log.worker.name}</td>
              <td>
                {formatDateTime(log.startedAt)} → {formatDateTime(log.finishedAt)}
                {log.fastFlag && <span className="ml-2 inline-block"><StatusBadge tone="warning">{t('stageLog.fast')}</StatusBadge></span>}
                {log.isRework && <span className="ml-2 inline-block"><StatusBadge tone="info">{t('stageLog.rework')}</StatusBadge></span>}
                {log.status === 'STOPPED' && <span className="ml-2 inline-block"><StatusBadge tone="danger">{t('stageLog.stopped')}</StatusBadge></span>}
              </td>
              <td>{log.machine ?? '-'}</td>
              <td>{log.okQty} / {log.ngQty}</td>
            </tr>)}</tbody>
          </table>
        </div>}
    </section>
  </div>
}
