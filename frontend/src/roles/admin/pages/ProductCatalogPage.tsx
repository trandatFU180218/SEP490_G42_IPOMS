import { Alert, Button } from '@heroui/react'
import { FileSpreadsheet, Plus } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { DetailPanel } from '@/components/common/DetailPanel'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { FilterSelect } from '@/components/common/FilterSelect'
import { SelectField, TextInput } from '@/components/common/FormFields'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { SearchField } from '@/components/common/SearchField'
import { FilterBar } from '@/components/common/Toolbar'
import { apiErrorField, useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useAllOption } from '@/hooks/useAllOption'
import { useDebounce } from '@/hooks/useDebounce'
import { notify } from '@/services/feedbackStore'
import type { Availability, CatalogAttributes, LensProductResponse, LensProductStatus } from '@/types/catalog'
import { formatCurrency } from '@/utils/format'
import { AvailabilityBadge, LensStatusBadge } from '@/domains/catalog/components/CatalogBadges'
import { DAISY_CODE_MAX, LENS_NAME_MAX, LW_CODE_MAX, AVAILABILITY_TONE } from '@/domains/catalog/constants/catalogPolicy'
import { useCatalogAttributes, useLensProducts, useSaveLensProduct } from '@/domains/catalog/hooks/useCatalogAdmin'
import { ImportFileDialog } from '../components/ImportFileDialog'

const ALL = 'ALL'
const LENS_STATUSES: LensProductStatus[] = ['ACTIVE', 'HIDDEN', 'INACTIVE']
const options = (rows: { id: number; name: string }[] | undefined) => (rows ?? []).map(row => ({ id: String(row.id), label: row.name }))

/**
 * Product Catalog (UC-SA-11): every lens product, Available or not. Availability is computed by the server (active,
 * price in the published price list in effect, blank in the conversion table: GBR-SA-01) and cannot be forced; prices
 * change only through Price Lists. Import from Excel: UC-SA-12.
 */
