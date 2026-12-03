import { Alert, Button } from '@heroui/react'
import { CircleAlert, Landmark, Scale, Wallet } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { generatePath, useLocation, useNavigate, useParams } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { EmptyState } from '@/components/common/EmptyState'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { StatStrip, StatTile } from '@/components/common/StatStrip'
import { StatusBadge } from '@/components/common/StatusBadge'
import { ROUTES } from '@/constants/routes'
import type { DebtBreakdown } from '@/types/dealer'
import type { PaymentRequestResponse } from '@/types/finance'
import { formatCurrency, formatDate } from '@/utils/format'
import { CreditStatusBadge } from '@/domains/dealer/components/DealerBadges'
import { canRequestFor } from '@/domains/dealer/constants/dealerPolicy'
import { useCreditStatus, useDealer } from '@/domains/dealer/hooks/useDealerAccount'
import { PaymentStatusBadge } from '@/domains/finance/components/FinanceStatusBadges'
import { PAYMENT_PENDING_STATUSES } from '@/domains/finance/constants/paymentPolicy'
import { usePaymentRequests } from '@/domains/finance/hooks/usePaymentRequests'

/**
 * Dealer debt detail (UC-SL-06): how the current debt of an assigned dealer is made up in the current period
 * (GBR-SL-26): balance at the last cut-off imported by the Accountant + orders shipped after it − payments confirmed after
 * it. Also credit limit, available credit, remaining overdue > 3 months and credit status (GBR-SL-27); pending payment
 * requests are listed apart and never deducted. MSG-SL-43 while the debt warning is on. Orders open the order detail,
 * payments the payment request detail; "Create payment request" opens UC-SL-07 for this dealer.
 * PENDING(minhpd): debt per order (file 00 §6). Minimal changes so the page builds: orders are the delivered orders still owing
 * (delivery date, due date, remaining), payments show the amount allocated FIFO; the cut-off formula is replaced by
 * "remaining of delivered orders − prepayment". Layout and texts to redo (overdue days, allocation per order).
 * PENDING: "View history" (debt history of earlier periods) has no use case in Report 3 CR-07, so no button.
 */
