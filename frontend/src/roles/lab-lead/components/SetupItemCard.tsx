import { Alert, FieldError, Input, Label, TextField } from '@heroui/react'
import { useCallback } from 'react'
import { useTranslation } from 'react-i18next'
import type { EyeSide, OrderEyeResponse, ProductionSetupItemDraft, ProductionSetupItemResponse } from '@/types/production'
import { overLimitEyes } from '@/domains/production/utils/technicalLimit'
import { JOB_NUMBER_MAX_LENGTH, baseChanged, setupServerError, type ItemErrors, type SetupField } from '@/domains/production/utils/setupValidation'
import { BlankSelect } from '@/domains/production/components/BlankSelect'
import { DiaField } from '@/domains/production/components/DiaField'
import { ReasonField } from '@/domains/production/components/ReasonField'
import { formatPrism, hasPrism } from '@/utils/prism'

/** "Missing value" errors are summarised next to Release instead of being shown on untouched fields. */
const SUMMARY_ONLY = new Set(['validation.jobRequired', 'validation.blankRequired'])
const EYE_COLUMNS = ['sph', 'cyl', 'axis', 'add', 'pd', 'base', 'quantity'] as const satisfies readonly (keyof OrderEyeResponse)[]

interface SetupItemCardProps {
  index: number
  item: ProductionSetupItemResponse
  draft: ProductionSetupItemDraft
  onChange: (itemId: number, patch: Partial<ProductionSetupItemDraft>) => void
  errors: ItemErrors
  /** Messages returned by the server for this item (e.g. JOB number already open). */
  serverErrors?: Partial<Record<SetupField, string>>
  diaMax: number
  locked: boolean
  onRecordWaitingBlank: () => void
  onCannotProduce: () => void
}

function formatEyeValue(column: (typeof EYE_COLUMNS)[number], value: number | null): string {
  if (value === null) return '-'
  if (column === 'sph' || column === 'cyl' || column === 'add') return `${value > 0 ? '+' : ''}${value.toFixed(2)}`
  return String(value)
}