export function ProductCatalogPage() {
  const { t } = useTranslation('admin')
  const allOf = useAllOption()
  const errorMessage = useApiErrorMessage()
  const attributes = useCatalogAttributes()
  const [keyword, setKeyword] = useState('')
  const [lensTypeId, setLensTypeId] = useState(ALL)
  const [indexId, setIndexId] = useState(ALL)
  const [coatingId, setCoatingId] = useState(ALL)
  const [availability, setAvailability] = useState<Availability | typeof ALL>(ALL)
  const [page, setPage] = useState(0)
  const [open, setOpen] = useState<LensProductResponse | 'new' | null>(null)
  const [importing, setImporting] = useState(false)
  const search = useDebounce(keyword.trim())
  const { data, isLoading, isFetching, error, errorUpdatedAt } = useLensProducts({
    keyword: search || undefined,
    lensTypeId: lensTypeId === ALL ? undefined : Number(lensTypeId),
    refractiveIndexId: indexId === ALL ? undefined : Number(indexId),
    coatingId: coatingId === ALL ? undefined : Number(coatingId),
    availability: availability === ALL ? undefined : availability,
    page,
    size: 20,
  })
  const changed = keyword !== '' || lensTypeId !== ALL || indexId !== ALL || coatingId !== ALL || availability !== ALL
  const reset = (apply: () => void) => {
    apply()
    setPage(0)
  }

  const columns: DataTableColumn<LensProductResponse>[] = [
    {
      key: 'code',
      header: t('products.daisyCode'),
      cell: row => (
        <div className="grid">
          <span className="font-semibold tabular-nums text-foreground">{row.daisyCode}</span>
          <small>{row.lwCode ?? '-'}</small>
        </div>
      ),
    },
    { key: 'name', header: t('products.name'), wrap: true, cell: row => row.nameDaisy },
    {
      key: 'spec',
      header: t('products.typeIndex'),
      cell: row => (
        <div className="grid">
          <span>{row.lensTypeName}</span>
          <small>
            {row.refractiveIndexName} · {row.designName}
          </small>
        </div>
      ),
    },
    {
      key: 'price',
      header: t('products.pricePairPiece'),
      className: 'text-right',
      cell: row => (
        <div className="grid tabular-nums">
          <span>{formatCurrency(row.retailPricePair)}</span>
          <small>{formatCurrency(row.retailPricePiece)}</small>
        </div>
      ),
    },
    {
      key: 'availability',
      header: t('products.availability'),
      wrap: true,
      cell: row => (
        <div className="grid gap-1">
          <AvailabilityBadge value={row.availability} />
          {!!row.unavailableReasons.length && (
            <small>{row.unavailableReasons.map(reason => t(`unavailableReason.${reason}`)).join(', ')}</small>
          )}
        </div>
      ),
    },
    {
      key: 'actions',
      header: t('columns.actions'),
      cell: row => (
        <Button size="sm" variant="outline" onPress={() => setOpen(row)}>
          {t('viewEdit')}
        </Button>
      ),
    },
  ]

  return (
    <>
      <PageHeader
        title={t('products.title')}
        description={t('products.description')}
        actions={
          <>
            <Button variant="outline" onPress={() => setImporting(true)}>
              <FileSpreadsheet size={15} aria-hidden="true" />
              {t('products.import')}
            </Button>
            <Button variant="primary" onPress={() => setOpen('new')}>
              <Plus size={15} aria-hidden="true" />
              {t('products.create')}
            </Button>
          </>
        }
      />
      {(error || attributes.error) && (
        <FeedbackNotice status="danger" message={errorMessage((error ?? attributes.error) as Error)} eventKey={errorUpdatedAt} />
      )}
      <FilterBar label={t('filters')}>
        <SearchField
          className="flex-1 basis-[240px]"
          label={t('products.search')}
          maxLength={100}
          value={keyword}
          onChange={event => reset(() => setKeyword(event.target.value))}
        />
        <FilterSelect
          label={t('products.lensType')}
          value={lensTypeId}
          className="sm:w-52"
          onChange={value => reset(() => setLensTypeId(value))}
          options={[{ id: ALL, label: allOf(t('products.lensType')) }, ...options(attributes.data?.lensTypes)]}
        />
        <FilterSelect
          label={t('products.index')}
          value={indexId}
          onChange={value => reset(() => setIndexId(value))}
          options={[{ id: ALL, label: allOf(t('products.index')) }, ...options(attributes.data?.refractiveIndexes)]}
        />
        <FilterSelect
          label={t('products.coating')}
          value={coatingId}
          onChange={value => reset(() => setCoatingId(value))}
          options={[{ id: ALL, label: allOf(t('products.coating')) }, ...options(attributes.data?.coatings)]}
        />
        <FilterSelect
          label={t('products.availability')}
          value={availability}
          onChange={value => reset(() => setAvailability(value as Availability | typeof ALL))}
          options={[
            { id: ALL, label: allOf(t('products.availability')) },
            { id: 'AVAILABLE', label: t('availability.AVAILABLE'), tone: AVAILABILITY_TONE.AVAILABLE },
            { id: 'UNAVAILABLE', label: t('availability.UNAVAILABLE'), tone: AVAILABILITY_TONE.UNAVAILABLE },
          ]}
        />
        {changed && (
          <Button
            variant="ghost"
            onPress={() =>
              reset(() => {
                setKeyword('')
                setLensTypeId(ALL)
                setIndexId(ALL)
                setCoatingId(ALL)
                setAvailability(ALL)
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
        label={t('products.title')}
        emptyText={t('noMatches')}
        selectedKey={open && open !== 'new' ? open.id : null}
      />
      {data && <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />}
      {open && attributes.data && (
        <ProductDialog product={open === 'new' ? null : open} attributes={attributes.data} onClose={() => setOpen(null)} />
      )}
      {importing && <ImportFileDialog type="LENS" onClose={() => setImporting(false)} />}
    </>
  )
}

type ProductForm = {
  daisyCode: string
  nameDaisy: string
  lwCode: string
  brandId: string
  lensTypeId: string
  designId: string
  visionZoneId: string
  refractiveIndexId: string
  materialId: string
  coatingId: string
  colorId: string
  colorFeatureId: string
  status: LensProductStatus
}
const id = (value: number | null | undefined) => (value ? String(value) : '')

/** Create / update a lens product (UC-SA-11 flows 6.1, 6.2): identity and attributes; price and availability are read-only. */
function ProductDialog({
  product,
  attributes,
  onClose,
}: {
  product: LensProductResponse | null
  attributes: CatalogAttributes
  onClose: () => void
}) {
  const { t } = useTranslation('admin')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const save = useSaveLensProduct()
  const initial: ProductForm = {
    daisyCode: product?.daisyCode ?? '',
    nameDaisy: product?.nameDaisy ?? '',
    lwCode: product?.lwCode ?? '',
    brandId: id(product?.brandId),
    lensTypeId: id(product?.lensTypeId),
    designId: id(product?.designId),
    visionZoneId: id(product?.visionZoneId),
    refractiveIndexId: id(product?.refractiveIndexId),
    materialId: id(product?.materialId),
    coatingId: id(product?.coatingId),
    colorId: id(product?.colorId),
    colorFeatureId: id(product?.colorFeatureId),
    status: product?.status ?? 'ACTIVE',
  }
  const [form, setForm] = useState(initial)
  const [showErrors, setShowErrors] = useState(false)
  const [server, setServer] = useState<{ field?: string; message: string } | null>(null)
  const set = (field: keyof ProductForm) => (value: string) => {
    setForm(current => ({ ...current, [field]: value }))
    setServer(null)
  }
  const fieldError = (field: string) => (server?.field === field ? server.message : null)
  const need = (field: keyof ProductForm, label: string) =>
    !form[field].trim() ? tc('validation.required', { field: label }) : fieldError(field)
  const errors = {
    daisyCode: need('daisyCode', t('products.daisyCode')),
    nameDaisy: need('nameDaisy', t('products.name')),
    brandId: need('brandId', t('products.brand')),
    lensTypeId: need('lensTypeId', t('products.lensType')),
    designId: need('designId', t('products.design')),
    refractiveIndexId: need('refractiveIndexId', t('products.index')),
    materialId: need('materialId', t('products.material')),
  }
  const dirty = JSON.stringify(form) !== JSON.stringify(initial)
  const submit = () => {
    setShowErrors(true)
    if (Object.values(errors).some(Boolean)) return
    if (product && !dirty) {
      onClose()
      return
    }
    const num = (value: string) => (value ? Number(value) : null)
    save.mutate(
      {
        id: product?.id,
        body: {
          daisyCode: form.daisyCode.trim(),
          nameDaisy: form.nameDaisy.trim(),
          lwCode: form.lwCode.trim(),
          brandId: Number(form.brandId),
          lensTypeId: Number(form.lensTypeId),
          designId: Number(form.designId),
          visionZoneId: num(form.visionZoneId),
          refractiveIndexId: Number(form.refractiveIndexId),
          materialId: Number(form.materialId),
          coatingId: num(form.coatingId),
          colorId: num(form.colorId),
          colorFeatureId: num(form.colorFeatureId),
          status: form.status,
          // Prices are not edited here; the stored ones go back, or the update would clear them.
          retailPricePair: product?.retailPricePair ?? null,
          retailPricePiece: product?.retailPricePiece ?? null,
          version: product?.version,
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
  const select = (field: keyof ProductForm, label: string, rows: { id: number; name: string }[], required = false) => (
    <SelectField
      label={label}
      isRequired={required}
      value={form[field]}
      placeholder={required ? t('select') : t('none')}
      allowClear={!required}
      clearLabel={t('clearField', { field: label })}
      onChange={set(field)}
      error={showErrors ? ((errors as Record<string, string | null>)[field] ?? null) : null}
      options={options(rows)}
    />
  )

  return (
    <DetailPanel
      open
      size="md"
      form
      dirty={dirty}
      busy={save.isPending}
      onClose={onClose}
      title={product ? t('products.editTitle', { code: product.daisyCode }) : t('products.create')}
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
        <Alert status="accent">
          <Alert.Indicator />
          <Alert.Content>
            <Alert.Description>{t('products.availabilityNote')}</Alert.Description>
          </Alert.Content>
        </Alert>
        {server && !server.field && (
          <Alert status="danger">
            <Alert.Indicator />
            <Alert.Content>
              <Alert.Description>{server.message}</Alert.Description>
            </Alert.Content>
          </Alert>
        )}
        <div className="grid gap-4 sm:grid-cols-2">
          <TextInput
            label={t('products.daisyCode')}
            isRequired
            value={form.daisyCode}
            maxLength={DAISY_CODE_MAX}
            onChange={set('daisyCode')}
            error={errors.daisyCode}
            forceError={showErrors}
          />
          <TextInput label={t('products.lwCode')} value={form.lwCode} maxLength={LW_CODE_MAX} onChange={set('lwCode')} />
          <TextInput
            className="sm:col-span-2"
            label={t('products.name')}
            isRequired
            value={form.nameDaisy}
            maxLength={LENS_NAME_MAX}
            onChange={set('nameDaisy')}
            error={errors.nameDaisy}
            forceError={showErrors}
          />
          {select('brandId', t('products.brand'), attributes.brands, true)}
          {select('lensTypeId', t('products.lensType'), attributes.lensTypes, true)}
          {select('designId', t('products.design'), attributes.designs, true)}
          {select('visionZoneId', t('products.visionZone'), attributes.visionZones)}
          {select('refractiveIndexId', t('products.index'), attributes.refractiveIndexes, true)}
          {select('materialId', t('products.material'), attributes.materials, true)}
          {select('coatingId', t('products.coating'), attributes.coatings)}
          {select('colorId', t('products.color'), attributes.colors)}
          {select('colorFeatureId', t('products.colorFeature'), attributes.colorFeatures)}
          <SelectField
            label={t('products.status')}
            value={form.status}
            onChange={set('status')}
            options={LENS_STATUSES.map(value => ({ id: value, label: t(`lensStatus.${value}`) }))}
          />
        </div>
        {product && (
          <DescriptionList columns={3}>
            <DescriptionItem label={t('products.pricePair')}>
              <span className="tabular-nums">{formatCurrency(product.retailPricePair)}</span>
            </DescriptionItem>
            <DescriptionItem label={t('products.pricePiece')}>
              <span className="tabular-nums">{formatCurrency(product.retailPricePiece)}</span>
            </DescriptionItem>
            <DescriptionItem label={t('products.priceVersion')}>{product.priceListVersion ?? '-'}</DescriptionItem>
            <DescriptionItem label={t('products.availability')}>
              <AvailabilityBadge value={product.availability} />
            </DescriptionItem>
            <DescriptionItem label={t('products.reasons')}>
              {product.unavailableReasons.map(reason => t(`unavailableReason.${reason}`)).join(', ') || '-'}
            </DescriptionItem>
            <DescriptionItem label={t('products.blankCount')}>
              <span className="tabular-nums">{product.blankCount}</span>
            </DescriptionItem>
            <DescriptionItem label={t('products.status')}>
              <LensStatusBadge status={product.status} />
            </DescriptionItem>
          </DescriptionList>
        )}
      </div>
    </DetailPanel>
  )
}
