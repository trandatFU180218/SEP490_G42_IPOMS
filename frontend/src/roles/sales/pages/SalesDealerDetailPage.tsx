import { Alert, Button, Tabs } from '@heroui/react'
import { Plus } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, generatePath, useNavigate, useParams } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DetailGroup, DetailGroups, DetailRow } from '@/components/common/DetailGroups'
import { EmptyState } from '@/components/common/EmptyState'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { StatusBadge } from '@/components/common/StatusBadge'
import { ROUTES } from '@/constants/routes'
import type { BranchResponse, CreditStatus } from '@/types/dealer'
import { formatCurrency, formatPercent } from '@/utils/format'
import { CreditStatusBadge, DealerStatusBadge } from '@/domains/dealer/components/DealerBadges'
import { canAddBranch, canRequestFor } from '@/domains/dealer/constants/dealerPolicy'
import { useBranches, useDealer } from '@/domains/dealer/hooks/useDealerAccount'
import { IssueTemporaryPasswordDialog, type TemporaryPasswordTarget } from '@/domains/dealer/components/IssueTemporaryPasswordDialog'
import { CreateBranchDialog } from '../components/CreateBranchDialog'
import { DealerRequestsTab } from '../components/DealerRequestsTab'
import { DateTime } from '@/components/common/DateTime'

type Tab = 'info' | 'branches' | 'requests'

/**
 * Dealer detail (UC-SL-02) of a dealer assigned to the Sales, three tabs: Dealer information (default), Branches, Requests
 * (credit and discount requests, newest first, GBR-SL-33). Actions by status (step 5.1): payment, credit limit and discount
 * requests only for an Active dealer; "Create branch" for Active or Pending Approval (GBR-SL-05). A dealer that is no
 * longer assigned answers 404 (MSG-CM-24).
 */
