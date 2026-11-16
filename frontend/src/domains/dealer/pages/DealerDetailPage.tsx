import { Alert, Button, Tabs } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, Link, useNavigate, useParams } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { EmptyState } from '@/components/common/EmptyState'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { StatStrip, StatTile } from '@/components/common/StatStrip'
import { StatusBadge } from '@/components/common/StatusBadge'
import { ROUTES } from '@/constants/routes'
import type { BranchResponse, DealerDetailResponse, DealerHistoryEntry, DebtOrderRow, DebtPaymentRow, OpenOrderRow, SalesAssignment } from '@/types/dealer'
import { formatCurrency, formatDate, formatDateTime, formatPercent } from '@/utils/format'
import { ReassignSalesDialog, UpdateCreditTermsDialog } from '../components/DealerActionDialogs'
import { CreditStatusBadge, DealerStatusBadge } from '../components/DealerBadges'
import { useBranches, useCreditStatus, useDealer } from '../hooks/useDealerAccount'

const TABS = ['general', 'credit', 'sales', 'branches', 'history'] as const
type Tab = (typeof TABS)[number]

/**
 * View Dealer Detail (AC-02 bản 15), Accountant and Director. Credit summary on top (limit, current debt, available, credit
 * status, % of the limit used); tabs General, Credit (term, open orders, delivered orders still owing with due date and
 * overdue days, payment allocations, pending payments apart), Sales in charge (history), Branches, History.
 * `manage` (Accountant): Update Credit Terms (AC-03, Active only), Change Sales in Charge (AC-04, Active / Pending Approval),
 * payment requests of the dealer. Director: read-only (step 2.2). Verify Dealer Code has its own screen (AC-14).
 */
export function DealerDetailPage({ manage = false }: { manage?: boolean }) {
  const { t } = useTranslation('dealer'); const navigate = useNavigate()
  const dealerId = Number(useParams().dealerId)
  const dealer = useDealer(dealerId)
  const [tab, setTab] = useState<Tab>('general')
  const [dialog, setDialog] = useState<null | 'terms' | 'sales'>(null)
  const credit = useCreditStatus(manage ? dealerId : null)
  const back = { to: ROUTES.DEALERS, label: t('staff.back') }

  if (dealer.isLoading) return <PageHeader title={t('loading')} back={back} />
  if (dealer.error || !dealer.data) return <><PageHeader title={t('staff.detailTitle')} back={back} /><EmptyState title={t('notFound')} /></>
  const data = dealer.data
  const used = data.creditLimit > 0 ? Math.round((data.creditUsed / data.creditLimit) * 1000) / 10 : null

  return <>
    <PageHeader title={data.dealerName} back={back} meta={<><DealerStatusBadge status={data.status} /><CreditStatusBadge status={data.creditStatus} /></>}
      actions={<>
        {/* AC-02 step 2.2: Update Credit Terms for an Active dealer; Change Sales also for Pending Approval (not Rejected / Inactive). */}
        {manage && data.status === 'ACTIVE' && <Button variant="outline" onPress={() => setDialog('terms')}>{t('actions.termsTitle')}</Button>}
        {manage && (data.status === 'ACTIVE' || data.status === 'PENDING_APPROVAL') && <Button variant="outline" onPress={() => setDialog('sales')}>{t('actions.reassignTitle')}</Button>}
        {manage && <Button variant="outline" onPress={() => navigate(`${ROUTES.PAYMENT_REQUESTS}?dealerId=${data.id}`)}>{t('staff.actions.payments')}</Button>}
        <Button variant="outline" onPress={() => navigate(`${ROUTES.CREDIT_REQUESTS}?dealerId=${data.id}`)}>{t('staff.actions.creditRequests')}</Button>
      </>} />
    {data.overdueCount > 0 && <div className="mb-5"><Alert status="danger"><Alert.Indicator /><Alert.Content>
      <Alert.Description>{t('staff.overdueNote', { count: data.overdueCount, amount: formatCurrency(data.overdueAmount) })}</Alert.Description></Alert.Content></Alert></div>}
    <StatStrip label={t('staff.creditSummary')}>
      <StatTile label={t('credit.limit')} value={formatCurrency(data.creditLimit)} />
      <StatTile label={t('credit.debt')} value={formatCurrency(data.currentDebt)} hint={t('staff.openOrders', { amount: formatCurrency(data.openOrders) })} />
      <StatTile label={t('credit.available')} value={formatCurrency(data.availableCredit)} tone={data.availableCredit < 0 ? 'danger' : 'neutral'} />
      <StatTile label={t('staff.used')} value={used === null ? '-' : formatPercent(used, 1)} tone={data.creditStatus === 'NORMAL' ? 'neutral' : 'warning'}
        hint={<span className="mt-1 block h-1.5 w-full rounded-full bg-background" aria-hidden="true">
          <span className="block h-1.5 rounded-full" style={{ width: `${Math.min(100, used ?? 0)}%`, background: 'var(--brand)' }} /></span>} />
    </StatStrip>
    <Tabs selectedKey={tab} onSelectionChange={key => setTab(key as Tab)}>
      <Tabs.ListContainer className="mb-5">
        <Tabs.List aria-label={t('staff.detailTitle')}>
          {TABS.map(id => <Tabs.Tab key={id} id={id}>{t(`staff.tabs.${id}`)}<Tabs.Indicator /></Tabs.Tab>)}
        </Tabs.List>
      </Tabs.ListContainer>
      <Tabs.Panel id="general" className="p-0"><GeneralTab data={data} /></Tabs.Panel>
      <Tabs.Panel id="credit" className="p-0"><CreditTab data={data} /></Tabs.Panel>
      <Tabs.Panel id="sales" className="p-0"><SalesTab rows={data.salesAssignments} /></Tabs.Panel>
      <Tabs.Panel id="branches" className="p-0"><BranchesTab dealerId={data.id} /></Tabs.Panel>
      <Tabs.Panel id="history" className="p-0"><HistoryTab rows={data.history} /></Tabs.Panel>
    </Tabs>
    {dialog === 'terms' && <UpdateCreditTermsDialog dealer={data} onClose={() => setDialog(null)} />}
    {dialog === 'sales' && <ReassignSalesDialog dealer={data} openOrders={credit.data?.breakdown?.openOrders?.length ?? null} onClose={() => setDialog(null)} />}
  </>
}

