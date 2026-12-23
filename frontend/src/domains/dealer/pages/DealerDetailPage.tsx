import { Alert, Button, Tabs } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, Link, useNavigate, useParams } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DetailGroup, DetailGroups, DetailRow } from '@/components/common/DetailGroups'
import { KeyFigure, KeyFigures, ShareBar } from '@/components/common/DetailLayout'
import { EmptyState } from '@/components/common/EmptyState'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { StatusBadge } from '@/components/common/StatusBadge'
import { ROUTES } from '@/constants/routes'
import type { BranchResponse, DealerDetailResponse, DealerHistoryEntry, DebtOrderRow, DebtPaymentRow, OpenOrderRow, SalesAssignment } from '@/types/dealer'
import { formatCurrency, formatDate, formatPercent } from '@/utils/format'
import { ReassignSalesDialog, UpdateCreditTermsDialog } from '../components/DealerActionDialogs'
import { CreditStatusBadge, DealerStatusBadge } from '../components/DealerBadges'
import { canVerifyDealerCode } from '../constants/dealerPolicy'
import { useBranches, useCreditStatus, useDealer } from '../hooks/useDealerAccount'
import { DateTime } from '@/components/common/DateTime'

const TABS = ['general', 'credit', 'sales', 'branches', 'history'] as const
type Tab = (typeof TABS)[number]

/**
 * View Dealer Detail (AC-02 bản 15), Accountant and Director. Credit summary on top (limit, current debt, available, credit
 * status, % of the limit used); tabs General, Credit (term, open orders, delivered orders still owing with due date and
 * overdue days, payment allocations, pending payments apart), Sales in charge (history), Branches, History.
 * `manage` (Accountant): Update Credit Terms (AC-03, Active only), Change Sales in Charge (AC-04, Active / Pending Approval),
 * payment requests of the dealer, Verify Code while the code is provisional (step 3.3, opens AC-14 on this dealer).
 * Director: read-only (step 2.2).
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
        {/* AC-02 step 3.3: provisional code → Verify Dealer Code of this dealer (AC-14); not for a Rejected dealer. */}
        {manage && canVerifyDealerCode(data) && <Button variant="outline" onPress={() => navigate(generatePath(ROUTES.DEALER_VERIFY, { dealerId: String(data.id) }))}>{t('staff.actions.verifyCode')}</Button>}
        {manage && <Button variant="outline" onPress={() => navigate(`${ROUTES.PAYMENT_REQUESTS}?dealerId=${data.id}`)}>{t('staff.actions.payments')}</Button>}
        <Button variant="outline" onPress={() => navigate(`${ROUTES.CREDIT_REQUESTS}?dealerId=${data.id}`)}>{t('staff.actions.creditRequests')}</Button>
      </>} />
    {data.overdueCount > 0 && <div className="mb-5"><Alert status="danger"><Alert.Indicator /><Alert.Content>
      <Alert.Description>{t('staff.overdueNote', { count: data.overdueCount, amount: formatCurrency(data.overdueAmount) })}</Alert.Description></Alert.Content></Alert></div>}
    {/* User 19/11 redesign (bento): remaining credit with the share used, then the limit and the debt. The bar colour follows the
        server's credit status. */}
    <div className="mb-5"><KeyFigures label={t('staff.creditSummary')}>
      <KeyFigure wide tone={data.availableCredit < 0 ? 'danger' : 'accent'} label={t('credit.available')} value={formatCurrency(Math.max(0, data.availableCredit))}
        hint={data.availableCredit < 0 ? t('credit.overLimitBy', { amount: formatCurrency(-data.availableCredit) })
          : `${t('staff.used')}: ${used === null ? '-' : formatPercent(used, 1)}`}>
        <ShareBar percent={used ?? 0} label={t('staff.used')} tone={data.creditStatus === 'OVER_LIMIT' ? 'danger' : data.creditStatus === 'NEAR_LIMIT' ? 'warning' : 'default'} />
      </KeyFigure>
      <KeyFigure label={t('credit.limit')} value={formatCurrency(data.creditLimit)} />
      <KeyFigure label={t('credit.debt')} value={formatCurrency(data.currentDebt)} hint={t('staff.openOrders', { amount: formatCurrency(data.openOrders) })} />
    </KeyFigures></div>
    <Tabs selectedKey={tab} onSelectionChange={key => setTab(key as Tab)}>
      <Tabs.ListContainer className="mb-5">
        <Tabs.List aria-label={t('staff.detailTitle')}>
          {TABS.map(id => <Tabs.Tab key={id} id={id}>{t(`staff.tabs.${id}`)}<Tabs.Indicator /></Tabs.Tab>)}
        </Tabs.List>
      </Tabs.ListContainer>
      <Tabs.Panel id="general" className="p-0"><GeneralTab data={data} /></Tabs.Panel>
      <Tabs.Panel id="credit" className="p-0">
        {data.debtNote && <p className="mb-4 whitespace-pre-line text-sm">
          <strong>{t('actions.debtNote')}</strong>{' '}{data.debtNote}
        </p>}
        <CreditTab data={data} />
      </Tabs.Panel>
      <Tabs.Panel id="sales" className="p-0"><SalesTab rows={data.salesAssignments} /></Tabs.Panel>
      <Tabs.Panel id="branches" className="p-0"><BranchesTab dealerId={data.id} /></Tabs.Panel>
      <Tabs.Panel id="history" className="p-0"><HistoryTab rows={data.history} /></Tabs.Panel>
    </Tabs>
    {/* UC-AC-03 step 8: after saving, back on the dealer detail with the Credit tab open. */}
    {dialog === 'terms' && <UpdateCreditTermsDialog dealer={data} onClose={() => setDialog(null)} onDone={() => { setDialog(null); setTab('credit') }} />}
    {/* UC-AC-04: after saving, back on the dealer detail with the Sales in charge tab open, whichever tab opened the form. */}
    {dialog === 'sales' && <ReassignSalesDialog dealer={data} openOrders={credit.data?.breakdown?.openOrders?.length ?? null} onClose={() => setDialog(null)}
      onDone={() => { setDialog(null); setTab('sales') }} />}
  </>
}