export function SalesDealerDetailPage() {
  const { t } = useTranslation('dealer')
  const navigate = useNavigate()
  const dealerId = Number(useParams().dealerId)
  const dealer = useDealer(dealerId)
  // "Created by": GET /dealers/{id} has none, the Sales-only sales-detail has it (be-missing mục 36).
  const [tab, setTab] = useState<Tab>('info')
  const [branchOpen, setBranchOpen] = useState(false)
  const [credentialsFor, setCredentialsFor] = useState<TemporaryPasswordTarget | null>(null)
  const back = { to: ROUTES.DEALERS, label: t('sales.back') }

  if (dealer.isLoading) return <PageHeader title={t('loading')} back={back} />
  if (dealer.error || !dealer.data)
    return (
      <>
        <PageHeader title={t('sales.detailTitle')} back={back} />
        <EmptyState title={t('notFound')} />
      </>
    )
  const data = dealer.data
  const active = canRequestFor(data.status)
  const to = (route: string) => generatePath(route, { dealerId: String(data.id) })
  const openBranch = () => {
    setTab('branches')
    setBranchOpen(true)
  }

  return (
    <>
      <PageHeader
        title={data.dealerName}
        back={back}
        meta={
          <>
            <DealerStatusBadge status={data.status} />
            <CreditStatusBadge status={data.creditStatus} />
          </>
        }
        actions={
          active ? (
            <>
              <Button variant="outline" onPress={() => navigate(to(ROUTES.SALES_CREDIT_LIMIT_REQUEST))}>
                {t('sales.actions.creditLimit')}
              </Button>
              <Button variant="outline" onPress={() => navigate(to(ROUTES.SALES_DISCOUNT_REQUEST))}>
                {t('sales.actions.discount')}
              </Button>
              <Button variant="primary" onPress={() => navigate(`${ROUTES.PAYMENT_REQUEST_CREATE}?dealerId=${data.id}`)}>
                {t('sales.actions.payment')}
              </Button>
            </>
          ) : undefined
        }
      />
      {data.status === 'PENDING_APPROVAL' && (
        <div className="mb-5">
          <Alert status="warning">
            <Alert.Indicator />
            <Alert.Content>
              <Alert.Description>{t('sales.pendingNote')}</Alert.Description>
            </Alert.Content>
          </Alert>
        </div>
      )}
      <Tabs selectedKey={tab} onSelectionChange={key => setTab(key as Tab)}>
        <Tabs.ListContainer className="mb-5">
          <Tabs.List aria-label={t('sales.detailTitle')}>
            {(['info', 'branches', 'requests'] as const).map(id => (
              <Tabs.Tab key={id} id={id}>
                {t(`sales.tabs.${id}`)}
                <Tabs.Indicator />
              </Tabs.Tab>
            ))}
          </Tabs.List>
        </Tabs.ListContainer>
        <Tabs.Panel id="info" className="p-0">
          {/* User 19/11 redesign: grouped label / value rows on the left, credit card with the shortcuts on the right. */}
          <div className="rx-layout detail-layout">
            <Section title={t('sales.tabs.info')}>
              <DetailGroups columns={2}>
                <DetailGroup title={t('sales.groups.identity')}>
                  <DetailRow label={t('sales.fields.code')}>
                    <span className="font-semibold tabular-nums">{data.dealerCode}</span>
                    <span className="ml-2">
                      <StatusBadge tone={data.codeStatus === 'VERIFIED' ? 'success' : 'neutral'}>
                        {data.codeStatus === 'VERIFIED' ? t('sales.verified') : t('sales.provisional')}
                      </StatusBadge>
                    </span>
                  </DetailRow>
                  <DetailRow label={t('sales.fields.name')}>{data.dealerName}</DetailRow>
                  <DetailRow label={t('sales.fields.taxCode')} numeric>
                    {data.taxCode}
                  </DetailRow>
                </DetailGroup>
                <DetailGroup title={t('sales.groups.contact')}>
                  <DetailRow label={t('sales.fields.contact')}>{data.contactPerson}</DetailRow>
                  <DetailRow label={t('sales.fields.phone')} numeric>
                    {data.phone}
                  </DetailRow>
                  <DetailRow label={t('sales.fields.email')}>{data.email}</DetailRow>
                  <DetailRow label={t('sales.fields.address')}>{data.address}</DetailRow>
                </DetailGroup>
                <DetailGroup title={t('sales.groups.policy')}>
                  <DetailRow label={t('sales.fields.discount')}>
                    <span className="tabular-nums">{formatPercent(data.discountPercent, 0)}</span>
                    {data.discountNote && <span className="block text-muted-foreground">{data.discountNote}</span>}
                  </DetailRow>
                  <DetailRow label={t('sales.fields.sales')}>{data.salesName}</DetailRow>
                </DetailGroup>
                <DetailGroup title={t('sales.groups.account')}>
                  <DetailRow label={t('sales.fields.login')}>
                    {data.loginLocked ? t('sales.loginLocked') : t('sales.loginEnabled')}
                    {active && (
                      <span className="detail-row__actions">
                        <Button
                          size="sm"
                          variant="outline"
                          onPress={() => setCredentialsFor({ kind: 'dealer', id: data.id, code: data.dealerCode, login: data.email ?? '' })}
                        >
                          {t('credentials.reissue')}
                        </Button>
                      </span>
                    )}
                  </DetailRow>
                  <DetailRow label={t('sales.fields.createdBy')}>{data.createdBy}</DetailRow>
                  <DetailRow label={t('sales.fields.createdAt')} numeric>
                    <DateTime value={data.createdAt} />
                  </DetailRow>
                </DetailGroup>
              </DetailGroups>
            </Section>
            <aside className="rx-summary order-summary" aria-label={t('credit.title')}>
              <Section title={t('credit.title')} actions={<CreditStatusBadge status={data.creditStatus} />}>
                <CreditUsage limit={data.creditLimit} debt={data.currentDebt} available={data.availableCredit} status={data.creditStatus} />
                <nav className="detail-jump" aria-label={t('sales.groups.shortcuts')}>
                  <span className="rx-summary__label">{t('sales.groups.shortcuts')}</span>
                  <ul>
                    <li>
                      <Link to={`${ROUTES.ORDERS}?dealerId=${data.id}`}>{t('sales.actions.orders')}</Link>
                    </li>
                    <li>
                      <Link to={to(ROUTES.DEBT_DETAIL)}>{t('sales.actions.debt')}</Link>
                    </li>
                    <li>
                      <Link to={`${ROUTES.PAYMENT_REQUESTS}?dealerId=${data.id}`}>{t('sales.actions.payments')}</Link>
                    </li>
                  </ul>
                </nav>
              </Section>
            </aside>
          </div>
        </Tabs.Panel>
        <Tabs.Panel id="branches" className="p-0">
          <DealerBranches
            dealerId={data.id}
            canAdd={canAddBranch(data.status)}
            onAdd={openBranch}
            onCredentials={
              active
                ? branch =>
                    setCredentialsFor({
                      kind: 'branch',
                      id: branch.id,
                      code: branch.branchCode,
                      login: branch.loginUsername ?? branch.email ?? '',
                    })
                : undefined
            }
          />
        </Tabs.Panel>
        <Tabs.Panel id="requests" className="p-0">
          <DealerRequestsTab dealerId={data.id} />
        </Tabs.Panel>
      </Tabs>
      {branchOpen && <CreateBranchDialog dealer={data} onClose={() => setBranchOpen(false)} />}
      {credentialsFor && <IssueTemporaryPasswordDialog target={credentialsFor} onClose={() => setCredentialsFor(null)} />}
    </>
  )
}

