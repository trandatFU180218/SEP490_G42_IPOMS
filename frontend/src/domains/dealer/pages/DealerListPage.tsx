import { Button, Checkbox } from '@heroui/react'
import { CircleCheck, Gauge, TriangleAlert } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { FilterSelect } from '@/components/common/FilterSelect'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { SearchField } from '@/components/common/SearchField'
import { StatStrip, StatTile } from '@/components/common/StatStrip'
import { StatusBadge } from '@/components/common/StatusBadge'
import { FilterBar } from '@/components/common/Toolbar'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useSearchForm } from '@/hooks/useSearchForm'
import type { CreditStatus, DealerAccountStatus, DealerCodeStatus, DealerFilter, DealerSummaryResponse } from '@/types/dealer'
import { formatCurrency } from '@/utils/format'
import { CreditStatusBadge, DealerStatusBadge } from '../components/DealerBadges'
import { CREDIT_STATUSES, DEALER_KEYWORD_MAX, DEALER_STATUSES, CREDIT_STATUS_TONE, DEALER_STATUS_TONE, canVerifyDealerCode } from '../constants/dealerPolicy'
import { useDealers } from '../hooks/useDealerAccount'

const ALL = 'ALL'
const CODE_STATUSES: readonly DealerCodeStatus[] = ['VERIFIED', 'TO_VERIFY']
const CREDIT_ICON = { NORMAL: CircleCheck, NEAR_LIMIT: Gauge, OVER_LIMIT: TriangleAlert } as const
const CREDIT_TONE = { NORMAL: 'success', NEAR_LIMIT: 'warning', OVER_LIMIT: 'danger' } as const

/**
 * View Dealer List (AC-01 bản 15), Accountant and Director: every dealer (GBR-AC-01). Default Active, by code ascending,
 * 20 per page. Columns: code (tag "Code to verify" for a provisional TMP code, GBR-AC-14), name, Sales in charge, credit
 * limit, current debt, open orders, credit used, available, credit status, status, overdue orders + amount (file 00 §6,
 * GBR-AC-03); a dealer with an overdue order is highlighted. "Only overdue" filters independently of credit status. Tiles count the dealers by credit
 * status and filter on click. Keyword: code, name or tax code (≤ 100); filters Sales, credit status, code status, status.
 * `manage` (Accountant): the "Code to verify" tag opens Verify Dealer Code of that dealer (AC-01 step 7.1; not for a Rejected
 * dealer); the row itself
 * always opens the detail. Director: the tag is shown, not clickable.
 * PENDING: Tier filter (tier may be dropped, file 00 §6).
 */