function GeneralTab({ data }: { data: DealerDetailResponse }) {
  const { t } = useTranslation('dealer')
  return <Section title={t('staff.tabs.general')}>
    <DescriptionList columns={3}>
      <DescriptionItem label={t('sales.fields.code')}><span className="font-semibold tabular-nums text-foreground">{data.dealerCode}</span>
        <span className="ml-2"><StatusBadge tone={data.codeStatus === 'VERIFIED' ? 'success' : 'warning'}>{t(data.codeStatus === 'VERIFIED' ? 'sales.verified' : 'staff.codeToVerify')}</StatusBadge></span></DescriptionItem>
      <DescriptionItem label={t('sales.fields.name')}>{data.dealerName}</DescriptionItem>
      <DescriptionItem label={t('sales.fields.taxCode')}><span className="tabular-nums">{data.taxCode ?? '-'}</span></DescriptionItem>
      <DescriptionItem label={t('sales.fields.contact')}>{data.contactPerson ?? '-'}</DescriptionItem>
      <DescriptionItem label={t('sales.fields.phone')}><span className="tabular-nums">{data.phone ?? '-'}</span></DescriptionItem>
      <DescriptionItem label={t('sales.fields.email')}>{data.email ?? '-'}</DescriptionItem>
      <DescriptionItem label={t('sales.fields.address')} wide>{data.address}</DescriptionItem>
      <DescriptionItem label={t('sales.fields.discount')}><span className="tabular-nums">{formatPercent(data.discountPercent, 0)}</span></DescriptionItem>
      <DescriptionItem label={t('staff.columns.status')}><DealerStatusBadge status={data.status} /></DescriptionItem>
      <DescriptionItem label={t('sales.fields.login')}>{t(data.loginLocked ? 'sales.loginLocked' : 'sales.loginEnabled')}</DescriptionItem>
      <DescriptionItem label={t('sales.fields.sales')}>{data.salesName ?? '-'}</DescriptionItem>
      <DescriptionItem label={t('sales.fields.createdBy')}>{data.createdBy ?? '-'}</DescriptionItem>
      <DescriptionItem label={t('sales.fields.createdAt')}><span className="tabular-nums">{formatDateTime(data.createdAt)}</span></DescriptionItem>
    </DescriptionList>
  </Section>
}

