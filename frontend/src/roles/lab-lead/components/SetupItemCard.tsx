import { FieldError, Input, Label, TextField } from '@heroui/react'
import { useCallback } from 'react'
import { useTranslation } from 'react-i18next'
import type { ProductionSetupItemDraft, ProductionSetupItemResponse } from '@/types/production'
import { JOB_NUMBER_MAX_LENGTH, baseChanged, setupServerError, type ItemErrors, type SetupField } from '@/domains/production/utils/setupValidation'
import { BlankSelect } from '@/domains/production/components/BlankSelect'
import { DiaField } from '@/domains/production/components/DiaField'
import { ReasonField } from '@/domains/production/components/ReasonField'

/** "Missing value" errors are summarised next to Release instead of being shown on untouched fields. */
const SUMMARY_ONLY = new Set(['validation.jobRequired', 'validation.blankRequired'])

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

/** One item = one lens pair = one LensWare JOB. Production inputs only: the specifications are shown above the card. */
export function SetupItemCard({ item, draft, onChange, errors, serverErrors = {}, diaMax, locked, onRecordWaitingBlank, onCannotProduce }: SetupItemCardProps) {
  const { t } = useTranslation('production')
  const { itemId } = item
  const visible = (field: SetupField) => {
    const key = errors[field]
    return key && !SUMMARY_ONLY.has(key) ? key : undefined
  }
  const setBlank = useCallback((blankId: number | null) => onChange(itemId, { blankId }), [onChange, itemId])
  const fieldId = (name: string) => `item-${itemId}-${name}`
  const serverError = (field: SetupField) => {
    const message = serverErrors[field]
    if (!message) return null
    const { key, ...values } = setupServerError(message)
    return <p className="text-sm text-destructive" role="alert">{t(key, values)}</p>
  }

  return <section className="section-panel p-5 sm:p-6" aria-labelledby={fieldId('title')}>
    <header className="mb-5">
      <h2 id={fieldId('title')} className="font-heading text-lg font-semibold">{item.lensName}</h2>
      <p className="mt-1 text-sm text-muted-foreground">
        {item.lensType} · {item.lensDesign} · {item.refractiveIndex} · {item.coatingName}{item.ultraThin ? ` · ${t('setup.ultraThin')}` : ''}
      </p>
    </header>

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