export function DealerListPage({ manage = false }: { manage?: boolean }) {
  const { t } = useTranslation('dealer'); const { t: tc } = useTranslation(); const errorMessage = useApiErrorMessage(); const navigate = useNavigate()
  // Filters apply on Search, from page 1 (AC-01 step 4–5); a credit-status tile applies at once.
  const form = useSearchForm({ keyword: '', status: 'ACTIVE' as DealerAccountStatus | typeof ALL, creditStatus: ALL as CreditStatus | typeof ALL,
    overdueOnly: false, codeStatus: ALL as DealerCodeStatus | typeof ALL, sales: ALL }, { key: 'dealerCode', direction: 'asc' })
  const { draft, applied, page, setPage } = form
  const base: DealerFilter = {
    keyword: applied.keyword.trim() || undefined, status: applied.status === ALL ? undefined : applied.status,
    codeStatus: applied.codeStatus === ALL ? undefined : applied.codeStatus, salesEmployeeId: applied.sales === ALL ? undefined : Number(applied.sales),
    overdueOnly: applied.overdueOnly || undefined, sort: form.sortParam,
  }
  const { data, isLoading, isFetching, error, errorUpdatedAt } = useDealers({ ...base, creditStatus: applied.creditStatus === ALL ? undefined : applied.creditStatus, page, size: 20 })
  // One count per credit status with the other filters (tiles above the list).
  const counts = {
    NORMAL: useDealers({ ...base, creditStatus: 'NORMAL', page: 0, size: 1 }).data?.totalElements,
    NEAR_LIMIT: useDealers({ ...base, creditStatus: 'NEAR_LIMIT', page: 0, size: 1 }).data?.totalElements,
    OVER_LIMIT: useDealers({ ...base, creditStatus: 'OVER_LIMIT', page: 0, size: 1 }).data?.totalElements,
  }
  // Sales in charge options: from every dealer (no Sales list endpoint for these roles yet).
  const all = useDealers({ sort: 'dealerCode', page: 0, size: 200 })
  const salesOptions = [...new Map((all.data?.content ?? []).filter(row => row.salesEmployeeId != null)
    .map(row => [String(row.salesEmployeeId), row.salesName ?? '-'])).entries()].map(([id, label]) => ({ id, label }))

  // The tag must not trigger the row action (open the detail).
  const stop = (event: { stopPropagation: () => void }) => event.stopPropagation()
  const openVerify = (dealerId: number) => navigate(generatePath(ROUTES.DEALER_VERIFY, { dealerId: String(dealerId) }))
  const columns: DataTableColumn<DealerSummaryResponse>[] = [
    { key: 'code', header: t('staff.columns.code'), sortKey: 'dealerCode', wrap: true, cell: row => <div className="grid gap-1"><span className="font-semibold tabular-nums text-foreground">{row.dealerCode}</span>
      {row.codeStatus === 'TO_VERIFY' && <span>{manage && canVerifyDealerCode(row)
        ? <button type="button" className="cursor-pointer" aria-label={t('staff.verifyCodeOf', { code: row.dealerCode })} onClick={event => { stop(event); openVerify(row.id) }}
          onPointerDown={stop} onKeyDown={event => { stop(event); if (event.key === 'Enter' || event.key === ' ') { event.preventDefault(); openVerify(row.id) } }}>
          <StatusBadge tone="warning">{t('staff.codeToVerify')}</StatusBadge></button>
        : <StatusBadge tone="warning">{t('staff.codeToVerify')}</StatusBadge>}</span>}</div> },
    { key: 'name', header: t('staff.columns.name'), sortKey: 'name', cell: row => <span className="font-semibold text-link">{row.dealerName}</span> },
    { key: 'sales', header: t('staff.columns.sales'), sortKey: 'salesName', cell: row => row.salesName ?? '-' },
    { key: 'limit', header: t('credit.limit'), sortKey: 'creditLimit', className: 'text-right', cell: row => <span className="tabular-nums">{formatCurrency(row.creditLimit)}</span> },
    { key: 'debt', header: t('credit.debt'), sortKey: 'currentDebt', className: 'text-right', cell: row => <span className="tabular-nums">{formatCurrency(row.currentDebt)}</span> },
    { key: 'open', header: t('staff.openOrdersLabel'), sortKey: 'openOrders', className: 'text-right', cell: row => <span className="tabular-nums">{formatCurrency(row.openOrders)}</span> },
    { key: 'used', header: t('staff.creditUsed'), sortKey: 'creditUsed', className: 'text-right', cell: row => <span className="tabular-nums">{formatCurrency(row.creditUsed)}</span> },
    { key: 'available', header: t('credit.available'), sortKey: 'availableCredit', className: 'text-right', cell: row => <span className={`tabular-nums ${row.availableCredit < 0 ? 'font-semibold text-danger' : ''}`}>{formatCurrency(row.availableCredit)}</span> },
    { key: 'credit', header: t('staff.columns.credit'), sortKey: 'creditStatus', cell: row => <CreditStatusBadge status={row.creditStatus} /> },
    { key: 'status', header: t('staff.columns.status'), sortKey: 'status', cell: row => <DealerStatusBadge status={row.status} /> },
    { key: 'overdue', header: t('staff.columns.overdue'), sortKey: 'overdueAmount', className: 'text-right', cell: row => row.overdueCount > 0
      ? <div className="grid"><span className="font-semibold tabular-nums text-danger">{t('credit.overdueOrders', { count: row.overdueCount })}</span><small className="tabular-nums">{formatCurrency(row.overdueAmount)}</small></div> : '-' },
  ]

  return <>
    <PageHeader title={t('staff.title')} description={t('staff.description')} />
    {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
    <StatStrip label={t('staff.summary')}>
      {CREDIT_STATUSES.map(item => <StatTile key={item} label={t(`credit.status.${item}`)} icon={CREDIT_ICON[item]} tone={item === 'NORMAL' ? 'neutral' : CREDIT_TONE[item]}
        value={counts[item]} selected={applied.creditStatus === item} onPress={() => form.applyNow({ creditStatus: applied.creditStatus === item ? ALL : item })} />)}
    </StatStrip>
    <FilterBar label={t('staff.filters')}>
      <SearchField className="flex-1 basis-[240px]" label={t('staff.search')} maxLength={DEALER_KEYWORD_MAX} value={draft.keyword}
        onChange={event => form.set('keyword', event.target.value)} onKeyDown={event => { if (event.key === 'Enter') form.search() }} />
      <FilterSelect label={t('staff.columns.sales')} value={draft.sales} className="sm:w-52" onChange={value => form.set('sales', value)}
        options={[{ id: ALL, label: t('staff.allSales') }, ...salesOptions]} />
      <FilterSelect label={t('staff.columns.credit')} value={draft.creditStatus} onChange={value => form.set('creditStatus', value as CreditStatus | typeof ALL)}
        options={[{ id: ALL, label: t('sales.allCredit') }, ...CREDIT_STATUSES.map(id => ({ id, label: t(`credit.status.${id}`), tone: CREDIT_STATUS_TONE[id] }))]} />
      <FilterSelect label={t('staff.codeStatus')} value={draft.codeStatus} onChange={value => form.set('codeStatus', value as DealerCodeStatus | typeof ALL)}
        options={[{ id: ALL, label: t('staff.allCodes') }, ...CODE_STATUSES.map(id => ({ id, label: (id === 'VERIFIED' ? t('sales.verified') : t('staff.codeToVerify')), tone: id === 'VERIFIED' ? 'success' as const : 'warning' as const }))]} />
      <FilterSelect label={t('staff.columns.status')} value={draft.status} onChange={value => form.set('status', value as DealerAccountStatus | typeof ALL)}
        options={[{ id: ALL, label: t('sales.allStatuses') }, ...DEALER_STATUSES.map(id => ({ id, label: t(`accountStatus.${id}`), tone: DEALER_STATUS_TONE[id] }))]} />
      <Checkbox className="self-end pb-2" isSelected={draft.overdueOnly} onChange={selected => form.set('overdueOnly', selected)}>
        <Checkbox.Content><Checkbox.Control><Checkbox.Indicator /></Checkbox.Control><span className="text-sm">{t('staff.onlyOverdue')}</span></Checkbox.Content>
      </Checkbox>
      <Button variant="primary" onPress={form.search}>{tc('search')}</Button>
      {form.changed && <Button variant="ghost" onPress={form.clear}>{t('clear')}</Button>}
    </FilterBar>
    <DataTable columns={columns} data={data?.content} getRowKey={row => row.id} isLoading={isLoading || isFetching} label={t('staff.title')} sort={form.sort} onSortChange={form.setSort}
      emptyText={t('noMatches')} getRowTone={row => row.overdueCount > 0 ? 'danger' : undefined} onRowClick={row => navigate(generatePath(ROUTES.DEALER_DETAIL, { dealerId: String(row.id) }))} />
    {data && <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />}
  </>
}
