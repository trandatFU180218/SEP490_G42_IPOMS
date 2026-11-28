import { useTranslation } from 'react-i18next'
import { DetailGroup, DetailGroups, DetailRow } from '@/components/common/DetailGroups'
import { DetailTimeline } from '@/components/common/DetailLayout'
import { PowerTable } from '@/components/common/PowerTable'
import { StatusBadge } from '@/components/common/StatusBadge'
import { type JobDetailResponse, type ProcessLogResponse, type ProductionStageResponse } from '@/types/production'
import { sortStages } from '../constants/orderStages'
import { JOB_DISPLAY_STATUS, jobDisplayStatus } from '../constants/productionEnums'
import { DateTime } from '@/components/common/DateTime'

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
    <DetailGroups>
      <DetailGroup title={t('jobDetail.groups.lens')}>
        <DetailRow label={t('jobDetail.order')} numeric>{job.orderCode}</DetailRow>
        <DetailRow label={t('jobDetail.lens')}>{job.lensName} · {job.refractiveIndex}</DetailRow>
        <DetailRow label={t('jobDetail.coating')}>{job.coatingName}</DetailRow>
        <DetailRow label={t('jobDetail.blank')} numeric>{job.blankCode}</DetailRow>
      </DetailGroup>
      <DetailGroup title={t('jobDetail.groups.progress')}>
        <DetailRow label={t('jobDetail.status')}>{t(`job.status.${jobDisplayStatus(job)}`)}{job.qcGate ? ` · ${job.qcGate}` : ''}</DetailRow>
        <DetailRow label={t('jobDetail.owner')}>{job.owner ? <>{job.owner.name}<span className="block tabular-nums text-muted-foreground"><DateTime value={job.startedAt} /></span></> : null}</DetailRow>
        <DetailRow label={t('jobDetail.reworkCount')} numeric>{job.reworkCount}</DetailRow>
        <DetailRow label={t('jobDetail.attempts')}>{job.replacesJob ? t('jobDetail.replaces', { job: job.replacesJob.jobNumber }) : job.replacedBy ? t('jobDetail.replacedBy', { job: job.replacedBy.jobNumber }) : null}</DetailRow>
      </DetailGroup>
    </DetailGroups>

    <PowerTable rows={job.prescription} showQuantity label={t('jobDetail.jobTitle', { job: job.jobNumber })} />

    <section aria-labelledby={`stages-${job.id}`}>
      <h3 id={`stages-${job.id}`} className="mb-3 text-sm font-medium">{t('jobDetail.stages')}</h3>
      {/* User 19/11: a vertical timeline (done / current / not yet; a stage the order skips is shown muted with its note). */}
      <DetailTimeline label={t('jobDetail.stages')} steps={stageStates(job, stages).map(({ stage, state }) => ({
        key: String(stage.id), label: `${stage.seqNo}. ${stageName(stage)}`, meta: t(`jobDetail.state.${state}`),
        state: state === 'done' ? 'done' : state === 'current' ? 'current' : 'todo' }))} />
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
                <DateTime value={log.startedAt} /> → <DateTime value={log.finishedAt} />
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
