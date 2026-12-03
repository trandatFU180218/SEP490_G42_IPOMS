import { Tabs } from '@heroui/react'
import { ClipboardList, Wallet } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate, useParams } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DetailGroup, DetailGroups, DetailRow } from '@/components/common/DetailGroups'
import { EmptyState } from '@/components/common/EmptyState'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { Section } from '@/components/common/Section'
import { StatStrip, StatTile } from '@/components/common/StatStrip'
import { StatusBadge } from '@/components/common/StatusBadge'
import { ROUTES } from '@/constants/routes'
import { useBranch, useBranchOrderSummary } from '@/domains/dealer/hooks/useDealerAccount'
import { OrderStatusBadge } from '@/domains/order/components/OrderStatusBadge'
import { useOrders } from '@/domains/order/hooks/useOrders'
import type { RxOrderSummaryResponse } from '@/types/order'
import { formatCurrency, formatDate } from '@/utils/format'

type Tab = 'info' | 'summary' | 'orders'

/**
 * Branch detail (UC-DE-07), Head Office only: tabs Branch information (default), Order summary and Order list
 * (GBR-DE-07). Drafts are not counted. No paid amount: payments are not allocated to orders (GBR-CM-25, file 00 §6).
 */
export function BranchDetailPage() {
  const { t } = useTranslation('dealer')
  const branchId = Number(useParams().branchId)
  const branch = useBranch(branchId)
  const [tab, setTab] = useState<Tab>('info')
  const back = { to: ROUTES.DEALER_BRANCHES, label: t('branches.back') }

  if (branch.isLoading) return <PageHeader title={t('loading')} back={back} />
  if (branch.error || !branch.data)
    return (
      <>
        <PageHeader title={t('branches.detailTitle')} back={back} />
        <EmptyState title={t('notFound')} />
      </>
    )
  const data = branch.data

  return (
    <>
      <PageHeader
        title={`${data.branchCode} · ${data.branchName}`}
        back={back}
        meta={<StatusBadge tone={data.status === 'ACTIVE' ? 'success' : 'neutral'}>{t(`branches.status.${data.status}`)}</StatusBadge>}
      />
      <Tabs selectedKey={tab} onSelectionChange={key => setTab(key as Tab)}>
        <Tabs.ListContainer className="mb-5">
          <Tabs.List aria-label={t('branches.detailTitle')}>
            {(['info', 'summary', 'orders'] as const).map(id => (
              <Tabs.Tab key={id} id={id}>
                {t(`branches.tabs.${id}`)}
                <Tabs.Indicator />
              </Tabs.Tab>
            ))}
          </Tabs.List>
        </Tabs.ListContainer>
        <Tabs.Panel id="info" className="p-0">
          <Section title={t('branches.tabs.info')}>
            <DetailGroups columns={2}>
              <DetailGroup title={t('branches.groups.branch')}>
                <DetailRow label={t('branches.columns.code')} numeric>
                  {data.branchCode}
                </DetailRow>
                <DetailRow label={t('branches.columns.name')}>{data.branchName}</DetailRow>
                <DetailRow label={t('branches.login')}>{data.loginUsername}</DetailRow>
              </DetailGroup>
              <DetailGroup title={t('branches.groups.delivery')}>
                <DetailRow label={t('branches.columns.receiver')}>{data.receiverName}</DetailRow>
                <DetailRow label={t('branches.columns.phone')} numeric>
                  {data.phone}
                </DetailRow>
                <DetailRow label={t('branches.columns.email')}>{data.email}</DetailRow>
                <DetailRow label={t('branches.columns.address')}>{data.deliveryAddress}</DetailRow>
              </DetailGroup>
            </DetailGroups>
          </Section>
        </Tabs.Panel>
        <Tabs.Panel id="summary" className="p-0">
          <BranchSummary branchId={branchId} enabled={tab === 'summary'} />
        </Tabs.Panel>
        <Tabs.Panel id="orders" className="p-0">
          <BranchOrders branchId={branchId} />
        </Tabs.Panel>
      </Tabs>
    </>
  )
}

/** Order summary tab: total, retail total, then the count per status (all 0 when the branch has no order). */
function BranchSummary({ branchId, enabled }: { branchId: number; enabled: boolean }) {
  const { t } = useTranslation('dealer')
  const { t: tOrders } = useTranslation('orders')
  const summary = useBranchOrderSummary(branchId, enabled)
  const data = summary.data
  return (
    <>
      <StatStrip label={t('branches.tabs.summary')}>
        <StatTile label={t('branches.summary.total')} value={data?.totalOrders} icon={ClipboardList} />
        <StatTile label={t('branches.summary.retailTotal')} value={data ? formatCurrency(data.retailTotal) : undefined} icon={Wallet} />
      </StatStrip>
      <Section title={t('branches.summary.byStatus')} description={t('branches.summary.note')}>
        {data && data.byStatus.length ? (
          <ul className="status-count-list">
            {data.byStatus.map(row => (
              <li key={row.status}>
                <OrderStatusBadge status={row.status} />
                <strong className="tabular-nums">{row.count}</strong>
              </li>
            ))}
          </ul>
        ) : (
          <p className="text-muted-foreground">{summary.isLoading ? t('loading') : tOrders('empty')}</p>
        )}
      </Section>
    </>
  )
}

/** Order list tab: orders of the branch, newest first, 20 per page; a row opens the order (drafts open the form). */
function BranchOrders({ branchId }: { branchId: number }) {
  const { t } = useTranslation('orders')
  const navigate = useNavigate()
  const [page, setPage] = useState(0)
  const { data, isLoading, isFetching } = useOrders({ branchId, page, size: 20 })
  const columns: DataTableColumn<RxOrderSummaryResponse>[] = [
    {
      key: 'code',
      header: t('columns.code'),
      cell: row =>
        row.orderCode ? (
          <span className="order-code order-code--link tabular-nums">{row.orderCode}</span>
        ) : (
          <span className="text-muted-foreground">{t('list.draftCode')}</span>
        ),
    },
    // BE 2175770: the order date is submittedAt.
    { key: 'date', header: t('columns.orderDate'), cell: row => <span className="tabular-nums">{formatDate(row.submittedAt, '-')}</span> },
    { key: 'customer', header: t('columns.customer'), cell: row => row.customerName ?? '-' },
    {
      key: 'total',
      header: t('columns.retailTotal'),
      className: 'text-right',
      cell: row => <span className="tabular-nums">{formatCurrency(row.retailTotal)}</span>,
    },
    { key: 'status', header: t('columns.status'), cell: row => <OrderStatusBadge status={row.status} /> },
  ]
  return (
    <>
      <DataTable
        columns={columns}
        data={data?.content}
        getRowKey={row => row.id}
        isLoading={isLoading || isFetching}
        emptyText={t('empty')}
        onRowClick={row =>
          navigate(
            row.status === 'DRAFT'
              ? `${ROUTES.ORDER_CREATE}?draft=${row.id}`
              : generatePath(ROUTES.ORDER_DETAIL, { orderId: String(row.id) }),
          )
        }
      />
      {data && <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />}
    </>
  )
}
