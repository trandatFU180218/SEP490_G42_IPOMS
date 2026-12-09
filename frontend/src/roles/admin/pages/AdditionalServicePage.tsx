import { Alert, Button } from '@heroui/react'
import { Plus } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { FilterSelect } from '@/components/common/FilterSelect'
import { CheckList, SelectField, TextInput } from '@/components/common/FormFields'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { RowActions } from '@/components/common/RowActions'
import { SearchField } from '@/components/common/SearchField'
import { StatusBadge } from '@/components/common/StatusBadge'
import { FilterBar } from '@/components/common/Toolbar'
import { apiErrorField, useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useAllOption } from '@/hooks/useAllOption'
import { useDebounce } from '@/hooks/useDebounce'
import { notify } from '@/services/feedbackStore'
import type { AdditionalServiceAdminResponse, CatalogAttributes, PriceUnit } from '@/types/catalog'
import type { TintType } from '@/types/order'
import { PRICE_UNITS } from '@/domains/catalog/constants/catalogEnums'
import { formatCurrency } from '@/utils/format'
import { NOTE_MAX, parsePrice, SERVICE_CODE_PATTERN, SERVICE_NAME_MAX } from '@/domains/catalog/constants/catalogPolicy'
import { useAdditionalServices, useCatalogAttributes, useDeleteService, useSaveService } from '@/domains/catalog/hooks/useCatalogAdmin'

const ALL = 'ALL'
type Status = 'ACTIVE' | 'INACTIVE'
const TINT_TYPES: readonly TintType[] = ['SOLID', 'GRADIENT', 'SAMPLE', 'PHOTO']
/** Photochromic lenses (service_rule flags): ALLOWED = may be picked for them, REQUIRED = only for them. */
const PHOTO_FLAGS = ['ALLOWED', 'REQUIRED'] as const

/**
 * Additional Services (UC-SA-10): code (6 digits, DB V11), name, group, retail price, unit, status, compatibility rules.
 * Only active, non-deleted services are offered on the order form; submitted orders keep their snapshots. The over-limit
 * processing service (GBR-CM-02) is protected. Stopping a service is the BE DELETE (status INACTIVE); the BE has no way to
 * reactivate one and creates every service ACTIVE, so the status is only chosen when editing an active, unprotected service.
 */
