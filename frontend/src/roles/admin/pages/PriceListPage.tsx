import { Alert, Button } from '@heroui/react'
import { Plus } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate } from 'react-router'
import { AppModal } from '@/components/common/AppModal'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DateInput } from '@/components/common/DateInput'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { FilterSelect } from '@/components/common/FilterSelect'
import { SelectField, TextInput } from '@/components/common/FormFields'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { RowActions } from '@/components/common/RowActions'
import { SearchField } from '@/components/common/SearchField'
import { FilterBar } from '@/components/common/Toolbar'
import { factoryToday } from '@/constants/dateRules'
import { ROUTES } from '@/constants/routes'
import { apiErrorField, useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useAllOption } from '@/hooks/useAllOption'
import { useDebounce } from '@/hooks/useDebounce'
import { notify } from '@/services/feedbackStore'
import type { PriceListResponse, PriceListStatus } from '@/types/catalog'
import { formatDate } from '@/utils/format'
import { PriceListStatusBadge } from '@/domains/catalog/components/CatalogBadges'
import { VERSION_CODE_PATTERN, PRICE_LIST_STATUS_TONE } from '@/domains/catalog/constants/catalogPolicy'
import { usePriceLists, useSavePriceList } from '@/domains/catalog/hooks/useCatalogAdmin'
import { PublishPriceListDialog } from '../components/PublishPriceListDialog'
import { DateTime } from '@/components/common/DateTime'

const ALL = 'ALL'
const STATUSES: PriceListStatus[] = ['DRAFT', 'PUBLISHED', 'ARCHIVED']

/**
 * Price Lists (UC-SA-07): versions with effective date, status and applicability. Drafts are edited on the detail screen
 * and published with UC-SA-08; published versions are read-only and submitted orders keep their price snapshots.
 */