export function DebtDetailPage() {
  const { t } = useTranslation('dealer')
  const navigate = useNavigate()
  const dealerId = Number(useParams().dealerId)
  const from = (useLocation().state as { from?: string } | null)?.from
  const back = { to: from ?? ROUTES.DEBTS, label: t('debt.back') }
  const dealer = useDealer(dealerId)
  const credit = useCreditStatus(dealerId)
  const requests = usePaymentRequests({ dealerId, page: 0, size: 100 }, dealerId > 0)

  if (dealer.isLoading || credit.isLoading) return <PageHeader title={t('loading')} back={back} />
  if (dealer.error || credit.error || !dealer.data || !credit.data)
    return (
      <>
        <PageHeader title={t('debt.detailTitle')} back={back} />
        <EmptyState title={t('notFound')} />
      </>
    )
  const info = dealer.data,
    data = credit.data,
    breakdown = data.breakdown
  const pending = requests.data?.content.filter(row => PAYMENT_PENDING_STATUSES.includes(row.status))
  const openRequest = (id: number) =>
    navigate(generatePath(ROUTES.PAYMENT_REQUEST_DETAIL, { requestId: String(id) }), {
      state: { from: generatePath(ROUTES.DEBT_DETAIL, { dealerId: String(dealerId) }) },
    })

  const orderColumns: DataTableColumn<DebtBreakdown['orders'][number]>[] = [
    {
      key: 'code',
      header: t('debt.orders.code'),
      cell: row => <span className="order-code order-code--link tabular-nums">{row.orderCode}</span>,
    },
    { key: 'branch', header: t('debt.orders.branch'), cell: row => row.branchName ?? t('debt.headOffice') },
    { key: 'date', header: t('debt.orders.shipped'), cell: row => <span className="tabular-nums">{formatDate(row.deliveredDate)}</span> },
    // dueSoon is computed by the server (CreditStatusResponse, system parameter DUE_SOON_PAYMENT_DAYS); the page only shows it.
    {
      key: 'due',
      header: t('debt.orders.due'),
      cell: row => (
        <div className="flex items-center gap-1.5">
          <span className={`tabular-nums ${row.overdueDays > 0 ? 'font-semibold text-danger' : ''}`}>{formatDate(row.dueDate)}</span>
          {row.dueSoon && <StatusBadge tone="warning">{t('debt.dueSoon')}</StatusBadge>}
        </div>
      ),
    },
    {
      key: 'total',
      header: t('debt.orders.total'),
      className: 'text-right',
      cell: row => <span className="tabular-nums">{formatCurrency(row.total)}</span>,
    },
    {
      key: 'remaining',
      header: t('debt.orders.remaining'),
      className: 'text-right',
      cell: row => <span className="tabular-nums font-semibold text-foreground">{formatCurrency(row.remaining)}</span>,
    },
  ]
  const paymentColumns: DataTableColumn<DebtBreakdown['payments'][number]>[] = [
    {
      key: 'code',
      header: t('debt.payments.code'),
      cell: row => <span className="order-code order-code--link tabular-nums">{row.requestCode}</span>,
    },
    { key: 'date', header: t('debt.payments.received'), cell: row => <span className="tabular-nums">{formatDate(row.receivedDate)}</span> },
    {
      key: 'amount',
      header: t('debt.payments.amount'),
      className: 'text-right',
      cell: row => <span className="tabular-nums font-semibold text-foreground">{formatCurrency(row.amount)}</span>,
    },
  ]
  const pendingColumns: DataTableColumn<PaymentRequestResponse>[] = [
    {
      key: 'code',
      header: t('debt.payments.code'),
      cell: row => <span className="order-code order-code--link tabular-nums">{row.requestCode}</span>,
    },
    { key: 'date', header: t('debt.pending.created'), cell: row => <span className="tabular-nums">{formatDate(row.createdAt)}</span> },
    { key: 'status', header: t('debt.pending.status'), cell: row => <PaymentStatusBadge status={row.status} /> },
    {
      key: 'amount',
      header: t('debt.payments.amount'),
      className: 'text-right',
      cell: row => <span className="tabular-nums font-semibold text-foreground">{formatCurrency(row.amount)}</span>,
    },
  ]

  return (
    <>
      <PageHeader
        title={t('debt.detailTitleName', { name: info.dealerName })}
        back={back}
        meta={<CreditStatusBadge status={data.status} />}
        actions={
          canRequestFor(info.status) ? (
            <Button variant="primary" onPress={() => navigate(`${ROUTES.PAYMENT_REQUEST_CREATE}?dealerId=${dealerId}`)}>
              {t('sales.actions.payment')}
            </Button>
          ) : undefined
        }
      />
      {data.overdueCount > 0 && (
        <div className="mb-5 grid gap-2">
          <Alert status="warning">
            <Alert.Indicator />
            <Alert.Content>
              <Alert.Description>
                {t('debt.warning', { count: data.overdueCount, amount: formatCurrency(data.overdueAmount) })}
              </Alert.Description>
            </Alert.Content>
          </Alert>
        </div>
      )}
      <StatStrip label={t('debt.summary')}>
        <StatTile label={t('credit.debt')} value={formatCurrency(data.currentDebt)} icon={Wallet} />
        <StatTile label={t('credit.limit')} value={formatCurrency(data.creditLimit)} icon={Landmark} />
        <StatTile
          label={t('credit.available')}
          value={formatCurrency(data.availableCredit)}
          icon={Scale}
          hint={data.availableCredit < 0 ? t('credit.negative') : undefined}
        />
        <StatTile
          label={t('credit.overdue')}
          value={formatCurrency(data.overdueAmount)}
          icon={CircleAlert}
          hint={t('credit.overdueOrders', { count: data.overdueCount })}
        />
      </StatStrip>
      {breakdown && (
        <Section title={t('debt.makeUp')} description={t('debt.makeUpNote')}>
          <dl className="debt-formula">
            <div>
              <dt>{t('debt.shipped')}</dt>
              <dd>{formatCurrency(breakdown.orders.reduce((sum, row) => sum + row.remaining, 0))}</dd>
            </div>
            <div>
              <dt>{t('debt.confirmed')}</dt>
              <dd>− {formatCurrency(breakdown.prepayment)}</dd>
            </div>
            <div className="debt-formula__total">
              <dt>{t('credit.debt')}</dt>
              <dd>{formatCurrency(data.currentDebt)}</dd>
            </div>
            <div className="debt-formula__aside">
              <dt>{t('debt.pendingTotal')}</dt>
              <dd>{formatCurrency(breakdown.pendingPayments)}</dd>
            </div>
          </dl>
        </Section>
      )}
      <Section title={t('debt.orders.title')} flush>
        <DataTable
          columns={orderColumns}
          data={breakdown?.orders}
          getRowKey={row => row.orderId}
          emptyText={t('debt.orders.none')}
          label={t('debt.orders.title')}
          onRowClick={row => navigate(generatePath(ROUTES.ORDER_DETAIL, { orderId: String(row.orderId) }))}
        />
      </Section>
      <Section title={t('debt.payments.title')} flush>
        <DataTable
          columns={paymentColumns}
          data={breakdown?.payments}
          getRowKey={row => row.requestId}
          emptyText={t('debt.payments.none')}
          label={t('debt.payments.title')}
          onRowClick={row => openRequest(row.requestId)}
        />
      </Section>
      <Section title={t('debt.pending.title')} description={t('debt.pending.note')} flush>
        <DataTable
          columns={pendingColumns}
          data={pending}
          getRowKey={row => row.id}
          isLoading={requests.isLoading}
          emptyText={t('debt.pending.none')}
          label={t('debt.pending.title')}
          onRowClick={row => openRequest(row.id)}
        />
      </Section>
    </>
  )
}
