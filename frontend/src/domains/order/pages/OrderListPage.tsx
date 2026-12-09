import { Alert, Button, Label, ListBox, Select } from '@heroui/react'
import { ClipboardCheck, Download, Factory, FilePen, PackageCheck, Printer, Timer } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate, useSearchParams } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DateInput } from '@/components/common/DateInput'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { SearchField } from '@/components/common/SearchField'
import { StatStrip, StatTile } from '@/components/common/StatStrip'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Toolbar } from '@/components/common/Toolbar'
import { EDITABLE_RETURNED_STATUS } from '@/constants/orderRules'
import { hasRole, isDealerAccount } from '@/constants/permissions'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { notify } from '@/services/feedbackStore'
import { useAuth } from '@/hooks/useAuth'
import { useDebounce } from '@/hooks/useDebounce'
import { usePagination } from '@/hooks/usePagination'
import { ORDER_STATUS, type OrderStatus, type RxOrderSummaryResponse } from '@/types/order'
import { formatCurrency, formatDate, formatDateTime } from '@/utils/format'
import { readSessionDraft, sessionDraftKey } from '@/utils/sessionDraft'
import { OrderStatusBadge, OrderStatusText } from '../components/OrderStatusBadge'
import { useDealerContext } from '../hooks/useOrderForm'
import { useExportOrders, useOrders } from '../hooks/useOrders'

/** CS work queue tiles (UC-CS-09): counts of the orders waiting for each next step; a tile filters the list. */
const CS_TILES = [
  { status: 'PENDING', icon: ClipboardCheck }, { status: 'WAITING_BLANK', icon: Timer }, { status: 'IN_PROCESS', icon: Factory }, { status: 'READY_TO_DELIVERY', icon: PackageCheck },
] as const
function CsTile({ status, icon, selected, onPress }: { status: OrderStatus; icon: typeof Timer; selected: boolean; onPress: () => void }) {
  const { t } = useTranslation('orders')
  const { data } = useOrders({ statusCodes: status, page: 0, size: 1 })
  return <StatTile label={t(`status.${status}`)} value={data?.totalElements} icon={icon} hint={t(`cs.tiles.${status}`)} selected={selected} onPress={onPress} />
}

const ALL = 'ALL'
const KEYWORD_MAX = 100
// User 19/11: drafts are kept in the browser session, not in the database; the list never shows (older) server drafts.
const STATUSES = Object.values(ORDER_STATUS).filter(code => code !== ORDER_STATUS.DRAFT)
const LISTED_STATUSES = STATUSES.join(',')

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