export function PriceListPage() {
  const { t } = useTranslation('admin')
  const allOf = useAllOption()
  const errorMessage = useApiErrorMessage()
  const navigate = useNavigate()
  const [keyword, setKeyword] = useState('')
  const [status, setStatus] = useState<PriceListStatus | typeof ALL>(ALL)
  const [page, setPage] = useState(0)
  const [creating, setCreating] = useState(false)
  const [publishing, setPublishing] = useState<PriceListResponse | null>(null)
  const search = useDebounce(keyword.trim())
  const { data, isLoading, isFetching, error, errorUpdatedAt } = usePriceLists({
    keyword: search || undefined,
    status: status === ALL ? undefined : status,
    page,
    size: 20,
  })
  const open = (row: PriceListResponse) => navigate(generatePath(ROUTES.PRICE_LIST_DETAIL, { priceListId: String(row.id) }))
  const reset = (apply: () => void) => {
    apply()
    setPage(0)
  }

  const columns: DataTableColumn<PriceListResponse>[] = [
    {
      key: 'version',
      header: t('prices.version'),
      cell: row => <span className="font-semibold tabular-nums text-foreground">{row.versionCode}</span>,
    },
    {
      key: 'effective',
      header: t('prices.effectiveFrom'),
      cell: row => <span className="tabular-nums">{formatDate(row.effectiveFrom)}</span>,
    },
    {
      key: 'items',
      header: t('prices.items'),
      className: 'text-right',
      cell: row => (
        <div className="grid tabular-nums">
          <span>{row.itemCount}</span>
          {row.missingPriceCount > 0 && <small className="text-danger">{t('prices.missing', { count: row.missingPriceCount })}</small>}
        </div>
      ),
    },
    {
      key: 'status',
      header: t('columns.status'),
      cell: row => <PriceListStatusBadge status={row.status} applicability={row.applicability} />,
    },
    {
      key: 'published',
      header: t('prices.published'),
      cell: row =>
        row.publishedAt ? (
          <div className="grid">
            <span>{row.publishedBy}</span>
            <small className="tabular-nums">
              <DateTime value={row.publishedAt} />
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
        <RowActions
          menuLabel={t('prices.moreActions', { code: row.versionCode })}
          menu={row.status === 'DRAFT' ? [{ id: 'publish', label: t('prices.publish'), onAction: () => setPublishing(row) }] : []}
        />
      ),
    },
  ]

  return (
    <>
      <PageHeader
        title={t('prices.title')}
        description={t('prices.description')}
        actions={
          <Button variant="primary" onPress={() => setCreating(true)}>
            <Plus size={15} aria-hidden="true" />
            {t('prices.create')}
          </Button>
        }
      />
      {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
      <FilterBar label={t('filters')}>
        <SearchField
          className="flex-1 basis-[240px]"
          label={t('prices.search')}
          maxLength={20}
          value={keyword}
          onChange={event => reset(() => setKeyword(event.target.value))}
        />
        <FilterSelect
          label={t('columns.status')}
          value={status}
          onChange={value => reset(() => setStatus(value as PriceListStatus | typeof ALL))}
          options={[
            { id: ALL, label: allOf(t('columns.status')) },
            ...STATUSES.map(id => ({ id, label: t(`priceListStatus.${id}`), tone: PRICE_LIST_STATUS_TONE[id] })),
          ]}
        />
        {(keyword || status !== ALL) && (
          <Button
            variant="ghost"
            onPress={() =>
              reset(() => {
                setKeyword('')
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
        label={t('prices.title')}
        emptyText={t('noMatches')}
        onRowClick={open}
      />
      {data && <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />}
      {creating && (
        <CreatePriceListDialog
          sources={data?.content ?? []}
          onClose={() => setCreating(false)}
          onCreated={id => navigate(generatePath(ROUTES.PRICE_LIST_DETAIL, { priceListId: String(id) }))}
        />
      )}
      {publishing && <PublishPriceListDialog priceList={publishing} onClose={() => setPublishing(null)} />}
    </>
  )
}

/** UC-SA-07 flow 6.1: identifier, intended effective date (may stay empty in a draft) and optionally the prices of a version. */
function CreatePriceListDialog({
  sources,
  onClose,
  onCreated,
}: {
  sources: PriceListResponse[]
  onClose: () => void
  onCreated: (id: number) => void
}) {
  const { t } = useTranslation('admin')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const save = useSavePriceList()
  const [code, setCode] = useState('')
  const [effectiveFrom, setEffectiveFrom] = useState('')
  const [copyFromId, setCopyFromId] = useState(sources.find(row => row.applicability === 'CURRENT')?.id.toString() ?? '')
  const [showErrors, setShowErrors] = useState(false)
  const [server, setServer] = useState<{ field?: string; message: string } | null>(null)
  const today = factoryToday()
  const errors = {
    code: !code.trim()
      ? tc('validation.required', { field: t('prices.version') })
      : !VERSION_CODE_PATTERN.test(code.trim())
        ? t('prices.codeRule')
        : server?.field === 'versionCode'
          ? server.message
          : null,
    effectiveFrom:
      effectiveFrom && effectiveFrom < today ? t('prices.pastDate') : server?.field === 'effectiveFrom' ? server.message : null,
  }
  const submit = () => {
    setShowErrors(true)
    if (Object.values(errors).some(Boolean)) return
    save.mutate(
      {
        body: {
          versionCode: code.trim(),
          effectiveFrom: effectiveFrom || null,
          copyFromId: copyFromId ? Number(copyFromId) : null,
          items: [],
        },
      },
      {
        onSuccess: result => {
          notify('success', t('saved'))
          onCreated(result.id)
        },
        onError: error => setServer({ field: apiErrorField(error), message: errorMessage(error) }),
      },
    )
  }
  return (
    <AppModal
      open
      form
      dirty={!!code || !!effectiveFrom}
      busy={save.isPending}
      onClose={onClose}
      title={t('prices.create')}
      footer={
        <>
          <Button variant="outline" isDisabled={save.isPending} onPress={onClose}>
            {tc('cancel')}
          </Button>
          <Button variant="primary" isPending={save.isPending} onPress={submit}>
            {t('prices.createDraft')}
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
        <TextInput
          label={t('prices.version')}
          isRequired
          value={code}
          maxLength={20}
          placeholder="BG-2027-01"
          onChange={value => {
            setCode(value)
            setServer(null)
          }}
          error={errors.code}
          forceError={showErrors}
        />
        <DateInput
          label={t('prices.effectiveFrom')}
          value={effectiveFrom}
          min={today}
          onChange={value => {
            setEffectiveFrom(value)
            setServer(null)
          }}
          isInvalid={showErrors && !!errors.effectiveFrom}
          errorMessage={errors.effectiveFrom ?? undefined}
        />
        <SelectField
          label={t('prices.copyFrom')}
          value={copyFromId}
          placeholder={t('prices.copyNone')}
          allowClear
          clearLabel={t('clearField', { field: t('prices.copyFrom') })}
          onChange={setCopyFromId}
          options={sources.map(row => ({ id: String(row.id), label: `${row.versionCode} · ${t(`priceListStatus.${row.status}`)}` }))}
        />
      </div>
    </AppModal>
  )
}