export function AdditionalServicePage() {
  const { t } = useTranslation('admin')
  const allOf = useAllOption()
  const errorMessage = useApiErrorMessage()
  const attributes = useCatalogAttributes()
  const [keyword, setKeyword] = useState('')
  const [groupId, setGroupId] = useState(ALL)
  const [status, setStatus] = useState<Status | typeof ALL>(ALL)
  const [page, setPage] = useState(0)
  const [open, setOpen] = useState<AdditionalServiceAdminResponse | 'new' | null>(null)
  const [deleting, setDeleting] = useState<AdditionalServiceAdminResponse | null>(null)
  const remove = useDeleteService()
  const search = useDebounce(keyword.trim())
  const { data, isLoading, isFetching, error, errorUpdatedAt } = useAdditionalServices({
    keyword: search || undefined,
    serviceGroupId: groupId === ALL ? undefined : Number(groupId),
    status: status === ALL ? undefined : status,
    page,
    size: 20,
  })
  const reset = (apply: () => void) => {
    apply()
    setPage(0)
  }

  const columns: DataTableColumn<AdditionalServiceAdminResponse>[] = [
    {
      key: 'code',
      header: t('services.code'),
      cell: row => <span className="font-semibold tabular-nums text-foreground">{row.serviceCode}</span>,
    },
    {
      key: 'name',
      header: t('services.name'),
      wrap: true,
      cell: row => (
        <div className="grid">
          <span>{row.serviceName}</span>
          <small>{row.groupName}</small>
        </div>
      ),
    },
    {
      key: 'price',
      header: t('services.price'),
      className: 'text-right',
      cell: row => (
        <div className="grid tabular-nums">
          <span>{formatCurrency(row.retailPrice)}</span>
          <small>{t(`priceUnit.${row.priceUnit}`)}</small>
        </div>
      ),
    },
    {
      key: 'status',
      header: t('columns.status'),
      cell: row => (
        <div className="flex flex-wrap gap-1">
          <StatusBadge tone={row.status === 'ACTIVE' ? 'success' : 'neutral'}>{t(`activeStatus.${row.status}`)}</StatusBadge>
          {row.isMandatoryOverLimit && <StatusBadge tone="info">{t('services.protected')}</StatusBadge>}
        </div>
      ),
    },
    {
      key: 'actions',
      header: t('columns.actions'),
      cell: row => (
        <RowActions
          menuLabel={t('services.moreActions', { code: row.serviceCode })}
          menu={row.isMandatoryOverLimit || row.status !== 'ACTIVE' ? [] : [{ id: 'delete', label: t('delete'), danger: true, onAction: () => setDeleting(row) }]}
        >
          <Button size="sm" variant="outline" onPress={() => setOpen(row)}>
            {t('viewEdit')}
          </Button>
        </RowActions>
      ),
    },
  ]

  return (
    <>
      <PageHeader
        title={t('services.title')}
        description={t('services.description')}
        actions={
          <Button variant="primary" onPress={() => setOpen('new')}>
            <Plus size={15} aria-hidden="true" />
            {t('services.create')}
          </Button>
        }
      />
      {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
      <FilterBar label={t('filters')}>
        <SearchField
          className="flex-1 basis-[240px]"
          label={t('services.search')}
          maxLength={100}
          value={keyword}
          onChange={event => reset(() => setKeyword(event.target.value))}
        />
        <FilterSelect
          label={t('services.group')}
          value={groupId}
          className="sm:w-52"
          onChange={value => reset(() => setGroupId(value))}
          options={[
            { id: ALL, label: allOf(t('services.group')) },
            ...(attributes.data?.serviceGroups ?? []).map(row => ({ id: String(row.id), label: row.name })),
          ]}
        />
        <FilterSelect
          label={t('columns.status')}
          value={status}
          onChange={value => reset(() => setStatus(value as Status | typeof ALL))}
          options={[
            { id: ALL, label: allOf(t('columns.status')) },
            { id: 'ACTIVE', label: t('activeStatus.ACTIVE'), tone: 'success' },
            { id: 'INACTIVE', label: t('activeStatus.INACTIVE'), tone: 'neutral' },
          ]}
        />
        {(keyword || groupId !== ALL || status !== ALL) && (
          <Button
            variant="ghost"
            onPress={() =>
              reset(() => {
                setKeyword('')
                setGroupId(ALL)
                setStatus(ALL)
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
        label={t('services.title')}
        emptyText={t('noMatches')}
        selectedKey={open && open !== 'new' ? open.id : null}
      />
      {data && <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />}
      {open && attributes.data && (
        <ServiceDialog service={open === 'new' ? null : open} attributes={attributes.data} onClose={() => setOpen(null)} />
      )}
      {deleting && (
        <ConfirmDialog
          open
          tone="danger"
          busy={remove.isPending}
          title={t('services.deleteTitle')}
          confirmLabel={t('delete')}
          cancelLabel={t('cancel')}
          message={t('services.deleteMessage', { name: deleting.serviceName })}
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

/** Create / update (UC-SA-10 flows 6.1, 6.2); the code is read-only once created. */
function ServiceDialog({
  service,
  attributes,
  onClose,
}: {
  service: AdditionalServiceAdminResponse | null
  attributes: CatalogAttributes
  onClose: () => void
}) {
  const { t } = useTranslation('admin')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const save = useSaveService()
  // BE: create is always ACTIVE, update keeps the status, only DELETE stops a service and nothing reactivates it.
  const canStop = !!service && service.status === 'ACTIVE' && !service.isMandatoryOverLimit
  const initial = {
    serviceCode: service?.serviceCode ?? '',
    serviceName: service?.serviceName ?? '',
    serviceGroupId: service ? String(service.serviceGroupId) : '',
    retailPrice: service ? String(service.retailPrice) : '',
    priceUnit: service?.priceUnit ?? ('PAIR' as PriceUnit),
    note: service?.note ?? '',
    status: service?.status ?? ('ACTIVE' as Status),
    lensTypeIds: (service?.rules ?? [])
      .map(rule => rule.lensTypeId)
      .filter((value): value is number => value !== null)
      .map(String),
    minIndex: service?.rules.find(rule => rule.minIndexValue !== null)?.minIndexValue?.toFixed(2) ?? '',
    tintType: service?.tintType ?? '',
    // The form sets the same flags on every rule; a service without rules fits every lens, photochromic or not.
    photo: (() => {
      const rule = service?.rules[0]
      const allowed = rule?.photochromicAllowed ?? true
      const required = rule?.photochromicRequired ?? false
      return [...(allowed ? ['ALLOWED'] : []), ...(required ? ['REQUIRED'] : [])]
    })(),
  }
  const [form, setForm] = useState(initial)
  const [showErrors, setShowErrors] = useState(false)
  const [server, setServer] = useState<{ field?: string; message: string } | null>(null)
  const set =
    <K extends keyof typeof form>(field: K) =>
    (value: (typeof form)[K]) => {
      setForm(current => ({ ...current, [field]: value }))
      setServer(null)
    }
  const fieldError = (field: string) => (server?.field === field ? server.message : null)
  const errors = {
    serviceCode: service
      ? null
      : !form.serviceCode.trim()
        ? tc('validation.required', { field: t('services.code') })
        : !SERVICE_CODE_PATTERN.test(form.serviceCode.trim())
          ? t('services.codeRule')
          : fieldError('serviceCode'),
    serviceName: !form.serviceName.trim() ? tc('validation.required', { field: t('services.name') }) : fieldError('serviceName'),
    serviceGroupId: !form.serviceGroupId ? tc('validation.required', { field: t('services.group') }) : null,
    retailPrice: !form.retailPrice.trim()
      ? tc('validation.required', { field: t('services.price') })
      : !parsePrice(form.retailPrice)
        ? t('prices.priceRule')
        : fieldError('retailPrice'),
    status: fieldError('status'),
  }
  const dirty = JSON.stringify(form) !== JSON.stringify(initial)
  const submit = () => {
    setShowErrors(true)
    if (Object.values(errors).some(Boolean)) return
    if (service && !dirty) {
      onClose()
      return
    }
    const minIndexValue = form.minIndex ? Number(form.minIndex) : null
    // service_rule: one row per selected lens type (or one row for every type) with the minimum index; none = every lens.
    // Photochromic flags other than the default (allowed, not required) need a row too, so a row for every type is added then.
    const photochromicAllowed = form.photo.includes('ALLOWED') || form.photo.includes('REQUIRED')
    const photochromicRequired = form.photo.includes('REQUIRED')
    const custom = !photochromicAllowed || photochromicRequired
    const base = form.lensTypeIds.length
      ? form.lensTypeIds.map(id => ({ lensTypeId: Number(id), minIndexValue }))
      : minIndexValue || custom
        ? [{ lensTypeId: null, minIndexValue }]
        : []
    const rules = base.map(rule => ({ ...rule, photochromicAllowed, photochromicRequired }))
    save.mutate(
      {
        id: service?.id,
        body: {
          serviceCode: service ? undefined : form.serviceCode.trim(),
          serviceName: form.serviceName.trim(),
          serviceGroupId: Number(form.serviceGroupId),
          retailPrice: parsePrice(form.retailPrice) ?? 0,
          priceUnit: form.priceUnit,
          note: form.note.trim(),
          status: form.status,
          rules,
          tintType: form.tintType ? (form.tintType as TintType) : null,
          version: service?.version,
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
  const indexes = [...new Set(attributes.refractiveIndexes.map(row => row.value.toFixed(2)))]
  return (
    <AppModal
      open
      size="lg"
      form
      dirty={dirty}
      busy={save.isPending}
      onClose={onClose}
      title={service ? t('services.editTitle', { code: service.serviceCode }) : t('services.create')}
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
        {service?.isMandatoryOverLimit && (
          <Alert status="accent">
            <Alert.Indicator />
            <Alert.Content>
              <Alert.Description>{t('services.protectedNote')}</Alert.Description>
            </Alert.Content>
          </Alert>
        )}
        <div className="grid gap-4 sm:grid-cols-2">
          <TextInput
            label={t('services.code')}
            isRequired={!service}
            isReadOnly={!!service}
            value={form.serviceCode}
            maxLength={6}
            inputMode="numeric"
            onChange={set('serviceCode')}
            error={errors.serviceCode}
            forceError={showErrors}
          />
          <TextInput
            label={t('services.name')}
            isRequired
            value={form.serviceName}
            maxLength={SERVICE_NAME_MAX}
            onChange={set('serviceName')}
            error={errors.serviceName}
            forceError={showErrors}
          />
          <SelectField
            label={t('services.group')}
            isRequired
            value={form.serviceGroupId}
            placeholder={t('select')}
            onChange={set('serviceGroupId')}
            error={showErrors ? errors.serviceGroupId : null}
            options={attributes.serviceGroups.map(row => ({ id: String(row.id), label: row.name }))}
          />
          <div className="grid gap-4 sm:grid-cols-2">
            <TextInput
              label={t('services.price')}
              isRequired
              value={form.retailPrice}
              maxLength={15}
              inputMode="numeric"
              onChange={set('retailPrice')}
              error={errors.retailPrice}
              forceError={showErrors}
            />
            <SelectField
              label={t('services.unit')}
              value={form.priceUnit}
              onChange={value => set('priceUnit')(value as PriceUnit)}
              // ORDER (rush fee per order) is not offered yet (be-missing 57); a service already stored with it keeps it.
              options={[...PRICE_UNITS, ...(form.priceUnit === 'ORDER' ? ['ORDER' as const] : [])].map(id => ({
                id,
                label: t(`priceUnit.${id}`),
              }))}
            />
          </div>
          {canStop ? (
            <SelectField
              label={t('columns.status')}
              value={form.status}
              onChange={value => set('status')(value as Status)}
              error={showErrors ? errors.status : null}
              options={[
                { id: 'ACTIVE', label: t('activeStatus.ACTIVE') },
                { id: 'INACTIVE', label: t('activeStatus.INACTIVE') },
              ]}
            />
          ) : (
            <div className="grid gap-1.5 text-sm">
              <span className="font-medium">{t('columns.status')}</span>
              <span>
                <StatusBadge tone={form.status === 'ACTIVE' ? 'success' : 'neutral'}>{t(`activeStatus.${form.status}`)}</StatusBadge>
              </span>
            </div>
          )}
          <SelectField
            label={t('services.minIndex')}
            value={form.minIndex}
            placeholder={t('none')}
            allowClear
            clearLabel={t('clearField', { field: t('services.minIndex') })}
            onChange={set('minIndex')}
            options={indexes.map(value => ({ id: value, label: value }))}
          />
          <SelectField
            label={t('services.tintType')}
            value={form.tintType}
            placeholder={t('services.tintNone')}
            allowClear
            clearLabel={t('clearField', { field: t('services.tintType') })}
            onChange={set('tintType')}
            options={TINT_TYPES.map(id => ({ id, label: t(`services.tintTypes.${id}`) }))}
          />
          <TextInput
            className="sm:col-span-2"
            label={t('services.note')}
            multiline
            value={form.note}
            maxLength={NOTE_MAX}
            onChange={set('note')}
          />
        </div>
        <CheckList
          label={t('services.lensTypes')}
          columns={3}
          value={form.lensTypeIds}
          onChange={set('lensTypeIds')}
          options={attributes.lensTypes.map(row => ({ id: String(row.id), label: row.name }))}
        />
        <CheckList
          label={t('services.photochromic')}
          columns={2}
          value={form.photo}
          onChange={value => set('photo')(value.includes('REQUIRED') && !value.includes('ALLOWED') ? [...value, 'ALLOWED'] : value)}
          options={PHOTO_FLAGS.map(id => ({ id, label: t(`services.photochromicFlags.${id}`) }))}
        />
        <p className="text-sm text-muted">{t('services.rulesHint')}</p>
      </div>
    </AppModal>
  )
}
