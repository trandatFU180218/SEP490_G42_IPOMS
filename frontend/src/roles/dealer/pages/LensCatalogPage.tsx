import { Button } from '@heroui/react'
import { useMemo, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { FilterSelect } from '@/components/common/FilterSelect'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { SearchField } from '@/components/common/SearchField'
import { FilterBar } from '@/components/common/Toolbar'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import type { LensCatalogItem } from '@/types/order'
import { formatCurrency } from '@/utils/format'
import { LensDetailModal } from '@/domains/order/components/LensDetailModal'
import { useLensCatalog } from '@/domains/order/hooks/useOrderForm'

const PAGE_SIZE = 20
const KEYWORD_MAX = 100
const ALL = 'ALL'

/**
 * Lens catalog for Dealer / Branch (UC-DE-01 lookup, SRS III.3.3): lenses on sale with their attributes and retail
 * prices (VAT included); dealer accounts never see wholesale prices or discounts (GBR-CM-08). Read only. Data from
 * GET /catalog/lens-products (catalogApi.getLensProducts via useLensCatalog), filtered on the client: the catalog is small and cached.
 */
export function LensCatalogPage() {
  const { t } = useTranslation('orders')
  const errorMessage = useApiErrorMessage()
  const navigate = useNavigate()
  const { data, isLoading, error, errorUpdatedAt } = useLensCatalog()
  const [keyword, setKeyword] = useState('')
  const [type, setType] = useState(ALL)
  const [index, setIndex] = useState(ALL)
  const [page, setPage] = useState(0)
  // User 19/11: a row opens the lens detail (prices, then the attributes in the order of the RX form).
  const [opened, setOpened] = useState<LensCatalogItem | null>(null)
  const lenses = useMemo(() => data ?? [], [data])
  const indexLabel = (lens: LensCatalogItem) => lens.refractiveIndexLabel ?? lens.refractiveIndex.toFixed(2)
  const types = useMemo(() => [...new Set(lenses.map(lens => lens.lensTypeName))].sort(), [lenses])
  const indexes = useMemo(() => [...new Set(lenses.map(indexLabel))].sort(), [lenses])
  const rows = useMemo(() => {
    const word = keyword.trim().toLowerCase()
    return lenses.filter(
      lens =>
        (!word || [lens.nameDaisy, lens.nameLw, lens.daisyCode ?? '', lens.brand].some(text => text.toLowerCase().includes(word))) &&
        (type === ALL || lens.lensTypeName === type) &&
        (index === ALL || indexLabel(lens) === index),
    )
  }, [lenses, keyword, type, index])
  const totalPages = Math.max(1, Math.ceil(rows.length / PAGE_SIZE))
  const changed = keyword !== '' || type !== ALL || index !== ALL
  const reset = () => setPage(0)

  const columns: DataTableColumn<LensCatalogItem>[] = [
    {
      key: 'name',
      header: t('catalog.columns.name'),
      wrap: true,
      cell: lens => (
        <div className="grid">
          <span className="font-semibold text-foreground">{lens.nameDaisy}</span>
          {lens.daisyCode && <small>{t('catalog.code', { code: lens.daisyCode })}</small>}
        </div>
      ),
    },
    { key: 'brand', header: t('catalog.columns.brand'), cell: lens => lens.brand },
    {
      key: 'type',
      header: t('catalog.columns.type'),
      cell: lens => (
        <div className="grid">
          <span>{lens.lensTypeName}</span>
          <small>{lens.designName}</small>
        </div>
      ),
    },
    { key: 'index', header: t('catalog.columns.index'), cell: lens => <span className="tabular-nums">{indexLabel(lens)}</span> },
    {
      key: 'material',
      header: t('catalog.columns.material'),
      cell: lens => (
        <div className="grid">
          <span>{lens.materialName}</span>
          <small>{lens.coatingName}</small>
        </div>
      ),
    },
    { key: 'feature', header: t('catalog.columns.feature'), cell: lens => lens.polarxName ?? '-' },
    {
      key: 'single',
      header: t('catalog.columns.single'),
      className: 'text-right',
      cell: lens => <span className="tabular-nums">{formatCurrency(lens.unitPriceSingle)}</span>,
    },
    {
      key: 'pair',
      header: t('catalog.columns.pair'),
      className: 'text-right',
      cell: lens => <span className="tabular-nums font-semibold text-foreground">{formatCurrency(lens.unitPricePair)}</span>,
    },
  ]

  return (
    <>
      <PageHeader
        title={t('catalog.title')}
        description={t('catalog.description')}
        actions={
          <Button variant="primary" onPress={() => navigate(ROUTES.ORDER_CREATE)}>
            {t('list.create')}
          </Button>
        }
      />
      {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
      <FilterBar label={t('catalog.filters')}>
        <SearchField
          className="flex-1 basis-[240px]"
          label={t('catalog.search')}
          maxLength={KEYWORD_MAX}
          value={keyword}
          onChange={event => {
            setKeyword(event.target.value)
            reset()
          }}
        />
        <FilterSelect
          label={t('catalog.columns.type')}
          value={type}
          onChange={value => {
            setType(value)
            reset()
          }}
          options={[{ id: ALL, label: t('catalog.allTypes') }, ...types.map(name => ({ id: name, label: name }))]}
        />
        <FilterSelect
          label={t('catalog.columns.index')}
          value={index}
          className="sm:w-40"
          onChange={value => {
            setIndex(value)
            reset()
          }}
          options={[{ id: ALL, label: t('catalog.allIndexes') }, ...indexes.map(label => ({ id: label, label }))]}
        />
        {changed && (
          <Button
            variant="ghost"
            onPress={() => {
              setKeyword('')
              setType(ALL)
              setIndex(ALL)
              reset()
            }}
          >
            {t('list.clear')}
          </Button>
        )}
      </FilterBar>
      <DataTable
        columns={columns}
        data={rows.slice(page * PAGE_SIZE, page * PAGE_SIZE + PAGE_SIZE)}
        getRowKey={lens => lens.id}
        isLoading={isLoading}
        emptyText={changed ? t('list.noMatches') : t('catalog.empty')}
        label={t('catalog.title')}
        onRowClick={setOpened}
      />
      {!isLoading && <Pagination page={page} totalPages={totalPages} totalElements={rows.length} onPageChange={setPage} />}
      <LensDetailModal lens={opened} onClose={() => setOpened(null)} onCreateOrder={() => navigate(ROUTES.ORDER_CREATE)} />
    </>
  )
}