/** Credit tab (file 00 §6): figures from GET /dealers/{id}/credit-status with the staff breakdown. */
function CreditTab({ data }: { data: DealerDetailResponse }) {
  const { t } = useTranslation('dealer')
  const credit = useCreditStatus(data.id)
  const breakdown = credit.data?.breakdown
  const orderLink = (orderId: number, code: string | null) => <Link className="order-code order-code--link tabular-nums" to={generatePath(ROUTES.ORDER_DETAIL, { orderId: String(orderId) })}>{code ?? '-'}</Link>
  const orderColumns: DataTableColumn<DebtOrderRow>[] = [
    { key: 'code', header: t('debt.orders.code'), cell: row => orderLink(row.orderId, row.orderCode) },
    { key: 'branch', header: t('debt.orders.branch'), cell: row => row.branchName ?? t('debt.headOffice') },
    { key: 'delivered', header: t('debt.orders.shipped'), cell: row => <span className="tabular-nums">{formatDate(row.deliveredDate)}</span> },
    { key: 'due', header: t('debt.orders.due'), cell: row => <span className="tabular-nums">{formatDate(row.dueDate)}</span> },
    { key: 'total', header: t('debt.orders.total'), className: 'text-right', cell: row => <span className="tabular-nums">{formatCurrency(row.total)}</span> },
    { key: 'allocated', header: t('staff.allocated'), className: 'text-right', cell: row => <span className="tabular-nums">{formatCurrency(row.allocated)}</span> },
    { key: 'remaining', header: t('debt.orders.remaining'), className: 'text-right', cell: row => <span className="tabular-nums">{formatCurrency(row.remaining)}</span> },
    { key: 'overdue', header: t('staff.overdueDays'), className: 'text-right', cell: row => row.overdueDays > 0
      ? <StatusBadge tone="danger">{t('staff.days', { count: row.overdueDays })}</StatusBadge> : '-' },
  ]
  const paymentColumns: DataTableColumn<DebtPaymentRow>[] = [
    { key: 'code', header: t('debt.payments.code'), cell: row => <span className="order-code tabular-nums">{row.requestCode}</span> },
    { key: 'received', header: t('debt.payments.received'), cell: row => <span className="tabular-nums">{formatDate(row.receivedDate)}</span> },
    { key: 'amount', header: t('debt.payments.amount'), className: 'text-right', cell: row => <span className="tabular-nums">{formatCurrency(row.amount)}</span> },
    { key: 'allocations', header: t('staff.allocations'), wrap: true, cell: row => row.allocations.length
      ? row.allocations.map(item => `${item.orderCode ?? item.rxOrderId}: ${formatCurrency(item.amount)}`).join(' · ') : '-' },
    { key: 'unallocated', header: t('staff.unallocated'), className: 'text-right', cell: row => <span className="tabular-nums">{formatCurrency(row.unallocated)}</span> },
  ]
  const openColumns: DataTableColumn<OpenOrderRow>[] = [
    { key: 'code', header: t('debt.orders.code'), cell: row => orderLink(row.orderId, row.orderCode) },
    { key: 'branch', header: t('debt.orders.branch'), cell: row => row.branchName ?? t('debt.headOffice') },
    { key: 'status', header: t('staff.orderStatus'), cell: row => t(`status.${row.status}`, { ns: 'orders', defaultValue: row.status }) },
    { key: 'total', header: t('debt.orders.total'), className: 'text-right', cell: row => <span className="tabular-nums">{formatCurrency(row.total)}</span> },
  ]
  return <div className="grid gap-4">
    <Section title={t('staff.tabs.credit')} description={t('debt.makeUpNote')}>
      <DescriptionList columns={3}>
        <DescriptionItem label={t('credit.limit')}><span className="tabular-nums">{formatCurrency(data.creditLimit)}</span></DescriptionItem>
        <DescriptionItem label={t('staff.paymentTerm')}><span className="tabular-nums">{data.paymentTermDays == null ? t('staff.defaultTerm', { days: credit.data?.paymentTermDays ?? '-' }) : t('staff.days', { count: data.paymentTermDays })}</span></DescriptionItem>
        <DescriptionItem label={t('credit.debt')}><span className="tabular-nums">{formatCurrency(data.currentDebt)}</span></DescriptionItem>
        <DescriptionItem label={t('staff.openOrdersLabel')}><span className="tabular-nums">{formatCurrency(data.openOrders)}</span></DescriptionItem>
        <DescriptionItem label={t('staff.creditUsed')}><span className="tabular-nums">{formatCurrency(data.creditUsed)}</span></DescriptionItem>
        <DescriptionItem label={t('credit.available')}><span className={`tabular-nums ${data.availableCredit < 0 ? 'text-danger' : ''}`}>{formatCurrency(data.availableCredit)}</span></DescriptionItem>
        <DescriptionItem label={t('debt.confirmed')}><span className="tabular-nums">{formatCurrency(data.prepayment)}</span></DescriptionItem>
        <DescriptionItem label={t('debt.pendingTotal')}><span className="tabular-nums">{formatCurrency(data.pendingPayments)}</span></DescriptionItem>
        <DescriptionItem label={t('credit.overdue')}><span className="tabular-nums">{data.overdueCount ? `${t('credit.overdueOrders', { count: data.overdueCount })} · ${formatCurrency(data.overdueAmount)}` : '-'}</span></DescriptionItem>
      </DescriptionList>
    </Section>
    <Section title={t('debt.orders.title')} flush>
      <DataTable columns={orderColumns} data={breakdown?.orders} getRowKey={row => row.orderId} isLoading={credit.isLoading} emptyText={t('debt.orders.none')} label={t('debt.orders.title')} />
    </Section>
    <Section title={t('staff.openOrdersTitle')} description={t('staff.openOrdersNote')} flush>
      <DataTable columns={openColumns} data={breakdown?.openOrders ?? []} getRowKey={row => row.orderId} isLoading={credit.isLoading} emptyText={t('staff.openOrdersNone')} label={t('staff.openOrdersTitle')} />
    </Section>
    <Section title={t('staff.paymentsTitle')} description={t('staff.paymentsNote')} flush>
      <DataTable columns={paymentColumns} data={breakdown?.payments} getRowKey={row => row.requestId} isLoading={credit.isLoading} emptyText={t('debt.payments.none')} label={t('staff.paymentsTitle')} />
    </Section>
  </div>
}