/** One item = one lens pair = one LensWare JOB. */
export function SetupItemCard({ index, item, draft, onChange, errors, serverErrors = {}, diaMax, locked, onRecordWaitingBlank, onCannotProduce }: SetupItemCardProps) {
  const { t } = useTranslation('production')
  const { itemId } = item
  const visible = (field: SetupField) => {
    const key = errors[field]
    return key && !SUMMARY_ONLY.has(key) ? key : undefined
  }
  const overLimit = overLimitEyes(item)
  // Prism with its four base directions (order_eye V12); the column appears only when an eye has prism.
  const showPrism = item.eyes.some(hasPrism)
  const setBlank = useCallback((blankId: number | null) => onChange(itemId, { blankId }), [onChange, itemId])
  const fieldId = (name: string) => `item-${itemId}-${name}`
  const serverError = (field: SetupField) => {
    const message = serverErrors[field]
    if (!message) return null
    const { key, ...values } = setupServerError(message)
    return <p className="text-sm text-destructive" role="alert">{t(key, values)}</p>
  }

  return <section className="section-panel p-5 sm:p-6" aria-labelledby={fieldId('title')}>
    <header className="mb-5 flex flex-wrap items-start justify-between gap-3">
      <div className="min-w-0">
        <h2 id={fieldId('title')} className="font-heading text-lg font-semibold">{t('setup.itemTitle', { number: index + 1 })}</h2>
        <p className="mt-1 text-sm text-muted-foreground">
          {item.lensName}
          {' · '}{item.lensType} · {item.lensDesign} · {item.refractiveIndex} · {item.coatingName}{item.ultraThin ? ` · ${t('setup.ultraThin')}` : ''}
        </p>
        {/* order_item.mirror_color (V12): shown when the mirror coating service is ordered. */}
        {item.mirrorColor && <p className="mt-1 text-sm">{t('setup.mirrorColor', { color: item.mirrorColor })}</p>}
      </div>
      <p className="text-sm text-muted-foreground tabular-nums">
        {item.frameSize ? t('setup.frame', { a: item.frameSize.a, b: item.frameSize.b, dbl: item.frameSize.dbl }) : t('setup.noFrame')}
      </p>
    </header>

    {overLimit.length > 0 && <Alert status="warning" className="mb-4"><Alert.Indicator /><Alert.Content>
      <Alert.Title>{t('setup.overLimit.title')}</Alert.Title>
      {overLimit.map(eye => <Alert.Description key={eye.eye}>
        {t('setup.overLimit.message', { eye: t(`eye.side.${eye.eye}`), value: eye.value.toFixed(2), limit: eye.limit.toFixed(2) })}
      </Alert.Description>)}
    </Alert.Content></Alert>}

    <div className="mb-6 overflow-x-auto">
      <table className="power-table">
        <thead className="bg-background text-muted-foreground">
          <tr><th scope="col" className="px-3 py-2 text-left font-medium">{t('eye.eye')}</th>
            {EYE_COLUMNS.map(column => <th key={column} scope="col" className="px-3 py-2 text-right font-medium">{t(`eye.${column}`)}</th>)}
            {showPrism && <th scope="col" className="px-3 py-2 text-right font-medium">{t('eye.prism')}</th>}</tr>
        </thead>
        <tbody>
          {item.eyes.map(eye => <tr key={eye.eye} className={`border-t border-border ${overLimit.some(over => over.eye === eye.eye) ? 'bg-warning/10' : ''}`}>
            <th scope="row" className="px-3 py-2 text-left font-medium">{t(`eye.side.${eye.eye satisfies EyeSide}`)}</th>
            {EYE_COLUMNS.map(column => <td key={column} className="px-3 py-2 text-right">
              {formatEyeValue(column, eye[column])}
            </td>)}
            {showPrism && <td className="px-3 py-2 text-right tabular-nums">{formatPrism(eye)}</td>}
          </tr>)}
        </tbody>
      </table>
    </div>

    <div className="grid gap-6 lg:grid-cols-2">
      <div className="grid content-start gap-5">
        <TextField className="w-full gap-2" isInvalid={!!visible('jobNumber') || !!serverErrors.jobNumber} isDisabled={locked} validationBehavior="aria">
          <Label htmlFor={fieldId('job')} className="text-sm font-medium">{t('setup.jobNumber')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></Label>
          <Input id={fieldId('job')} value={draft.jobNumber} maxLength={JOB_NUMBER_MAX_LENGTH} autoComplete="off" aria-required="true" className="tabular-nums"
            onChange={event => onChange(itemId, { jobNumber: event.target.value })} />
          <p className="text-xs text-muted-foreground">{t('setup.jobNumberHint')}</p>
          {visible('jobNumber') && <FieldError>{t(visible('jobNumber') ?? '')}</FieldError>}
        </TextField>
        {serverError('jobNumber')}

        <BlankSelect id={fieldId('blank')} lensId={item.lensId} value={draft.blankId} onChange={setBlank} error={visible('blankId')} disabled={locked}
          onRecordWaitingBlank={onRecordWaitingBlank} onCannotProduce={onCannotProduce} />
        {serverError('blankId')}

        <TextField className="w-full gap-2" isInvalid={!!errors.base} isDisabled={locked} validationBehavior="aria">
          <Label htmlFor={fieldId('base')} className="text-sm font-medium">{t('setup.base')}</Label>
          <Input id={fieldId('base')} type="number" step={0.25} min={0} max={20} inputMode="decimal" className="tabular-nums" value={draft.base ?? ''}
            onChange={event => onChange(itemId, { base: event.target.value === '' ? null : Number(event.target.value) })} />
          <p className="text-xs text-muted-foreground tabular-nums">{item.requestedBase === null ? t('setup.baseNotRequested') : t('setup.baseRequested', { value: item.requestedBase })}</p>
          {errors.base && <FieldError>{t(errors.base)}</FieldError>}
        </TextField>
        {baseChanged(item, draft) && <ReasonField id={fieldId('base-reason')} label={t('setup.baseChangeReason')} value={draft.baseChangeReason}
          onChange={baseChangeReason => onChange(itemId, { baseChangeReason })} error={errors.baseChangeReason} disabled={locked} />}

        <DiaField id={fieldId('dia')} item={item} value={draft} onChange={patch => onChange(itemId, patch)} diaMax={diaMax}
          errors={{ dia: errors.dia, diaReason: errors.diaReason }} disabled={locked} />
        {serverError('dia')}
      </div>

    </div>
  </section>
}
