import { Alert, Button, Checkbox } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import { StatusBadge } from '@/components/common/StatusBadge'
import type { ProductionStageResponse } from '@/types/production'
import { OPTIONAL_STAGE_CODE, hasMixedCoatings, isRequiredStage, orderStageIds, sameStages, sortStages, suggestOrderStages } from '../constants/orderStages'

interface OrderStageEditorProps {
  id: string
  stages: readonly ProductionStageResponse[]
  /** Lens lines of the order with their coating (coating.has_ar_coat, read only). */
  items: readonly { coatingName: string; hasArCoat: boolean }[]
  value: number[]
  onChange: (value: number[]) => void
  error?: string
  disabled?: boolean
}

/**
 * Stages of the whole order (rx_order_stage, GBR-LL-10): 1, 2, 3, 5 always run and are locked; stage 4 AR Coat is ticked
 * when a line's coating has AR and the Lab Leader may change it. Every JOB of the order follows these stages.
 */
export function OrderStageEditor({ id, stages, items, value, onChange, error, disabled }: OrderStageEditorProps) {
  const { t } = useTranslation('production')
  const suggested = suggestOrderStages(stages, items)
  const modified = !sameStages(orderStageIds(stages, value), suggested)
  const mixed = hasMixedCoatings(items)
  const arCoatings = [...new Set(items.filter(item => item.hasArCoat).map(item => item.coatingName))].join(', ')
  const toggle = (stageId: number, selected: boolean) =>
    onChange(orderStageIds(stages, selected ? [...value, stageId] : value.filter(item => item !== stageId)))

  return <div role="group" className="grid gap-3" aria-labelledby={`${id}-label`} aria-describedby={error ? `${id}-error` : undefined}>
    <div className="flex flex-wrap items-center justify-between gap-2">
      <span id={`${id}-label`} className="text-sm font-medium">{t('orderStages.label')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></span>
      <div className="flex items-center gap-2">
        {modified && <StatusBadge tone="warning">{t('orderStages.modified')}</StatusBadge>}
        <Button size="sm" variant="outline" isDisabled={disabled || !modified} onPress={() => onChange(suggested)}>{t('orderStages.reset')}</Button>
      </div>
    </div>
    <p className="text-xs leading-5 text-muted-foreground">{arCoatings ? t('orderStages.hintWithAr', { coatings: arCoatings }) : t('orderStages.hintNoAr')}</p>
    {/* TODO(CHECK): hỏi chú Thế Anh – đơn lẫn lớp phủ có AR và không AR dùng chung công đoạn 4. */}
    {mixed && <Alert status="warning"><Alert.Indicator /><Alert.Content><Alert.Description>{t('orderStages.mixedCoatings')}</Alert.Description></Alert.Content></Alert>}
    <ol className="grid gap-2">
      {sortStages(stages).map((stage, index) => {
        const required = isRequiredStage(stage)
        const selected = required || value.includes(stage.id)
        const steps = t(`orderStages.steps.${stage.stageCode}`, { defaultValue: '' })
        return <li key={stage.id} className={`rounded-md border px-3 py-2 ${selected ? 'border-border bg-card' : 'border-dashed border-border bg-background text-muted-foreground'}`}>
          <Checkbox isSelected={selected} isDisabled={disabled || required} onChange={next => toggle(stage.id, next)}>
            <Checkbox.Content><Checkbox.Control><Checkbox.Indicator /></Checkbox.Control>
              <span className="text-sm">
                <span className="font-medium tabular-nums">{t('orderStages.stage', { number: index + 1 })}</span> - {t(`stages.${stage.stageCode}`, { defaultValue: stage.stageName })}
                {required && <span className="ml-2 text-xs text-muted-foreground">{t('orderStages.required')}</span>}
                {stage.stageCode === OPTIONAL_STAGE_CODE && !selected && <span className="ml-2 text-xs">{t('orderStages.skipped')}</span>}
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
