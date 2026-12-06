import { Alert, Button, Input } from '@heroui/react'
import { ListPlus, Trash2 } from 'lucide-react'
import { useMemo, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useParams } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DateInput } from '@/components/common/DateInput'
import { DetailRow, DetailRows } from '@/components/common/DetailGroups'
import { KeyFigure, KeyFigures } from '@/components/common/DetailLayout'
import { EmptyState } from '@/components/common/EmptyState'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { TextInput } from '@/components/common/FormFields'
import { PageHeader } from '@/components/common/PageHeader'
import { SearchField } from '@/components/common/SearchField'
import { Section } from '@/components/common/Section'
import { FilterBar } from '@/components/common/Toolbar'
import { factoryToday } from '@/constants/dateRules'
import { ROUTES } from '@/constants/routes'
import { apiErrorField, useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { notify } from '@/services/feedbackStore'
import type { PriceListItem } from '@/types/catalog'
import { formatCurrency, formatDate } from '@/utils/format'
import { PriceListStatusBadge } from '@/domains/catalog/components/CatalogBadges'
import { isPriceMissing, parsePrice, VERSION_CODE_PATTERN } from '@/domains/catalog/constants/catalogPolicy'
import { useAdditionalServices, useLensProducts, usePriceList, useSavePriceList } from '@/domains/catalog/hooks/useCatalogAdmin'
import { PublishPriceListDialog } from '../components/PublishPriceListDialog'
import { DateTime } from '@/components/common/DateTime'

/** Editable row: prices as typed (digits, separators allowed). */
type Row = PriceListItem & { key: string; pair: string; piece: string }
const toRow = (item: PriceListItem): Row => ({
  ...item,
  key: item.lensProductId ? `L${item.lensProductId}` : `S${item.additionalServiceId}`,
  pair: item.retailPricePair ? String(item.retailPricePair) : '',
  piece: item.retailPricePiece ? String(item.retailPricePiece) : '',
})

/**
 * Price list version (UC-SA-07 / 08). Draft: edit the identifier, effective date and the price of each lens product
 * (pair / piece) and service; missing prices are allowed and flagged, publishing needs them all. Published / archived:
 * read-only.
 */
export function PriceListDetailPage() {
  const { t } = useTranslation('admin')
  const errorMessage = useApiErrorMessage()
  const id = Number(useParams().priceListId)
  const { data, isLoading, error, errorUpdatedAt } = usePriceList(Number.isFinite(id) ? id : null)
  const lenses = useLensProducts({ page: 0, size: 500 })
  const services = useAdditionalServices({ page: 0, size: 200 })
  const save = useSavePriceList()
  const [code, setCode] = useState('')
  const [effectiveFrom, setEffectiveFrom] = useState('')
  const [rows, setRows] = useState<Row[]>([])
  const [keyword, setKeyword] = useState('')
  const [onlyMissing, setOnlyMissing] = useState(false)
  const [publishing, setPublishing] = useState(false)
  const [server, setServer] = useState<{ field?: string; message: string } | null>(null)
  const [loadedVersion, setLoadedVersion] = useState<number | null>(null)
  const editable = data?.status === 'DRAFT'

  // Load the server version into the form when it first arrives or after a save (adjusting state while rendering).
  if (data && loadedVersion !== data.version) {
    setLoadedVersion(data.version)
    setCode(data.versionCode)
    setEffectiveFrom(data.effectiveFrom ?? '')
    setRows(data.items.map(toRow))
  }

  const original = useMemo(
    () =>
      JSON.stringify(
        data
          ? {
              code: data.versionCode,
              date: data.effectiveFrom ?? '',
              rows: data.items.map(toRow).map(row => [row.key, row.pair, row.piece]),
            }
          : null,
      ),
    [data],
  )
  const dirty = !!data && JSON.stringify({ code, date: effectiveFrom, rows: rows.map(row => [row.key, row.pair, row.piece]) }) !== original
  const missing = rows.filter(isPriceMissing).length
  const absent = [
    ...(lenses.data?.content ?? [])
      .filter(lens => !rows.some(row => row.lensProductId === lens.id))
      .map(lens =>
        toRow({
          lensProductId: lens.id,
          additionalServiceId: null,
          code: lens.daisyCode,
          name: lens.nameDaisy,
          retailPricePair: null,
          retailPricePiece: null,
        }),
      ),
    ...(services.data?.content ?? [])
      .filter(service => !rows.some(row => row.additionalServiceId === service.id))
      .map(service =>
        toRow({
          lensProductId: null,
          additionalServiceId: service.id,
          code: service.serviceCode,
          name: service.serviceName,
          retailPricePair: null,
          retailPricePiece: null,
        }),
      ),
  ]
  const search = keyword.trim().toLowerCase()
  const shown = rows.filter(
    row =>
      (!search || row.code.toLowerCase().includes(search) || row.name.toLowerCase().includes(search)) &&
      (!onlyMissing || isPriceMissing(row)),
  )
  const today = factoryToday()
  const codeError = !code.trim()
    ? t('prices.codeRequired')
    : !VERSION_CODE_PATTERN.test(code.trim())
      ? t('prices.codeRule')
      : server?.field === 'versionCode'
        ? server.message
        : null
  const dateError =
    effectiveFrom && effectiveFrom < today ? t('prices.pastDate') : server?.field === 'effectiveFrom' ? server.message : null
  const priceError = rows.some(row => (row.pair && !parsePrice(row.pair)) || (row.piece && !parsePrice(row.piece)))
    ? t('prices.priceRule')
    : null

  const update = (key: string, field: 'pair' | 'piece', value: string) => {
    setRows(current => current.map(row => (row.key === key ? { ...row, [field]: value } : row)))
    setServer(null)
  }
  const submit = () => {
    if (!data || codeError || dateError || priceError) {
      if (priceError) notify('danger', priceError)
      return
    }
    save.mutate(
      {
        id: data.id,
        body: {
          versionCode: code.trim(),
          effectiveFrom: effectiveFrom || null,
          version: data.version,
          items: rows.map(row => ({
            lensProductId: row.lensProductId,
            additionalServiceId: row.additionalServiceId,
            retailPricePair: parsePrice(row.pair),
            retailPricePiece: row.lensProductId ? parsePrice(row.piece) : null,
          })),
        },
      },
      {
        onSuccess: () => notify('success', t('saved')),
        onError: failure => {
          setServer({ field: apiErrorField(failure), message: errorMessage(failure) })
          notify('danger', errorMessage(failure))
        },
      },
    )
  }

  const price = (row: Row, field: 'pair' | 'piece') => {
    if (field === 'piece' && !row.lensProductId) return <span className="text-muted">-</span>
    const value = row[field]
    if (!editable) return <span className="tabular-nums">{formatCurrency(parsePrice(value))}</span>
    const invalid = !!value && !parsePrice(value)
    return (
      <Input
        aria-label={`${field === 'pair' ? t('prices.pricePair') : t('prices.pricePiece')} ${row.code}`}
        value={value}
        inputMode="numeric"
        maxLength={15}
        placeholder={t('prices.noPrice')}
        aria-invalid={invalid || undefined}
        className={`w-32 text-right tabular-nums ${invalid ? 'border-danger' : ''}`}
        onChange={event => update(row.key, field, event.target.value)}
      />
    )
  }
  const columns: DataTableColumn<Row>[] = [
    {
      key: 'code',
      header: t('prices.itemCode'),
      cell: row => (
        <div className="grid">
          <span className="font-semibold tabular-nums text-foreground">{row.code}</span>
          <small>{row.lensProductId ? t('prices.kindLens') : t('prices.kindService')}</small>
        </div>
      ),
    },
    {
      key: 'name',
      header: t('products.name'),
      wrap: true,
      cell: row => (
        <div className="grid gap-1">
          <span>{row.name}</span>
          {isPriceMissing(row) && <small className="text-danger">{t('prices.noPrice')}</small>}
        </div>
      ),
    },
    { key: 'pair', header: t('prices.pricePair'), className: 'text-right', cell: row => price(row, 'pair') },
    { key: 'piece', header: t('prices.pricePiece'), className: 'text-right', cell: row => price(row, 'piece') },
    ...(editable
      ? [
          {
            key: 'actions',
            header: t('columns.actions'),
            cell: (row: Row) => (
              <Button
                size="sm"
                variant="ghost"
                isIconOnly
                aria-label={t('prices.removeItem', { code: row.code })}
                onPress={() => setRows(current => current.filter(item => item.key !== row.key))}
              >
                <Trash2 size={15} />
              </Button>
            ),
          },
        ]
      : []),
  ]

  const back = { to: ROUTES.PRICE_LISTS, label: t('prices.title') }
  if (isLoading)
    return (
      <>
        <PageHeader back={back} title={t('prices.title')} />
        <p className="text-sm text-muted">{t('loading')}</p>
      </>
    )
  if (!data)
    return (
      <>
        <PageHeader back={back} title={t('prices.title')} />
        {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
        <EmptyState title={t('prices.notFound')} />
      </>
    )

  return (
    <>
      <PageHeader
        back={back}
        title={data.versionCode}
        meta={<PriceListStatusBadge status={data.status} applicability={data.applicability} />}
        description={editable ? t('prices.draftHint') : t('prices.readOnly')}
        actions={
          editable ? (
            <>
              <Button variant="outline" isDisabled={dirty || save.isPending} onPress={() => setPublishing(true)}>
                {t('prices.publish')}
              </Button>
              <Button variant="primary" isPending={save.isPending} isDisabled={!dirty} onPress={submit}>
                {t('prices.saveDraft')}
              </Button>
            </>
          ) : undefined
        }
      />
      {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
      {/* User 19/11 redesign (bento): items, missing prices and readiness as tiles; created / published as rows next to the inputs. */}
      <div className="mb-5">
        <KeyFigures label={t('prices.versionInfo')}>
          <KeyFigure label={t('prices.items')} value={rows.length} />
          <KeyFigure label={t('prices.missingLabel')} value={missing} tone={missing ? 'danger' : 'default'} />
          <KeyFigure
            wide
            text
            tone={!effectiveFrom || missing ? 'warning' : 'success'}
            label={t('prices.readiness')}
            value={!effectiveFrom ? t('prices.needDate') : missing ? t('prices.missingBlocks', { count: missing }) : t('prices.ready')}
          />
        </KeyFigures>
      </div>
      <Section title={t('prices.versionInfo')}>
        <div className="grid gap-x-10 gap-y-4 lg:grid-cols-2">
          <div className="grid content-start gap-4">
            <TextInput
              label={t('prices.version')}
              isRequired={editable}
              isReadOnly={!editable}
              value={code}
              maxLength={20}
              onChange={value => {
                setCode(value)
                setServer(null)
              }}
              error={codeError}
              forceError
            />
            {editable ? (
              <DateInput
                label={t('prices.effectiveFrom')}
                value={effectiveFrom}
                min={today}
                onChange={value => {
                  setEffectiveFrom(value)
                  setServer(null)
                }}
                isInvalid={!!dateError}
                errorMessage={dateError ?? undefined}
              />
            ) : (
              <TextInput label={t('prices.effectiveFrom')} value={formatDate(data.effectiveFrom)} onChange={() => undefined} isReadOnly />
            )}
          </div>
          <DetailRows>
            <DetailRow label={t('prices.createdBy')}>
              {data.createdBy}
              <span className="block tabular-nums text-muted-foreground">
                <DateTime value={data.createdAt} />
              </span>
            </DetailRow>
            <DetailRow label={t('prices.published')}>
              {data.publishedAt ? (
                <>
                  {data.publishedBy}
                  <span className="block tabular-nums text-muted-foreground">
                    <DateTime value={data.publishedAt} />
                  </span>
                </>
              ) : null}
            </DetailRow>
          </DetailRows>
        </div>
        {server && !server.field && (
          <div className="mt-4">
            <Alert status="danger">
              <Alert.Indicator />
              <Alert.Content>
                <Alert.Description>{server.message}</Alert.Description>
              </Alert.Content>
            </Alert>
          </div>
        )}
      </Section>
      <FilterBar
        label={t('filters')}
        actions={
          editable && absent.length > 0 ? (
            <Button variant="outline" onPress={() => setRows(current => [...current, ...absent])}>
              <ListPlus size={15} aria-hidden="true" />
              {t('prices.addMissing', { count: absent.length })}
            </Button>
          ) : undefined
        }
      >
        <SearchField
          className="flex-1 basis-[240px]"
          label={t('prices.searchItems')}
          maxLength={100}
          value={keyword}
          onChange={event => setKeyword(event.target.value)}
        />
        <Button variant={onlyMissing ? 'primary' : 'outline'} onPress={() => setOnlyMissing(value => !value)}>
          {t('prices.onlyMissing', { count: missing })}
        </Button>
      </FilterBar>
      <DataTable columns={columns} data={shown} getRowKey={row => row.key} label={t('prices.itemsTitle')} emptyText={t('noMatches')} />
      {publishing && <PublishPriceListDialog priceList={{ ...data, missingPriceCount: missing }} onClose={() => setPublishing(false)} />}
    </>
  )
}
