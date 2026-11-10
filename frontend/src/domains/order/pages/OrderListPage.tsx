import { Button, Label, ListBox, Select } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DateInput } from '@/components/common/DateInput'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { SearchField } from '@/components/common/SearchField'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Toolbar } from '@/components/common/Toolbar'
import { hasRole } from '@/constants/permissions'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useAuth } from '@/hooks/useAuth'
import { useDebounce } from '@/hooks/useDebounce'
import { usePagination } from '@/hooks/usePagination'
import { ORDER_STATUS, type OrderStatus, type RxOrderSummaryResponse } from '@/types/order'
import { formatCurrency, formatDate } from '@/utils/format'
import { OrderStatusBadge, OrderStatusText } from '../components/OrderStatusBadge'
import { useDealerContext } from '../hooks/useOrderForm'
import { useOrders } from '../hooks/useOrders'

const ALL = 'ALL'
const KEYWORD_MAX = 100
const STATUSES = Object.values(ORDER_STATUS)

const iso = (date: Date) => `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
/** GBR-CM-24: the default view is the current month. */
function currentMonth() {
  const now = new Date()
  return { from: iso(new Date(now.getFullYear(), now.getMonth(), 1)), to: iso(new Date(now.getFullYear(), now.getMonth() + 1, 0)) }
}

/** "Blue Relax 1.60 ×2, Freeform PRO 1.67": one entry per lens product with its pair count. */
function lensSummary(names: string[]) {
  const counts = new Map<string, number>()
  for (const name of names) counts.set(name, (counts.get(name) ?? 0) + 1)
  return [...counts].map(([name, count]) => count > 1 ? `${name} ×${count}` : name).join(', ')
}

/**
 * Order list (UC-DE-04), shared by Dealer Head Office / Branch, Sales, CS, Director and Admin; the data scope comes from
 * the server (GBR-CM-23). Dealer accounts see the retail total only (GBR-CM-08); Head Office also filters by branch,
 * a Branch account never gets that filter. A draft (no code yet) opens back in the order form for its creator.
 */
export function OrderListPage() {
  const { t } = useTranslation('orders')
  const errorMessage = useApiErrorMessage()
  const navigate = useNavigate()
  const { user } = useAuth()
  const dealer = hasRole(user?.roles, 'DEALER')
  const headOffice = dealer && user?.branchId == null
  const context = useDealerContext(headOffice)
  const branches = context.data?.branches ?? []

  const month = currentMonth()
  const [keyword, setKeyword] = useState('')
  const [status, setStatus] = useState<OrderStatus | typeof ALL>(ALL)
  const [branchId, setBranchId] = useState<string>(ALL)
  const [from, setFrom] = useState(month.from)
  const [to, setTo] = useState(month.to)
  const search = useDebounce(keyword.trim())
  const { page, size, setPage, reset } = usePagination()
  const rangeError = from && to && from > to ? t('list.rangeError') : null
  const changed = !!keyword || status !== ALL || branchId !== ALL || from !== month.from || to !== month.to

  const { data, isLoading, isFetching, error, errorUpdatedAt } = useOrders({
    keyword: search || undefined,
    statusCodes: status === ALL ? undefined : status,
    branchId: branchId === ALL ? undefined : Number(branchId),
    fromDate: rangeError ? undefined : from || undefined,
    toDate: rangeError ? undefined : to || undefined,
    page, size, sort: 'createdAt,desc',
  })

  const clear = () => { setKeyword(''); setStatus(ALL); setBranchId(ALL); setFrom(month.from); setTo(month.to); reset() }
  const openDraft = (row: RxOrderSummaryResponse) => navigate(`${ROUTES.ORDER_CREATE}?draft=${row.id}`)

  const columns: DataTableColumn<RxOrderSummaryResponse>[] = [
    {
      key: 'orderCode', header: t('columns.code'), wrap: true,
      cell: row => row.orderCode ? <span className="font-medium tabular-nums">{row.orderCode}</span>
        : <span className="text-muted-foreground">{t('list.draftCode')}</span>,
    },
    { key: 'createdAt', header: t('columns.orderDate'), cell: row => <span className="tabular-nums">{formatDate(row.createdAt)}</span> },
    ...(!dealer ? [{ key: 'dealer', header: t('columns.dealer'), wrap: true, cell: (row: RxOrderSummaryResponse) => <div className="grid">
      <span>{row.dealerName}</span>{row.branchName && <span className="text-xs text-muted-foreground">{row.branchName}</span>}</div> }] : []),
    ...(headOffice ? [{ key: 'branch', header: t('columns.branch'), cell: (row: RxOrderSummaryResponse) => row.branchName ?? t('list.headOffice') }] : []),
    { key: 'customer', header: t('columns.customer'), wrap: true, cell: row => row.customerName ?? '—' },
    { key: 'lens', header: t('columns.lens'), wrap: true, cell: row => row.lensNames.length ? lensSummary(row.lensNames) : '—' },
    {
      key: 'total', header: t(dealer ? 'columns.retailTotal' : 'columns.total'), className: 'text-right',
      cell: row => <span className="tabular-nums">{formatCurrency(dealer ? row.retailTotal : row.total)}</span>,
    },
    {
      key: 'status', header: t('columns.status'), wrap: true, cell: row => <div className="flex flex-wrap items-center gap-1">
        <OrderStatusBadge status={row.status} />
        {(row.holdCredit || row.holdDiscount) && <StatusBadge tone="warning">{t('list.onHold')}</StatusBadge>}
      </div>,
    },
    ...(!dealer ? [{ key: 'sales', header: t('columns.sales'), cell: (row: RxOrderSummaryResponse) => row.salesName ?? '—' }] : []),
    {
      key: 'actions', header: '', cell: row => row.status === ORDER_STATUS.DRAFT && dealer
        ? <Button size="sm" variant="outline" onPress={() => openDraft(row)}>{t('list.continueDraft')}</Button> : null,
    },
  ]

  return <>
    <PageHeader title={t('title')} description={t(dealer ? 'descriptionDealer' : 'description')}
      actions={dealer ? <Button variant="primary" onPress={() => navigate(ROUTES.ORDER_CREATE)}>{t('list.create')}</Button> : undefined} />

    <Toolbar className="mb-2 items-end">
      <SearchField className="flex-1 basis-[240px]" label={t('search')} maxLength={KEYWORD_MAX} value={keyword}
        onChange={event => { setKeyword(event.target.value); reset() }} />
      <Select className="w-full sm:w-52" aria-label={t('list.statusFilter')} value={status}
        onChange={value => { setStatus((value ?? ALL) as OrderStatus | typeof ALL); reset() }}>
        <Label className="sr-only">{t('list.statusFilter')}</Label>
        <Select.Trigger className="min-h-10"><Select.Value /><Select.Indicator /></Select.Trigger>
        <Select.Popover><ListBox aria-label={t('list.statusFilter')}>
          {[ALL, ...STATUSES].map(code => {
            const label = code === ALL ? t('list.allStatuses') : t(`status.${code}`)
            return <ListBox.Item key={code} id={code} textValue={label}>
              <Label>{code === ALL ? label : <OrderStatusText status={code as OrderStatus} />}</Label><ListBox.ItemIndicator />
            </ListBox.Item>
          })}
        </ListBox></Select.Popover>
      </Select>
      {headOffice && branches.length > 0 && <Select className="w-full sm:w-48" aria-label={t('list.branchFilter')} value={branchId}
        onChange={value => { setBranchId(String(value ?? ALL)); reset() }}>
        <Label className="sr-only">{t('list.branchFilter')}</Label>
        <Select.Trigger className="min-h-10"><Select.Value /><Select.Indicator /></Select.Trigger>
        <Select.Popover><ListBox aria-label={t('list.branchFilter')}>
          {[{ id: ALL, label: t('list.allBranches') }, ...branches.map(branch => ({ id: String(branch.id), label: branch.nameBranch }))].map(option =>
            <ListBox.Item key={option.id} id={option.id} textValue={option.label}><Label>{option.label}</Label><ListBox.ItemIndicator /></ListBox.Item>)}
        </ListBox></Select.Popover>
      </Select>}
      <DateInput compactLabel label={t('list.from')} value={from} onChange={value => { setFrom(value); reset() }} />
      <DateInput compactLabel label={t('list.to')} value={to} isInvalid={!!rangeError} onChange={value => { setTo(value); reset() }} />
      {changed && <Button variant="ghost" className="min-h-10" onPress={clear}>{t('list.clear')}</Button>}
    </Toolbar>
    {rangeError && <p role="alert" className="mb-2 text-sm text-destructive">{rangeError}</p>}
    <div className="mb-4" />

    {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
    <DataTable columns={columns} data={data?.content} getRowKey={row => row.id} isLoading={isLoading || isFetching}
      emptyText={t(changed ? 'list.noMatches' : 'empty')} />
    {data && <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />}
  </>
}