function SalesTab({ rows }: { rows: SalesAssignment[] }) {
  const { t } = useTranslation('dealer')
  const sorted = [...rows].sort((a, b) => b.startedAt.localeCompare(a.startedAt))
  const columns: DataTableColumn<SalesAssignment>[] = [
    { key: 'sales', header: t('staff.columns.sales'), cell: row => <span className="font-semibold">{row.salesName}</span> },
    { key: 'from', header: t('staff.startedAt'), cell: row => <span className="tabular-nums">{formatDateTime(row.startedAt)}</span> },
    { key: 'to', header: t('staff.endedAt'), cell: row => row.endedAt ? <span className="tabular-nums">{formatDateTime(row.endedAt)}</span> : <StatusBadge tone="success">{t('staff.current')}</StatusBadge> },
    { key: 'reason', header: t('staff.reason'), wrap: true, cell: row => row.reason ?? '-' },
    { key: 'by', header: t('staff.by'), cell: row => row.assignedBy ?? '-' },
  ]
  return <Section title={t('staff.tabs.sales')} flush>
    <DataTable columns={columns} data={sorted} getRowKey={row => `${row.salesEmployeeId}-${row.startedAt}`} emptyText={t('staff.noSales')} label={t('staff.tabs.sales')} />
  </Section>
}

function BranchesTab({ dealerId }: { dealerId: number }) {
  const { t } = useTranslation('dealer')
  const { data, isLoading } = useBranches({ dealerId, page: 0, size: 100 })
  const columns: DataTableColumn<BranchResponse>[] = [
    { key: 'code', header: t('branches.columns.code'), cell: row => <span className="order-code tabular-nums">{row.branchCode}</span> },
    { key: 'name', header: t('branches.columns.name'), cell: row => row.branchName },
    { key: 'address', header: t('branches.columns.address'), wrap: true, cell: row => row.deliveryAddress },
    { key: 'status', header: t('branches.columns.status'), cell: row => <StatusBadge tone={row.status === 'ACTIVE' ? 'success' : 'neutral'}>{t(`branches.status.${row.status}`)}</StatusBadge> },
  ]
  return <Section title={t('staff.tabs.branches')} flush>
    <DataTable columns={columns} data={data?.content} getRowKey={row => row.id} isLoading={isLoading} emptyText={t('branches.noBranch')} label={t('staff.tabs.branches')} />
  </Section>
}

function HistoryTab({ rows }: { rows: DealerHistoryEntry[] }) {
  const { t } = useTranslation('dealer')
  const sorted = [...rows].sort((a, b) => b.at.localeCompare(a.at))
  const columns: DataTableColumn<DealerHistoryEntry>[] = [
    { key: 'at', header: t('staff.at'), cell: row => <span className="tabular-nums">{formatDateTime(row.at)}</span> },
    { key: 'action', header: t('staff.action'), cell: row => t(`staff.historyAction.${row.action}`) },
    { key: 'change', header: t('staff.change'), wrap: true, cell: row => row.field || row.oldValue || row.newValue
      ? `${row.field ? `${row.field}: ` : ''}${row.oldValue ?? '-'} → ${row.newValue ?? '-'}` : '-' },
    { key: 'reason', header: t('staff.reason'), wrap: true, cell: row => row.reason ?? '-' },
    { key: 'by', header: t('staff.by'), cell: row => row.by },
  ]
  return <Section title={t('staff.tabs.history')} flush>
    <DataTable columns={columns} data={sorted} getRowKey={row => `${row.at}-${row.action}-${row.field ?? ''}`} emptyText={t('staff.noHistory')} label={t('staff.tabs.history')} />
  </Section>
}