/** Branches tab: code, name, delivery address, receiver, phone, email, status (step 4.1); new temporary password per branch (UC-SL-04). */
function DealerBranches({
  dealerId,
  canAdd,
  onAdd,
  onCredentials,
}: {
  dealerId: number
  canAdd: boolean
  onAdd: () => void
  onCredentials?: (branch: BranchResponse) => void
}) {
  const { t } = useTranslation('dealer')
  const { data, isLoading } = useBranches({ dealerId, page: 0, size: 100 })
  const columns: DataTableColumn<BranchResponse>[] = [
    { key: 'code', header: t('branches.columns.code'), cell: row => <span className="order-code tabular-nums">{row.branchCode}</span> },
    { key: 'name', header: t('branches.columns.name'), cell: row => row.branchName },
    { key: 'address', header: t('branches.columns.address'), wrap: true, cell: row => row.deliveryAddress },
    { key: 'receiver', header: t('branches.columns.receiver'), cell: row => row.receiverName ?? '-' },
    { key: 'phone', header: t('branches.columns.phone'), cell: row => <span className="tabular-nums">{row.phone ?? '-'}</span> },
    { key: 'email', header: t('branches.columns.email'), cell: row => row.email ?? '-' },
    {
      key: 'status',
      header: t('branches.columns.status'),
      cell: row => <StatusBadge tone={row.status === 'ACTIVE' ? 'success' : 'neutral'}>{t(`branches.status.${row.status}`)}</StatusBadge>,
    },
    ...(onCredentials
      ? [
          {
            key: 'actions',
            header: t('branches.columns.actions'),
            cell: (row: BranchResponse) =>
              row.status === 'ACTIVE' ? (
                <Button size="sm" variant="outline" onPress={() => onCredentials(row)}>
                  {t('credentials.reissue')}
                </Button>
              ) : null,
          },
        ]
      : []),
  ]
  return (
    <Section
      title={t('sales.tabs.branches')}
      description={t('sales.branchNote')}
      flush
      actions={
        canAdd ? (
          <Button size="sm" variant="outline" onPress={onAdd}>
            <Plus size={14} aria-hidden="true" />
            {t('sales.actions.branch')}
          </Button>
        ) : undefined
      }
    >
      <DataTable
        columns={columns}
        data={data?.content}
        getRowKey={row => row.id}
        isLoading={isLoading}
        emptyText={t('branches.noBranch')}
        label={t('sales.tabs.branches')}
      />
    </Section>
  )
}

/**
 * Credit of the dealer (UC-SL-02): remaining credit in large, a bar of the credit used (debt and open orders) against the limit. The bar
 * colour follows the credit status the server computed (NEAR_LIMIT / OVER_LIMIT), never a threshold of the screen.
 */
function CreditUsage({ limit, debt, available, status }: { limit: number; debt: number; available: number; status: CreditStatus }) {
  const { t } = useTranslation('dealer')
  // Used = limit − remaining: the remaining credit already deducts the open (not yet delivered) orders (file 00 §6).
  const used = limit > 0 ? Math.round(((limit - available) / limit) * 100) : 0
  const tone = status === 'OVER_LIMIT' ? 'danger' : status === 'NEAR_LIMIT' ? 'warning' : 'normal'
  return (
    <div className="credit-usage">
      <div className="credit-usage__head">
        <span>{t('credit.available')}</span>
        <strong className="tabular-nums" data-negative={available < 0 || undefined}>
          {formatCurrency(available)}
        </strong>
      </div>
      <div
        className="credit-usage__bar"
        role="meter"
        aria-label={t('sales.groups.used', { pct: used })}
        aria-valuemin={0}
        aria-valuemax={100}
        aria-valuenow={Math.min(used, 100)}
        data-tone={tone}
      >
        <span style={{ width: `${Math.min(used, 100)}%` }} />
      </div>
      <span className="credit-usage__caption">{t('sales.groups.used', { pct: used })}</span>
      <dl className="rx-summary__rows">
        <div>
          <dt>{t('credit.limit')}</dt>
          <dd>{formatCurrency(limit)}</dd>
        </div>
        <div>
          <dt>{t('credit.debt')}</dt>
          <dd>{formatCurrency(debt)}</dd>
        </div>
      </dl>
    </div>
  )
}
