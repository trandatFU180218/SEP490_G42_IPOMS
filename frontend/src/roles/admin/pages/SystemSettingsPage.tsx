import { Alert, Button } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { TextInput } from '@/components/common/FormFields'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { ApiError } from '@/services/apiClient'
import { notify } from '@/services/feedbackStore'
import type { SystemParameterResponse } from '@/types/production'
import { formatNumber } from '@/utils/format'
import {
  AFFECTS_DEALERS,
  affectedDealerCount,
  PARAMETER_GROUP_OF,
  PARAMETER_GROUPS,
  PARAMETER_REASON_MAX,
  PARAMETER_RULE,
} from '@/domains/production/constants/systemParameterPolicy'
import { useSystemParameterList, useUpdateSystemParameter } from '@/domains/production/hooks/useProductionConfig'
import { DateTime } from '@/components/common/DateTime'

const numeric = (row: SystemParameterResponse) => row.valueType === 'INT' || row.valueType === 'DECIMAL'
const showValue = (row: SystemParameterResponse) => (numeric(row) && row.value !== '' ? formatNumber(Number(row.value)) : row.value || '-')

/**
 * System Parameters (UC-SA-13, GBR-SA-06): values used by the business rules, grouped, each with unit, valid range, the
 * rule using it and the last change. Edit = new value + mandatory reason; a change applies only to later operations.
 */
