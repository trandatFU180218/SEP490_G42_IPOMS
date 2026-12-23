import { TINT_COLOR_MAX } from '@/constants/orderRules'
import { Checkbox } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import { Section } from '@/components/common/Section'
import type { AdditionalServiceResponse } from '@/types/order'
import { formatCurrency } from '@/utils/format'
import { isOverLimitService, referenceMessage, type serviceAnalysis } from '../utils/referenceOrder'
import type { FormState, ItemState } from './rxOrderFormState'
import { SelectField, TextInput } from './RxFormFields'

interface Props {
  form: FormState
  services: AdditionalServiceResponse[]
  analysis: ReturnType<typeof serviceAnalysis>
  errors: Record<string, string>[]
  showErrors: boolean
  setItem: (index: number, item: ItemState) => void
  setServices: (ids: number[]) => void
  setField: (field: 'serviceCode' | 'mirrorColor', value: string) => void
}
export function RxAdditionalServices({ form, services, analysis, errors, showErrors, setItem, setServices, setField }: Props) {
  const { t, i18n } = useTranslation('orders')
  const hasMirror = services.some(service => form.serviceIds.includes(service.id) && service.mirrorCoating)
  const hasEdging = services.some(
    service => form.serviceIds.includes(service.id) && /cắt tròng/i.test(service.referenceName ?? service.serviceName),
  )
  const serviceError = errors.map(e => e.additional_services).find(Boolean)
  // Hint under a service: the Admin note, else by the BE flags, else by the mock's text code; nothing when none fits
  // (BE serviceCode is the Daisy number, user 29/11: the i18n key showed instead of a hint).
  const hint = (service: AdditionalServiceResponse) =>
    service.note?.trim() ||
    (service.mirrorCoating
      ? t('reference.serviceHints.MIRROR')
      : isOverLimitService(service)
        ? t('reference.serviceHints.OVER_LIMIT')
        : t(`reference.serviceHints.${service.serviceCode}`, { defaultValue: '' }))
  return (
    <Section id="create-order-services" className="scroll-mt-36" title={t('reference.services')}>
      <div className="grid gap-6">
        {form.items.map((item, index) => {
          const blocked = analysis.rows[index]?.photo
          const needsDetails = ['SOLID', 'GRADIENT'].includes(item.tintType)
          const error = (field: string) => referenceMessage(errors[index]?.[field], i18n.language)
          return (
            <div key={item.key}>
              <div className="grid gap-5 md:grid-cols-3">
                <SelectField
                  label={t('form.tint.type')}
                  value={item.tintType}
                  allowClear
                  clearLabel={t('reference.clearField', { field: t('form.tint.type') })}
                  isDisabled={blocked}
                  placeholder={blocked ? t('reference.tintBlocked') : t('reference.selectTint')}
                  options={['SOLID', 'GRADIENT', 'SAMPLE', 'PHOTO'].map(id => ({
                    id,
                    label: t(`form.tint.types.${id}`),
                    note: t(`form.tint.typeNotes.${id}`, { defaultValue: '' }) || undefined,
                  }))}
                  onChange={value =>
                    setItem(index, {
                      ...item,
                      tintType: value,
                      ...(!['SOLID', 'GRADIENT'].includes(value) ? { tintColor: '', tintDensity: '' } : {}),
                    })
                  }
                />
                <TextInput
                  label={t('form.tint.density')}
                  value={item.tintDensity}
                  isDisabled={blocked || !needsDetails}
                  isRequired={needsDetails}
                  forceError={showErrors || needsDetails}
                  inputMode="decimal"
                  error={error('tinting_density')}
                  placeholder={needsDetails ? '%' : t('reference.solidOnly')}
                  onChange={value => setItem(index, { ...item, tintDensity: value })}
                />
                <TextInput
                  label={t('form.tint.color')}
                  value={item.tintColor}
                  isDisabled={blocked || !needsDetails}
                  isRequired={needsDetails}
                  forceError={showErrors || needsDetails}
                  maxLength={TINT_COLOR_MAX}
                  error={error('tinting_color_code')}
                  placeholder={needsDetails ? 'TINT-001' : t('reference.solidOnly')}
                  onChange={value => setItem(index, { ...item, tintColor: value })}
                />
              </div>
            </div>
          )
        })}
        <fieldset>
          <legend className="mb-4 text-sm font-medium">{t('form.services.title')}</legend>
          {/* User 19/11: each service in its own bordered box (blue when selected, dashed when not applicable). */}
          <div className="grid items-stretch gap-3 md:grid-cols-2">
            {services.map(service => {
              const selected = form.serviceIds.includes(service.id)
              const disabled =
                (!!service.tinting && analysis.rows.some(row => row.photo)) ||
                (service.serviceCode === 'BLUE_RELAX' && analysis.rows.some(row => !row.photo)) ||
                (isOverLimitService(service) && !analysis.overCount) ||
                (service.serviceCode === 'SMART_MCOMP' && !analysis.smartCount)
              const toggle = (checked: boolean) =>
                setServices(checked ? [...form.serviceIds, service.id] : form.serviceIds.filter(id => id !== service.id))
              // User 19/11: a click anywhere in the box ticks it; the checkbox (a label) handles its own clicks and the keyboard.
              return (
                <div
                  key={service.id}
                  className="service-option"
                  data-selected={selected || undefined}
                  data-disabled={disabled || undefined}
                  onClick={event => {
                    if (!disabled && !(event.target as HTMLElement).closest('label')) toggle(!selected)
                  }}
                >
                  {/* User 08/12: retail price at the right end of the card, in green. */}
                  <div className="flex items-start justify-between gap-3">
                    <Checkbox isSelected={selected} isDisabled={disabled} onChange={toggle}>
                      <Checkbox.Content>
                        <Checkbox.Control>
                          <Checkbox.Indicator />
                        </Checkbox.Control>
                        <span className="text-sm">
                          {t(`reference.serviceNames.${service.serviceCode}`, { defaultValue: service.serviceName })}
                        </span>
                      </Checkbox.Content>
                    </Checkbox>
                    <span className="service-option__price">{formatCurrency(service.retailPrice)}</span>
                  </div>
                  {hint(service) && <p className="ml-7 mt-1 text-xs leading-relaxed text-muted">{hint(service)}</p>}
                  {((isOverLimitService(service) && selected) || (service.serviceCode === 'SMART_MCOMP' && selected)) && (
                    <p className="ml-7 mt-1 text-xs text-muted tabular-nums">
                      {t('reference.affectedEyes', { count: isOverLimitService(service) ? analysis.overCount : analysis.smartCount })}
                    </p>
                  )}
                </div>
              )
            })}
          </div>
          {serviceError && (showErrors || form.serviceIds.length > 0) && (
            <p className="mt-4 text-sm text-danger" role="alert">
              {referenceMessage(serviceError, i18n.language)}
            </p>
          )}
        </fieldset>
        <div className="grid gap-5 md:grid-cols-3">
          <TextInput
            label={t('form.services.mirrorColor')}
            value={form.mirrorColor}
            isDisabled={!hasMirror}
            isRequired={hasMirror}
            forceError={showErrors || hasMirror}
            maxLength={100}
            error={referenceMessage(errors.map(e => e.mirror_coating_color).find(Boolean), i18n.language)}
            placeholder={hasMirror ? t('reference.hints.mirror') : t('reference.hints.mirrorOnly')}
            onChange={value => setField('mirrorColor', value)}
          />
          {hasEdging && (
            <TextInput
              label={t('form.services.daisyCode')}
              value={form.serviceCode}
              forceError={showErrors}
              maxLength={100}
              error={referenceMessage(errors.map(e => e.service_code).find(Boolean), i18n.language)}
              placeholder={t('reference.hints.daisy')}
              onChange={value => setField('serviceCode', value)}
            />
          )}
        </div>
        <p className="text-xs text-muted">{t('reference.serviceRetailNote')}</p>
      </div>
    </Section>
  )
}
