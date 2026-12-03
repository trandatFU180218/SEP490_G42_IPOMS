import { Alert, Button } from '@heroui/react'
import { Plus } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { FilterSelect } from '@/components/common/FilterSelect'
import { SelectField, TextInput } from '@/components/common/FormFields'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { RowActions } from '@/components/common/RowActions'
import { FilterBar } from '@/components/common/Toolbar'
import { useAllOption } from '@/hooks/useAllOption'
import { apiErrorField, useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { notify } from '@/services/feedbackStore'
import type { CatalogAttributes, TechnicalLimitAdminResponse } from '@/types/catalog'
import { formatDiopter } from '@/utils/format'
import { LIMIT_VALUE_PATTERN } from '@/domains/catalog/constants/catalogPolicy'
import {
  useCatalogAttributes,
  useDeleteTechnicalLimit,
  useSaveTechnicalLimit,
  useTechnicalLimits,
} from '@/domains/catalog/hooks/useCatalogAdmin'

const ALL = 'ALL'
const NUMBERS = ['sphMin', 'sphMax', 'cylMin', 'cylMax', 'mcomp'] as const
type NumberField = (typeof NUMBERS)[number]

/**
 * Technical Limits (UC-SA-09): producible SPH / CYL range and Mcomp per lens type × refractive index (design optional,
 * for the Smart Thin rows). The order form checks prescriptions against the active rows (GBR-CM-02); deleting is a soft
 * delete that keeps history.
 */
export function TechnicalLimitPage() {
  const { t } = useTranslation('admin')
  const allOf = useAllOption()
  const errorMessage = useApiErrorMessage()
  const attributes = useCatalogAttributes()
  const [lensTypeId, setLensTypeId] = useState(ALL)
  const [indexId, setIndexId] = useState(ALL)
  const [page, setPage] = useState(0)
  const [open, setOpen] = useState<TechnicalLimitAdminResponse | 'new' | null>(null)
  const [deleting, setDeleting] = useState<TechnicalLimitAdminResponse | null>(null)
  const remove = useDeleteTechnicalLimit()
  const { data, isLoading, isFetching, error, errorUpdatedAt } = useTechnicalLimits({
    lensTypeId: lensTypeId === ALL ? undefined : Number(lensTypeId),
    refractiveIndexId: indexId === ALL ? undefined : Number(indexId),
    page,
    size: 20,
  })
  const reset = (apply: () => void) => {
    apply()
    setPage(0)
  }

  const columns: DataTableColumn<TechnicalLimitAdminResponse>[] = [
    {
      key: 'type',
      header: t('products.lensType'),
      cell: row => (
        <div className="grid">
          <span className="font-semibold text-foreground">{row.lensTypeName}</span>
          <small>{row.lensDesignName ?? t('limits.allDesigns')}</small>
        </div>
      ),
    },
    { key: 'index', header: t('products.index'), cell: row => row.refractiveIndexName },
    {
      key: 'sph',
      header: t('limits.sphRange'),
      className: 'text-right',
      cell: row => (
        <span className="tabular-nums">
          {formatDiopter(row.sphMin)} … {formatDiopter(row.sphMax)}
        </span>
      ),
    },
    {
      key: 'cyl',
      header: t('limits.cylRange'),
      className: 'text-right',
      cell: row => (
        <span className="tabular-nums">
          {formatDiopter(row.cylMin)} … {formatDiopter(row.cylMax)}
        </span>
      ),
    },
    {
      key: 'mcomp',
      header: 'Mcomp',
      className: 'text-right',
      cell: row => <span className="tabular-nums">{formatDiopter(row.mcomp)}</span>,
    },
    {
      key: 'actions',
      header: t('columns.actions'),
      cell: row => (
        <RowActions
          menuLabel={t('limits.moreActions')}
          menu={[{ id: 'delete', label: t('delete'), danger: true, onAction: () => setDeleting(row) }]}
        >
          <Button size="sm" variant="outline" onPress={() => setOpen(row)}>
            {t('viewEdit')}
          </Button>
        </RowActions>
      ),
    },
  ]
  const options = (rows: { id: number; name: string }[] | undefined) => (rows ?? []).map(row => ({ id: String(row.id), label: row.name }))

  return (
    <>
      <PageHeader
        title={t('limits.title')}
        description={t('limits.description')}
        actions={
          <Button variant="primary" onPress={() => setOpen('new')}>
            <Plus size={15} aria-hidden="true" />
            {t('limits.create')}
          </Button>
        }
      />
      {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
      <FilterBar label={t('filters')}>
        <FilterSelect
          label={t('products.lensType')}
          value={lensTypeId}
          className="sm:w-56"
          onChange={value => reset(() => setLensTypeId(value))}
          options={[{ id: ALL, label: allOf(t('products.lensType')) }, ...options(attributes.data?.lensTypes)]}
        />
        <FilterSelect
          label={t('products.index')}
          value={indexId}
          onChange={value => reset(() => setIndexId(value))}
          options={[{ id: ALL, label: allOf(t('products.index')) }, ...options(attributes.data?.refractiveIndexes)]}
        />
        {(lensTypeId !== ALL || indexId !== ALL) && (
          <Button
            variant="ghost"
            onPress={() =>
              reset(() => {
                setLensTypeId(ALL)
                setIndexId(ALL)
              })
            }
          >
            {t('clear')}
          </Button>
        )}
      </FilterBar>
      <DataTable
        columns={columns}
        data={data?.content}
        getRowKey={row => row.id}
        isLoading={isLoading || isFetching}
        label={t('limits.title')}
        emptyText={t('noMatches')}
        selectedKey={open && open !== 'new' ? open.id : null}
      />
      {data && <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />}
      {open && attributes.data && (
        <LimitDialog limit={open === 'new' ? null : open} attributes={attributes.data} onClose={() => setOpen(null)} />
      )}
      {deleting && (
        <ConfirmDialog
          open
          tone="danger"
          busy={remove.isPending}
          title={t('limits.deleteTitle')}
          confirmLabel={t('delete')}
          cancelLabel={t('cancel')}
          message={t('limits.deleteMessage', { type: deleting.lensTypeName, index: deleting.refractiveIndexName })}
          onClose={() => setDeleting(null)}
          onConfirm={() =>
            remove.mutate(deleting.id, {
              onSuccess: () => {
                notify('success', t('deleted'))
                setDeleting(null)
              },
              onError: failure => {
                notify('danger', errorMessage(failure))
                setDeleting(null)
              },
            })
          }
        />
      )}
    </>
  )
}

/** Create / update (UC-SA-09 flows 6.1, 6.2): min ≤ max, Mcomp > 0, one active row per lens type × index × design. */
function LimitDialog({
  limit,
  attributes,
  onClose,
}: {
  limit: TechnicalLimitAdminResponse | null
  attributes: CatalogAttributes
  onClose: () => void
}) {
  const { t } = useTranslation('admin')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const save = useSaveTechnicalLimit()
  const initial = {
    lensTypeId: limit ? String(limit.lensTypeId) : '',
    refractiveIndexId: limit ? String(limit.refractiveIndexId) : '',
    lensDesignId: limit?.lensDesignId ? String(limit.lensDesignId) : '',
    sphMin: limit ? String(limit.sphMin) : '',
    sphMax: limit ? String(limit.sphMax) : '',
    cylMin: limit ? String(limit.cylMin) : '',
    cylMax: limit ? String(limit.cylMax) : '0',
    mcomp: limit ? String(limit.mcomp) : '',
  }
  const [form, setForm] = useState(initial)
  const [showErrors, setShowErrors] = useState(false)
  const [server, setServer] = useState<{ field?: string; message: string } | null>(null)
  const set = (field: keyof typeof form) => (value: string) => {
    setForm(current => ({ ...current, [field]: value.replace(',', '.') }))
    setServer(null)
  }
  const label = (field: NumberField) => t(`limits.${field}`)
  const number = (field: NumberField) => {
    const value = form[field].trim()
    if (!value) return tc('validation.required', { field: label(field) })
    if (!LIMIT_VALUE_PATTERN.test(value)) return t('limits.numberRule')
    return server?.field === field ? server.message : null
  }
  const errors: Record<string, string | null> = {
    lensTypeId: !form.lensTypeId
      ? tc('validation.required', { field: t('products.lensType') })
      : server?.field === 'lensTypeId'
        ? server.message
        : null,
    refractiveIndexId: !form.refractiveIndexId ? tc('validation.required', { field: t('products.index') }) : null,
    ...Object.fromEntries(NUMBERS.map(field => [field, number(field)])),
  }
  if (!errors.sphMax && !errors.sphMin && Number(form.sphMin) > Number(form.sphMax)) errors.sphMax = t('limits.minMax')
  if (!errors.cylMax && !errors.cylMin && Number(form.cylMin) > Number(form.cylMax)) errors.cylMax = t('limits.minMax')
  if (!errors.mcomp && Number(form.mcomp) <= 0) errors.mcomp = t('limits.mcompRule')
  const dirty = JSON.stringify(form) !== JSON.stringify(initial)
  const submit = () => {
    setShowErrors(true)
    if (Object.values(errors).some(Boolean)) return
    if (limit && !dirty) {
      onClose()
      return
    }
    save.mutate(
      {
        id: limit?.id,
        body: {
          lensTypeId: Number(form.lensTypeId),
          refractiveIndexId: Number(form.refractiveIndexId),
          lensDesignId: form.lensDesignId ? Number(form.lensDesignId) : null,
          sphMin: Number(form.sphMin),
          sphMax: Number(form.sphMax),
          cylMin: Number(form.cylMin),
          cylMax: Number(form.cylMax),
          mcomp: Number(form.mcomp),
          version: limit?.version,
        },
      },
      {
        onSuccess: () => {
          notify('success', t('saved'))
          onClose()
        },
        onError: error => setServer({ field: apiErrorField(error), message: errorMessage(error) }),
      },
    )
  }
  const options = (rows: { id: number; name: string }[]) => rows.map(row => ({ id: String(row.id), label: row.name }))
  return (
    <AppModal
      open
      size="lg"
      form
      dirty={dirty}
      busy={save.isPending}
      onClose={onClose}
      title={limit ? t('limits.editTitle') : t('limits.create')}
      footer={
        <>
          <Button variant="outline" isDisabled={save.isPending} onPress={onClose}>
            {tc('cancel')}
          </Button>
          <Button variant="primary" isPending={save.isPending} onPress={submit}>
            {t('save')}
          </Button>
        </>
      }
    >
      <div className="grid gap-4">
        {server && !server.field && (
          <Alert status="danger">
            <Alert.Indicator />
            <Alert.Content>
              <Alert.Description>{server.message}</Alert.Description>
            </Alert.Content>
          </Alert>
        )}
        <div className="grid gap-4 sm:grid-cols-3">
          <SelectField
            label={t('products.lensType')}
            isRequired
            value={form.lensTypeId}
            placeholder={t('select')}
            onChange={set('lensTypeId')}
            error={showErrors ? errors.lensTypeId : null}
            options={options(attributes.lensTypes)}
          />
          <SelectField
            label={t('products.index')}
            isRequired
            value={form.refractiveIndexId}
            placeholder={t('select')}
            onChange={set('refractiveIndexId')}
            error={showErrors ? errors.refractiveIndexId : null}
            options={options(attributes.refractiveIndexes)}
          />
          <SelectField
            label={t('products.design')}
            value={form.lensDesignId}
            placeholder={t('limits.allDesigns')}
            allowClear
            clearLabel={t('clearField', { field: t('products.design') })}
            onChange={set('lensDesignId')}
            options={options(attributes.designs)}
          />
        </div>
        <div className="grid gap-4 sm:grid-cols-5">
          {NUMBERS.map(field => (
            <TextInput
              key={field}
              label={label(field)}
              isRequired
              inputMode="decimal"
              maxLength={7}
              value={form[field]}
              onChange={set(field)}
              error={errors[field]}
              forceError={showErrors}
            />
          ))}
        </div>
        <p className="text-sm text-muted">{t('limits.mcompHint')}</p>
      </div>
    </AppModal>
  )
}