function isPaymentDueSoon(row: RxOrderSummaryResponse): boolean {
  if (!row.deliveredDate) return false
  const delivered = Date.parse(row.deliveredDate.slice(0, 10))
  if (Number.isNaN(delivered)) return false
  const due = row.dueDate ? Date.parse(row.dueDate.slice(0, 10)) : delivered + 30 * 86_400_000
  const now = Date.parse(new Date().toISOString().slice(0, 10))
  const diffDays = Math.round((due - now) / 86_400_000)
  return diffDays >= 0 && diffDays <= 5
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
  const dealer = isDealerAccount(user?.roles)
  const headOffice = dealer && user?.branchId == null
  // Sales opens the order detail too (UC-DE-02); "View orders" of a dealer passes ?dealerId= (UC-DE-04 flow 1.1).
  const opensDetail = dealer || hasRole(user?.roles, 'SALES')
  // CS opens the order detail read-only (UC-DE-13: fields edited after a return); no create / edit action.
  const cs = hasRole(user?.roles, 'CS')
  const viewsDetail = opensDetail || cs
  // UC-CS-13: CS and Sales print order forms and export the filtered list.
  const printable = cs || hasRole(user?.roles, 'SALES')
  const [selected, setSelected] = useState<number[]>([])
  const [changeOnly, setChangeOnly] = useState(false)
  const exportOrders = useExportOrders()
  const [params, setParams] = useSearchParams()
  const dealerFilter = Number(params.get('dealerId')) || undefined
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
  const changed = !!keyword || status !== ALL || branchId !== ALL || from !== month.from || to !== month.to || changeOnly

  const filter = {
    keyword: search || undefined,
    statusCodes: status === ALL ? LISTED_STATUSES : status,
    branchId: branchId === ALL ? undefined : Number(branchId),
    dealerId: dealerFilter,
    fromDate: rangeError ? undefined : from || undefined,
    toDate: rangeError ? undefined : to || undefined,
    recallPending: changeOnly || undefined,
    // BE 2175770: the order date is submitted_at (created_at was dropped).
    sort: 'submittedAt,desc',
  }
  const { data, isLoading, isFetching, error, errorUpdatedAt } = useOrders({ ...filter, page, size })

  const clear = () => { setKeyword(''); setStatus(ALL); setBranchId(ALL); setFrom(month.from); setTo(month.to); setChangeOnly(false); reset() }
  const toggle = (id: number) => setSelected(current => (current.includes(id) ? current.filter(item => item !== id) : [...current, id]))
  const pageIds = (data?.content ?? []).filter(row => row.orderCode).map(row => row.id)
  const print = () => { if (!selected.length) { notify('danger', t('cs.selectToPrint')); return } navigate(`${ROUTES.ORDER_PRINT}?ids=${selected.join(',')}`) }
  // A wrong date range drops the dates from the filter: never export every order instead.
  const runExport = () => { if (rangeError) { notify('danger', rangeError); return } exportOrders.mutate(filter, { onError: failure => notify('danger', errorMessage(failure)) }) }
  const openDraft = (row: RxOrderSummaryResponse) => navigate(`${ROUTES.ORDER_CREATE}?draft=${row.id}`)

  // Ticking a row must not open it (the row action of the table).
  const stop = (event: { stopPropagation: () => void }) => event.stopPropagation()
  const columns: DataTableColumn<RxOrderSummaryResponse>[] = [
    ...(printable ? [{
      key: 'select', header: <input type="checkbox" aria-label={t('cs.selectPage')} checked={pageIds.length > 0 && pageIds.every(id => selected.includes(id))}
        onChange={event => setSelected(current => (event.target.checked ? [...new Set([...current, ...pageIds])] : current.filter(id => !pageIds.includes(id))))} />,
      cell: (row: RxOrderSummaryResponse) => row.orderCode ? <input type="checkbox" aria-label={t('cs.selectOrder', { code: row.orderCode })} checked={selected.includes(row.id)}
        onChange={() => toggle(row.id)} onClick={stop} onPointerDown={stop} onKeyDown={stop} /> : null,
    }] : []),
    {
      key: 'orderCode', header: t('columns.code'),
      // CS (demo Order List): the customer under the code keeps the queue within the page width.
      cell: row => row.orderCode ? <div className="grid"><span className={viewsDetail ? 'order-code order-code--link tabular-nums' : 'order-code tabular-nums'}>{row.orderCode}</span>
        {cs && <span className="text-xs text-muted-foreground">{row.customerName ?? '-'}</span>}</div>
        : <span className="text-muted-foreground">{t('list.draftCode')}</span>,
    },
    { key: 'submittedAt', header: t('columns.orderDate'), cell: row => <span className="tabular-nums">{formatDate(row.submittedAt, '-')}</span> },
    ...(!dealer ? [{ key: 'dealer', header: t('columns.dealer'), cell: (row: RxOrderSummaryResponse) => <div className="grid">
      <span>{row.dealerName}</span>{row.branchName && <span className="text-xs text-muted-foreground">{row.branchName}</span>}</div> }] : []),
    ...(headOffice ? [{ key: 'branch', header: t('columns.branch'), cell: (row: RxOrderSummaryResponse) => row.branchName ?? t('list.headOffice') }] : []),
    ...(!cs ? [{ key: 'customer', header: t('columns.customer'), cell: (row: RxOrderSummaryResponse) => row.customerName ?? '-' }] : []),
    { key: 'lens', header: t('columns.lens'), wrap: cs, cell: row => <div className="grid"><span>{row.lensNames?.length ? lensSummary(row.lensNames) : '-'}</span>
      {cs && <span className="text-xs text-muted-foreground">{t('cs.pairs', { count: row.itemCount ?? row.lensNames?.length ?? 0 })}</span>}</div> },
    // UC-CS-09 / GBR-CM-25: CS sees no price.
    ...(!cs ? [{
      key: 'total', header: (dealer ? t('columns.retailTotal') : t('columns.total')), className: 'text-right',
      cell: (row: RxOrderSummaryResponse) => <span className="tabular-nums">{formatCurrency(dealer ? row.retailTotal : row.total)}</span>,
    }] : []),
    {
      key: 'status', header: t('columns.status'), wrap: true, cell: row => <div className="flex flex-wrap items-center gap-1">
        <OrderStatusBadge status={row.status} />
        {(row.holdCredit || row.holdDiscount) && <StatusBadge tone="warning">{t('list.onHold')}</StatusBadge>}
        {row.recallStatus === 'PENDING' && <StatusBadge tone="warning">{t('recall.pendingLabel')}</StatusBadge>}
        {row.cannotProduce && row.status === 'RECEIVED' && <StatusBadge tone="danger">{t('cs.cannotProduce')}</StatusBadge>}
        {row.status === 'WAITING_BLANK' && row.expectedBlankDate && <span className="text-xs text-muted-foreground">{t('cs.blankEta', { date: formatDate(row.expectedBlankDate) })}</span>}
        {isPaymentDueSoon(row) && <StatusBadge tone="warning">{t('list.paymentDueSoon')}</StatusBadge>}
      </div>,
    },
    ...(cs ? [{ key: 'due', header: t('cs.dueDate'), cell: (row: RxOrderSummaryResponse) => <span className="tabular-nums">{formatDate(row.dueDate)}</span> }] : []),
    ...(!dealer && !cs ? [{ key: 'sales', header: t('columns.sales'), cell: (row: RxOrderSummaryResponse) => row.salesName ?? '-' }] : []),
    {
      key: 'actions', header: '', cell: row => !opensDetail ? null
        : row.status === ORDER_STATUS.DRAFT ? <Button size="sm" variant="outline" onPress={() => openDraft(row)}>{t('list.continueDraft')}</Button>
        // UC-DE-13: the list only holds orders of the actor's data scope (Branch: its own, Head Office: every branch, Sales: assigned dealers).
        : row.status === EDITABLE_RETURNED_STATUS ? <Button size="sm" variant="primary" onPress={() => navigate(generatePath(ROUTES.ORDER_EDIT_RETURNED, { orderId: String(row.id) }))}>{t('list.editReturned')}</Button>
        : null,
    },
  ]

  return <>
    <PageHeader title={t('title')} description={dealer ? t('descriptionDealer') : cs ? t('cs.listDescription') : t('description')}
      actions={<>
        {printable && <Button variant="outline" onPress={print}><Printer size={15} aria-hidden="true" />{t('cs.print', { count: selected.length })}</Button>}
        {printable && <Button variant="outline" isPending={exportOrders.isPending} onPress={runExport}><Download size={15} aria-hidden="true" />{t('cs.export')}</Button>}
        {opensDetail && <Button variant="primary" onPress={() => navigate(dealerFilter ? `${ROUTES.ORDER_CREATE}?dealerId=${dealerFilter}` : ROUTES.ORDER_CREATE)}>{t('list.create')}</Button>}
      </>} />
    {cs && <StatStrip label={t('cs.tilesLabel')}>
      {CS_TILES.map(tile => <CsTile key={tile.status} status={tile.status} icon={tile.icon} selected={status === tile.status}
        onPress={() => { setStatus(status === tile.status ? ALL : tile.status); setFrom(''); setTo(''); reset() }} />)}
    </StatStrip>}
    {dealerFilter && <div className="mb-4 flex flex-wrap items-center gap-3 text-sm">
      <span>{t('list.dealerFilter', { dealer: data?.content[0]?.dealerName ?? `#${dealerFilter}` })}</span>
      <Button size="sm" variant="ghost" onPress={() => { params.delete('dealerId'); setParams(params, { replace: true }); reset() }}>{t('list.clear')}</Button>
    </div>}

    {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
    {opensDetail && <SessionDraftNotice dealerId={dealerFilter} />}
    <Toolbar className="items-end">
      <SearchField className="flex-1 basis-[240px]" label={t('search')} maxLength={KEYWORD_MAX} value={keyword}
        onChange={event => { setKeyword(event.target.value); reset() }} />
      <Select className="w-full sm:w-52" aria-label={t('list.statusFilter')} value={status}
        onChange={value => { setStatus((value ?? ALL) as OrderStatus | typeof ALL); reset() }}>
        <Label className="sr-only">{t('list.statusFilter')}</Label>
        <Select.Trigger><Select.Value /><Select.Indicator /></Select.Trigger>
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
        <Select.Trigger><Select.Value /><Select.Indicator /></Select.Trigger>
        <Select.Popover><ListBox aria-label={t('list.branchFilter')}>
          {[{ id: ALL, label: t('list.allBranches') }, ...branches.map(branch => ({ id: String(branch.id), label: branch.nameBranch }))].map(option =>
            <ListBox.Item key={option.id} id={option.id} textValue={option.label}><Label>{option.label}</Label><ListBox.ItemIndicator /></ListBox.Item>)}
        </ListBox></Select.Popover>
      </Select>}
      <DateInput compactLabel label={t('list.from')} value={from} onChange={value => { setFrom(value); reset() }} />
      <DateInput compactLabel label={t('list.to')} value={to} isInvalid={!!rangeError} onChange={value => { setTo(value); reset() }} />
      {cs && <Button variant={changeOnly ? 'primary' : 'outline'} onPress={() => { setChangeOnly(value => !value); reset() }}><FilePen size={15} aria-hidden="true" />{t('cs.recallOnly')}</Button>}
      {changed && <Button variant="ghost" className="min-h-10" onPress={clear}>{t('list.clear')}</Button>}
      {rangeError && <p role="alert" className="basis-full text-sm text-destructive">{rangeError}</p>}
    </Toolbar>

    {/* Dealer / Branch: the whole row opens the order (a draft opens in the form). Other roles have no order detail screen yet. */}
    <DataTable columns={columns} data={data?.content} getRowKey={row => row.id} isLoading={isLoading || isFetching}
      onRowClick={viewsDetail ? row => row.status === ORDER_STATUS.DRAFT && opensDetail ? openDraft(row) : navigate(generatePath(ROUTES.ORDER_DETAIL, { orderId: String(row.id) })) : undefined}
      emptyText={changed ? t('list.noMatches') : t('empty')} />
    {data && <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />}
  </>
}

/** A draft kept in this tab's session (user 19/11): where to continue it; nothing when there is none. */
function SessionDraftNotice({ dealerId }: { dealerId?: number }) {
  const { t } = useTranslation('orders'); const navigate = useNavigate(); const { user } = useAuth()
  const draft = user ? readSessionDraft<unknown>(sessionDraftKey.order(user.id, dealerId)) : null
  if (!draft) return null
  return <div className="mb-4"><Alert status="accent"><Alert.Indicator /><Alert.Content>
    <Alert.Description>{t('list.sessionDraft', { at: formatDateTime(draft.savedAt) })}</Alert.Description></Alert.Content>
    <Button size="sm" variant="outline" onPress={() => navigate(dealerId ? `${ROUTES.ORDER_CREATE}?dealerId=${dealerId}` : ROUTES.ORDER_CREATE)}>{t('list.continueDraft')}</Button>
  </Alert></div>
}
