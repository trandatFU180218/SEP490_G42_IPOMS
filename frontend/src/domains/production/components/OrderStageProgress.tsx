import { Flag } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { Section } from '@/components/common/Section'
import { StatusBadge, type StatusTone } from '@/components/common/StatusBadge'
import { ROUTES } from '@/constants/routes'
import type { OrderStageJobStatus, OrderStageProgress as Stage, OrderStageProgressStatus } from '@/types/order'
import { DateTime } from '@/components/common/DateTime'

const STAGE_TONE: Record<OrderStageProgressStatus, StatusTone> = { NOT_STARTED: 'neutral', IN_PROGRESS: 'info', DONE: 'success' }
const JOB_TONE: Record<OrderStageJobStatus, StatusTone> = { NOT_STARTED: 'neutral', IN_PROCESS: 'info', FINISHED: 'success', STOPPED: 'warning' }

/**
 * UC-LL-02 View Stage Progress (user 27/11): the stages of a released order in order, each with its JOBs (R / L), status,
 * worker and times. GET /rx-orders/{id} `stages` (Lab Leader). No price, dealer or customer (GBR-05).
 */
export function OrderStageProgress({ stages }: { stages: Stage[] }) {
  const { t } = useTranslation('production')
  const done = stages.filter(stage => stage.progress === 'DONE').length
  return <Section id="detail-stages" title={t('orderDetail.stages.title')}
    description={t('orderDetail.stages.count', { done, total: stages.length })}>
    <ol className="grid gap-4">
      {stages.map(stage => {
        const progress = stage.progress ?? 'NOT_STARTED'
        return <li key={stage.stageId} className="grid gap-2">
          <div className="flex items-center justify-between gap-3">
            <span className="text-sm font-semibold"><span className="tabular-nums text-muted-foreground">{stage.stageNo}.</span> {stage.stageName}</span>
            <StatusBadge tone={STAGE_TONE[progress]}>{t(`orderDetail.stages.progress.${progress}`)}</StatusBadge>
          </div>
          {!!stage.jobs?.length && <ul className="grid gap-1.5 border-l border-border pl-3">
            {stage.jobs.map(job => <li key={job.jobId} className="grid gap-0.5 text-sm">
              <div className="flex flex-wrap items-center gap-x-2 gap-y-1">
                <Link className="font-semibold tabular-nums text-link underline-offset-2 hover:underline" to={`${ROUTES.PRODUCTION_ITEMS}?job=${job.jobId}`}>{job.jobNumber}</Link>
                {!!job.eyes.length && <span className="text-muted-foreground">{job.eyes.join(' + ')}</span>}
                <StatusBadge tone={JOB_TONE[job.status]}>{t(`orderDetail.stages.job.${job.status}`)}</StatusBadge>
                {/* User 27/11: a rework run is a flag next to the status, not a second status. */}
                {job.rework && <span className="inline-flex text-warning-text" title={t('orderDetail.stages.rework')}>
                  <Flag size={14} fill="currentColor" aria-hidden="true" /><span className="sr-only">{t('orderDetail.stages.rework')}</span>
                </span>}
              </div>
              {(job.workerName || job.startedAt) && <p className="text-xs text-muted-foreground">
                {job.workerName ?? '-'}
                {job.startedAt && <> · <span className="tabular-nums"><DateTime value={job.startedAt} /></span></>}
                {job.completedAt && <> → <span className="tabular-nums"><DateTime value={job.completedAt} /></span></>}
              </p>}
            </li>)}
          </ul>}
        </li>
      })}
    </ol>
  </Section>
}
