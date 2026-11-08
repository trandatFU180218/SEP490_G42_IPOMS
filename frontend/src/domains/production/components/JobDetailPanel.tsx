import { Check, Circle, CircleDot, Minus, Zap } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { StatusBadge } from '@/components/common/StatusBadge'
import { JOB_STATUS, type JobDetailResponse, type ProcessLogResponse, type ProductionStageResponse } from '@/types/production'
import { formatDateTime } from '@/utils/format'
import { STAGE_CODE, sortStages } from '../constants/productionRoute'

const signed = (value: number | null) => value === null ? '—' : `${value > 0 ? '+' : ''}${value.toFixed(2)}`

function Field({ label, children }: { label: string; children: ReactNode }) {
  return <div className="min-w-0"><dt className="text-xs text-muted-foreground">{label}</dt><dd className="mt-0.5 text-sm">{children}</dd></div>
}

type StepState = 'done' | 'current' | 'pending' | 'skipped'

/** Route progress: stages before the current one are done; a finished JOB has every stage done. */
function routeStates(job: JobDetailResponse, stages: readonly ProductionStageResponse[]): { stage: ProductionStageResponse; state: StepState }[] {
  const route = sortStages(stages).filter(stage => job.routeStageIds.includes(stage.id))
  const current = route.findIndex(stage => stage.id === job.stage.id)
  return sortStages(stages).map(stage => {
    const index = route.findIndex(item => item.id === stage.id)
    if (index < 0) return { stage, state: 'skipped' }
    if (job.status === JOB_STATUS.FINISHED || index < current) return { stage, state: 'done' }
    return { stage, state: index === current ? 'current' : 'pending' }
  })
}

const ICON = { done: Check, current: CircleDot, pending: Circle, skipped: Minus }

/**
 * Read-only JOB view shared by the item detail (UC-LL-07 / UC-QC-03) and the QC station: prescription (R / L in
 * separate rows, GBR-LL-05), blank, route progress with QC1 / QC2, stage history with worker, machine and times.
 * No price, dealer or customer data.
 */
export function JobDetailPanel({ job, stages, logs }: { job: JobDetailResponse; stages: readonly ProductionStageResponse[]; logs: readonly ProcessLogResponse[] }) {
  const { t } = useTranslation('production')
  const stageName = (stage: { stageCode: string; stageName: string }) => t(`stages.${stage.stageCode}`, { defaultValue: stage.stageName })
  return <div className="grid gap-6">
    <dl className="grid grid-cols-2 gap-x-4 gap-y-3 sm:grid-cols-4">
      <Field label={t('jobDetail.order')}>{job.orderCode}</Field>
      <Field label={t('jobDetail.lens')}>{job.lensName} · {job.refractiveIndex}</Field>
      <Field label={t('jobDetail.coating')}>{job.coatingName}</Field>
      <Field label={t('jobDetail.blank')}>{job.blankCode ?? '—'}</Field>
      <Field label={t('jobDetail.status')}>{t(`job.status.${job.status}`)}{job.qcGate ? ` · ${job.qcGate}` : ''}</Field>
      <Field label={t('jobDetail.owner')}>{job.owner ? `${job.owner.name} · ${formatDateTime(job.startedAt)}` : '—'}</Field>
      <Field label={t('jobDetail.reworkCount')}>{job.reworkCount}</Field>
      <Field label={t('jobDetail.attempts')}>
        {job.replacesJob ? t('jobDetail.replaces', { job: job.replacesJob.jobNumber }) : null}
        {job.replacedBy ? t('jobDetail.replacedBy', { job: job.replacedBy.jobNumber }) : null}
        {!job.replacesJob && !job.replacedBy ? '—' : null}
      </Field>
    </dl>

    <div className="overflow-x-auto rounded-md border border-border">
      <table className="min-w-full text-sm tabular-nums">
        <thead className="bg-background text-muted-foreground"><tr>
          {(['eye', 'sph', 'cyl', 'axis', 'add', 'quantity'] as const).map(column => <th key={column} scope="col" className="px-3 py-2 text-left font-medium">{t(`eye.${column}`)}</th>)}
        </tr></thead>
        <tbody>{job.prescription.map(eye => <tr key={eye.eye} className="border-t border-border">
          <th scope="row" className="px-3 py-2 text-left font-medium">{eye.eye}</th>
          <td className="px-3 py-2">{signed(eye.sph)}</td><td className="px-3 py-2">{signed(eye.cyl)}</td>
          <td className="px-3 py-2">{eye.axis ?? '—'}</td><td className="px-3 py-2">{signed(eye.add)}</td><td className="px-3 py-2">{eye.quantity}</td>
        </tr>)}</tbody>
      </table>
    </div>

    <section aria-labelledby={`route-${job.id}`}>
      <h3 id={`route-${job.id}`} className="mb-3 text-sm font-medium">{t('jobDetail.route')}</h3>
      <ol className="grid gap-2 sm:grid-cols-5">
        {routeStates(job, stages).map(({ stage, state }) => {
          const Icon = ICON[state]
          return <li key={stage.id} className={`rounded-md border px-3 py-2 text-sm ${state === 'current' ? 'border-brand bg-brand/5' : state === 'skipped' ? 'border-dashed border-border text-muted-foreground' : 'border-border'}`}>
            <span className="flex items-center gap-2"><Icon size={14} aria-hidden="true" /><span className="font-medium">{stage.seqNo}. {stageName(stage)}</span></span>
            <span className="mt-1 block text-xs text-muted-foreground">
              {t(`jobDetail.state.${state}`)}
              {state === 'current' && job.step ? ` · ${t(`job.step.${job.step}`)}` : ''}
              {stage.stageCode === STAGE_CODE.SURFACE ? ' · QC1' : stage.stageCode === STAGE_CODE.PRINTING_PACKING ? ' · QC2' : ''}
            </span>
          </li>
        })}
      </ol>
    </section>

    <section aria-labelledby={`history-${job.id}`}>
      <h3 id={`history-${job.id}`} className="mb-3 text-sm font-medium">{t('jobDetail.history')}</h3>
      {logs.length === 0 ? <p className="text-sm text-muted-foreground">{t('jobDetail.noHistory')}</p>
        : <div className="overflow-x-auto rounded-md border border-border">
          <table className="min-w-full text-sm">
            <thead className="bg-background text-muted-foreground"><tr>
              {(['stage', 'worker', 'time', 'machine', 'qty'] as const).map(column => <th key={column} scope="col" className="px-3 py-2 text-left font-medium">{t(`jobDetail.columns.${column}`)}</th>)}
            </tr></thead>
            <tbody>{logs.map(log => <tr key={log.id} className="border-t border-border">
              <td className="px-3 py-2">{stageName(log.stage)}</td>
              <td className="px-3 py-2">{log.worker.name}</td>
              <td className="px-3 py-2 tabular-nums">
                {formatDateTime(log.startedAt)} → {formatDateTime(log.finishedAt)}
                {log.fastFlag && <span className="ml-2 inline-block"><StatusBadge tone="warning" icon={Zap}>{t('stageLog.fast')}</StatusBadge></span>}
              </td>
              <td className="px-3 py-2">{log.machine ?? '—'}</td>
              <td className="px-3 py-2 tabular-nums">{log.okQty} / {log.ngQty}</td>
            </tr>)}</tbody>
          </table>
        </div>}
    </section>
  </div>
}