function GeneralTab({ data }: { data: DealerDetailResponse }) {
  const { t } = useTranslation('dealer')
  return <Section title={t('staff.tabs.general')}>
    <DetailGroups columns={2}>
      <DetailGroup title={t('sales.groups.identity')}>
        <DetailRow label={t('sales.fields.code')}><span className="font-semibold tabular-nums">{data.dealerCode}</span>
          <span className="ml-2"><StatusBadge tone={data.codeStatus === 'VERIFIED' ? 'success' : 'warning'}>{data.codeStatus === 'VERIFIED' ? t('sales.verified') : t('staff.codeToVerify')}</StatusBadge></span></DetailRow>
        <DetailRow label={t('sales.fields.name')}>{data.dealerName}</DetailRow>
        <DetailRow label={t('sales.fields.taxCode')} numeric>{data.taxCode}</DetailRow>
        {/* UC-AC-14 step 8: who / when; "-" for codes verified before the columns existed. */}
        {data.codeStatus === 'VERIFIED' && <DetailRow label={t('verify.verifiedBy')}>{data.verifiedBy ?? '-'}
          <span className="block text-muted-foreground"><DateTime value={data.verifiedAt} /></span></DetailRow>}
      </DetailGroup>
      <DetailGroup title={t('sales.groups.contact')}>
        <DetailRow label={t('sales.fields.contact')}>{data.contactPerson}</DetailRow>
        <DetailRow label={t('sales.fields.phone')} numeric>{data.phone}</DetailRow>
        <DetailRow label={t('sales.fields.email')}>{data.email}</DetailRow>
        <DetailRow label={t('sales.fields.address')}>{data.address}</DetailRow>
      </DetailGroup>
      <DetailGroup title={t('sales.groups.policy')}>
        <DetailRow label={t('sales.fields.discount')} numeric>{formatPercent(data.discountPercent, 0)}</DetailRow>
        <DetailRow label={t('sales.fields.sales')}>{data.salesName}</DetailRow>
      </DetailGroup>
      <DetailGroup title={t('sales.groups.account')}>
        <DetailRow label={t('staff.columns.status')}><DealerStatusBadge status={data.status} /></DetailRow>
        <DetailRow label={t('sales.fields.login')}>{data.loginLocked ? t('sales.loginLocked') : t('sales.loginEnabled')}</DetailRow>
        {/* UC-AC-02: the Sales who created the dealer, also for the Accountant and the Director */}
        <DetailRow label={t('sales.fields.createdBy')}>{data.createdBy ?? '-'}</DetailRow>
        <DetailRow label={t('sales.fields.createdAt')} numeric><DateTime value={data.createdAt} /></DetailRow>
      </DetailGroup>
    </DetailGroups>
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
      ? <StatusBadge tone="danger">{t('staff.days', { count: row.overdueDays })}</StatusBadge>
      : row.dueSoon ? <StatusBadge tone="warning">{t('debt.dueSoon')}</StatusBadge> : '-' },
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
      <DetailGroups>
        <DetailGroup title={t('staff.groups.terms')}>
          <DetailRow label={t('credit.limit')} numeric>{formatCurrency(data.creditLimit)}</DetailRow>
          <DetailRow label={t('staff.paymentTerm')} numeric>{data.paymentTermDays == null ? t('staff.defaultTerm', { days: credit.data?.paymentTermDays ?? '-' }) : t('staff.days', { count: data.paymentTermDays })}</DetailRow>
        </DetailGroup>
        <DetailGroup title={t('staff.groups.usage')}>
          <DetailRow label={t('credit.debt')} numeric>{formatCurrency(data.currentDebt)}</DetailRow>
          <DetailRow label={t('staff.openOrdersLabel')} numeric>{formatCurrency(data.openOrders)}</DetailRow>
          <DetailRow label={t('staff.creditUsed')} numeric>{formatCurrency(data.creditUsed)}</DetailRow>
          <DetailRow label={t('credit.available')} numeric><span className={data.availableCredit < 0 ? 'text-danger' : undefined}>{formatCurrency(data.availableCredit)}</span></DetailRow>
        </DetailGroup>
        <DetailGroup title={t('staff.groups.payments')}>
          <DetailRow label={t('debt.confirmed')} numeric>{formatCurrency(data.prepayment)}</DetailRow>
          <DetailRow label={t('debt.pendingTotal')} numeric>{formatCurrency(data.pendingPayments)}</DetailRow>
          <DetailRow label={t('credit.overdue')} numeric>{data.overdueCount ? `${t('credit.overdueOrders', { count: data.overdueCount })} · ${formatCurrency(data.overdueAmount)}` : null}</DetailRow>
        </DetailGroup>
      </DetailGroups>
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
    { key: 'from', header: t('staff.startedAt'), cell: row => <span className="tabular-nums"><DateTime value={row.startedAt} /></span> },
    { key: 'to', header: t('staff.endedAt'), cell: row => row.endedAt ? <span className="tabular-nums"><DateTime value={row.endedAt} /></span> : <StatusBadge tone="success">{t('staff.current')}</StatusBadge> },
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
    { key: 'at', header: t('staff.at'), cell: row => <span className="tabular-nums"><DateTime value={row.at} /></span> },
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
