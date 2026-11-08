import { StatusBadge } from '@/components/common/StatusBadge'
import { Button, Checkbox } from '@heroui/react'
import { RotateCcw } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import type { ProductionStageResponse } from '@/types/production'
import { STAGE_CODE, orderStageIds, sameRoute, sortStages, suggestRoute } from '../constants/productionRoute'

interface RouteEditorProps {
  id: string
  stages: readonly ProductionStageResponse[]
  coatingName: string
  /** From the coating master data: the suggested route has no AR stage. */
  skipArCoat: boolean
  value: number[]
  onChange: (value: number[]) => void
  error?: string
  disabled?: boolean
}

/** Route suggested from the coating (Coat One skips AR); the Lab Leader may change it. */
export function RouteEditor({ id, stages, coatingName, skipArCoat, value, onChange, error, disabled }: RouteEditorProps) {
  const { t } = useTranslation('production')
  const suggested = suggestRoute(stages, skipArCoat)
  const modified = !sameRoute(orderStageIds(stages, value), suggested)
  const toggle = (stageId: number, selected: boolean) =>
    onChange(orderStageIds(stages, selected ? [...value, stageId] : value.filter(item => item !== stageId)))

  return <div role="group" className="grid gap-3" aria-labelledby={`${id}-label`} aria-describedby={error ? `${id}-error` : undefined}>
    <div className="flex flex-wrap items-center justify-between gap-2">
      <span id={`${id}-label`} className="text-sm font-medium">{t('route.label')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></span>
      <div className="flex items-center gap-2">
        {modified && <StatusBadge tone="warning">{t('route.modified')}</StatusBadge>}
        <Button size="sm" variant="ghost" isDisabled={disabled || !modified} onPress={() => onChange(suggested)}><RotateCcw size={14} aria-hidden="true" />{t('route.reset')}</Button>
      </div>
    </div>
    <p className="text-xs leading-5 text-muted-foreground">{t(skipArCoat ? 'route.hintSkipAr' : 'route.hintFull', { coating: coatingName })}</p>
    <ol className="grid gap-2">
      {sortStages(stages).map((stage, index) => {
        const selected = value.includes(stage.id)
        const steps = t(`route.steps.${stage.stageCode}`, { defaultValue: '' })
        return <li key={stage.id} className={`rounded-md border px-3 py-2 ${selected ? 'border-border bg-card' : 'border-dashed border-border bg-background text-muted-foreground'}`}>
          <Checkbox isSelected={selected} isDisabled={disabled} onChange={next => toggle(stage.id, next)}>
            <Checkbox.Content><Checkbox.Control><Checkbox.Indicator /></Checkbox.Control>
              <span className="text-sm">
                <span className="font-medium tabular-nums">{t('route.stage', { number: index + 1 })}</span> – {t(`stages.${stage.stageCode}`, { defaultValue: stage.stageName })}
                {stage.stageCode === STAGE_CODE.AR_COAT && skipArCoat && !selected && <span className="ml-2 text-xs">{t('route.skippedByCoating')}</span>}
              </span>
            </Checkbox.Content>
          </Checkbox>
          {steps && <p className="mt-1 pl-7 text-xs text-muted-foreground">{steps}</p>}
        </li>
      })}
    </ol>
    {error && <p id={`${id}-error`} className="text-sm text-destructive" role="alert">{t(error)}</p>}
  </div>
}