export function SystemSettingsPage() {
  const { t } = useTranslation('admin')
  const errorMessage = useApiErrorMessage()
  const { data, isLoading, error, errorUpdatedAt } = useSystemParameterList()
  const [editing, setEditing] = useState<SystemParameterResponse | null>(null)
  const columns: DataTableColumn<SystemParameterResponse>[] = [
    {
      key: 'name',
      header: t('settings.parameter'),
      wrap: true,
      cell: row => (
        <div className="grid">
          <span className="font-semibold text-foreground">{t(`parameters.${row.key}`, { defaultValue: row.key })}</span>
          <small>{row.key}</small>
        </div>
      ),
    },
    {
      key: 'value',
      header: t('settings.value'),
      className: 'text-right',
      cell: row => (
        <span className="tabular-nums">
          {showValue(row)}
          {row.unit && row.value !== '' ? ` ${t(`units.${row.unit}`, { defaultValue: row.unit })}` : ''}
        </span>
      ),
    },
    {
      key: 'range',
      header: t('settings.range'),
      cell: row => (
        <span className="tabular-nums">
          {row.minValue !== null && row.minValue !== undefined
            ? `${formatNumber(Number(row.minValue))} … ${formatNumber(Number(row.maxValue))}`
            : '-'}
        </span>
      ),
    },
    { key: 'rule', header: t('settings.usedBy'), cell: row => PARAMETER_RULE[row.key] ?? '-' },
    {
      key: 'changed',
      header: t('settings.lastChanged'),
      cell: row =>
        row.updatedAt ? (
          <div className="grid">
            <span>{row.updatedBy}</span>
            <small className="tabular-nums">
              <DateTime value={row.updatedAt} />
            </small>
          </div>
        ) : (
          '-'
        ),
    },
    {
      key: 'actions',
      header: t('columns.actions'),
      cell: row => (
        <Button size="sm" variant="outline" onPress={() => setEditing(row)}>
          {t('edit')}
        </Button>
      ),
    },
  ]
  const groups = PARAMETER_GROUPS.map(group => ({
    group,
    rows: (data ?? []).filter(row => (PARAMETER_GROUP_OF[row.key] ?? 'OTHER') === group),
  })).filter(entry => entry.rows.length)

  return (
    <>
      <PageHeader title={t('settings.title')} description={t('settings.description')} />
      {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
      {isLoading && <p className="text-sm text-muted">{t('loading')}</p>}
      <div className="grid gap-6">
        {groups.map(({ group, rows }) => (
          <Section key={group} title={t(`parameterGroups.${group}`)} flush>
            <DataTable columns={columns} data={rows} getRowKey={row => row.key} label={t(`parameterGroups.${group}`)} />
          </Section>
        ))}
      </div>
      {editing && <ParameterDialog parameter={editing} onClose={() => setEditing(null)} />}
    </>
  )
}

/** Edit one parameter: type / range check, reason ≤ 255; credit limits warn about dealers outside the new range (flow 4.1). */
function ParameterDialog({ parameter, onClose }: { parameter: SystemParameterResponse; onClose: () => void }) {
  const { t } = useTranslation('admin')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const update = useUpdateSystemParameter()
  const [value, setValue] = useState(parameter.value)
  const [reason, setReason] = useState('')
  const [showErrors, setShowErrors] = useState(false)
  const [affected, setAffected] = useState<number | null>(null)
  const [serverError, setServerError] = useState<string | null>(null)
  const label = t(`parameters.${parameter.key}`, { defaultValue: parameter.key })
  const number = Number(value.trim())
  const min = parameter.minValue != null ? Number(parameter.minValue) : null
  const max = parameter.maxValue != null ? Number(parameter.maxValue) : null
  const valueError = !numeric(parameter)
    ? value.length > 255
      ? tc('validation.max', { max: 255 })
      : null
    : !value.trim()
      ? tc('validation.required', { field: label })
      : !Number.isFinite(number) || (parameter.valueType === 'INT' && !Number.isInteger(number))
        ? parameter.valueType === 'INT'
          ? tc('validation.wholeNumber', { field: label })
          : tc('validation.format', { field: label })
        : (min !== null && number < min) || (max !== null && number > max)
          ? tc('validation.range', { field: label, min: formatNumber(min), max: formatNumber(max) })
          : null
  const reasonError = !reason.trim() ? tc('validation.required', { field: t('settings.reason') }) : null
  const unchanged = value.trim() === parameter.value
  const send = (confirmAffected: boolean) => {
    setShowErrors(true)
    if (valueError || reasonError) return
    if (unchanged) {
      onClose()
      return
    }
    update.mutate(
      { key: parameter.key, body: { value: value.trim(), reason: reason.trim(), version: parameter.version ?? 0, confirmAffected } },
      {
        onSuccess: () => {
          notify('success', t('saved'))
          onClose()
        },
        onError: error => {
          if (error instanceof ApiError && error.code === AFFECTS_DEALERS) {
            setAffected(affectedDealerCount(error.message))
            return
          }
          setServerError(errorMessage(error))
        },
      },
    )
  }
  return (
    <AppModal
      open
      form
      dirty={!unchanged || !!reason}
      busy={update.isPending}
      onClose={onClose}
      title={t('settings.editTitle', { name: label })}
      footer={
        <>
          <Button variant="outline" isDisabled={update.isPending} onPress={onClose}>
            {tc('cancel')}
          </Button>
          <Button variant="primary" isPending={update.isPending} onPress={() => send(affected !== null)}>
            {affected !== null ? t('settings.confirmSave') : t('save')}
          </Button>
        </>
      }
    >
      <div className="grid gap-4">
        <DescriptionList columns={2}>
          <DescriptionItem label={t('settings.current')}>
            <span className="tabular-nums">
              {showValue(parameter)} {parameter.unit ? t(`units.${parameter.unit}`, { defaultValue: parameter.unit }) : ''}
            </span>
          </DescriptionItem>
          <DescriptionItem label={t('settings.range')}>
            <span className="tabular-nums">{min !== null ? `${formatNumber(min)} … ${formatNumber(max)}` : '-'}</span>
          </DescriptionItem>
        </DescriptionList>
        {serverError && (
          <Alert status="danger">
            <Alert.Indicator />
            <Alert.Content>
              <Alert.Description>{serverError}</Alert.Description>
            </Alert.Content>
          </Alert>
        )}
        {affected !== null && (
          <Alert status="warning">
            <Alert.Indicator />
            <Alert.Content>
              <Alert.Description>{t('settings.affectedDealers', { count: affected })}</Alert.Description>
            </Alert.Content>
          </Alert>
        )}
        <TextInput
          label={t('settings.newValue')}
          isRequired={numeric(parameter)}
          value={value}
          inputMode={numeric(parameter) ? 'decimal' : 'text'}
          maxLength={numeric(parameter) ? 15 : 255}
          onChange={next => {
            setValue(next)
            setAffected(null)
            setServerError(null)
          }}
          error={valueError}
          forceError={showErrors}
        />
        <TextInput
          label={t('settings.reason')}
          isRequired
          multiline
          value={reason}
          maxLength={PARAMETER_REASON_MAX}
          onChange={next => {
            setReason(next)
            setServerError(null)
          }}
          error={reasonError}
          forceError={showErrors}
        />
        <p className="text-sm text-muted">{t('settings.appliesLater')}</p>
      </div>
    </AppModal>
  )
}
