import { useTranslation } from 'react-i18next'
import { DetailTimeline } from '@/components/common/DetailLayout'
import { MAIN_STAGE_CODES } from '@/constants/productionStatsRules'
import type { ItemStageStep } from '../mappers/itemTimeline'

/** Production progress of one lens pair: stage name and status only (FE-03, user 30/11). Nothing before release. */
export function ItemStageTimeline({ steps }: { steps: ItemStageStep[] }) {
  const { t } = useTranslation('orders')
  const { t: tp } = useTranslation('production')
  if (!steps.length) return null
  return <div className="mb-6">
    <h3 className="detail-subtitle">{t('detail.timeline.title')}</h3>
    <DetailTimeline label={t('detail.timeline.title')} steps={steps.map(step => ({
      key: String(step.stageId),
      // production_stage.name is English; the 5 main stages are translated by their fixed number, any other is shown as sent.
      label: tp(`stages.${MAIN_STAGE_CODES[step.stageNo - 1]}`, { defaultValue: step.stageName }),
      meta: t(`detail.timeline.${step.state}`),
      state: step.state,
    }))} />
  </div>
}
