import { Alert, Button, Tabs } from '@heroui/react'
import { Plus } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate, useParams } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { EmptyState } from '@/components/common/EmptyState'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { StatusBadge } from '@/components/common/StatusBadge'
import { ROUTES } from '@/constants/routes'
import type { BranchResponse } from '@/types/dealer'
import { formatCurrency, formatDateTime, formatPercent } from '@/utils/format'
import { CreditStatusBadge, DealerStatusBadge } from '@/domains/dealer/components/DealerBadges'
import { canAddBranch, canRequestFor } from '@/domains/dealer/constants/dealerPolicy'
import { useBranches, useDealer } from '@/domains/dealer/hooks/useDealerAccount'
import { CreateBranchDialog } from '../components/CreateBranchDialog'
import { DealerRequestsTab } from '../components/DealerRequestsTab'

type Tab = 'info' | 'branches' | 'requests'

/**
 * Dealer detail (UC-SL-02) of a dealer assigned to the Sales, three tabs: Dealer information (default), Branches, Requests
 * (credit and discount requests, newest first, GBR-SL-33). Actions by status (step 5.1): payment, tier and discount
 * requests only for an Active dealer; "Create branch" for Active or Pending Approval (GBR-SL-05). A dealer that is no
 * longer assigned answers 404 (MSG-CM-24).
 */
export function DealerDetailPage() {
  const { t } = useTranslation('dealer'); const navigate = useNavigate()
  const dealerId = Number(useParams().dealerId)
  const dealer = useDealer(dealerId)
  const [tab, setTab] = useState<Tab>('info')
  const [branchOpen, setBranchOpen] = useState(false)
  const back = { to: ROUTES.DEALERS, label: t('sales.back') }

  if (dealer.isLoading) return <PageHeader title={t('loading')} back={back} />
  if (dealer.error || !dealer.data) return <><PageHeader title={t('sales.detailTitle')} back={back} /><EmptyState title={t('notFound')} /></>
  const data = dealer.data
  const active = canRequestFor(data.status)
  const to = (route: string) => generatePath(route, { dealerId: String(data.id) })
  const openBranch = () => { setTab('branches'); setBranchOpen(true) }

  return <>
    <PageHeader title={data.dealerName} back={back}
      meta={<><DealerStatusBadge status={data.status} /><CreditStatusBadge status={data.creditStatus} /></>}
      actions={active ? <>
        <Button variant="outline" onPress={() => navigate(to(ROUTES.SALES_TIER_REQUEST))}>{t('sales.actions.tier')}</Button>
        <Button variant="outline" onPress={() => navigate(to(ROUTES.SALES_DISCOUNT_REQUEST))}>{t('sales.actions.discount')}</Button>
        <Button variant="primary" onPress={() => navigate(`${ROUTES.PAYMENT_REQUEST_CREATE}?dealerId=${data.id}`)}>{t('sales.actions.payment')}</Button>
      </> : undefined} />
    {data.status === 'PENDING_APPROVAL' && <div className="mb-5"><Alert status="warning"><Alert.Indicator /><Alert.Content>
      <Alert.Description>{t('sales.pendingNote')}</Alert.Description></Alert.Content></Alert></div>}
    <Tabs selectedKey={tab} onSelectionChange={key => setTab(key as Tab)}>
      <Tabs.ListContainer className="mb-5">
        <Tabs.List aria-label={t('sales.detailTitle')}>
          {(['info', 'branches', 'requests'] as const).map(id => <Tabs.Tab key={id} id={id}>{t(`sales.tabs.${id}`)}<Tabs.Indicator /></Tabs.Tab>)}
        </Tabs.List>
      </Tabs.ListContainer>
      <Tabs.Panel id="info" className="p-0">
        <Section title={t('sales.tabs.info')} actions={<div className="flex flex-wrap gap-2">
          <Button size="sm" variant="outline" onPress={() => navigate(`${ROUTES.ORDERS}?dealerId=${data.id}`)}>{t('sales.actions.orders')}</Button>
          <Button size="sm" variant="outline" onPress={() => navigate(to(ROUTES.DEBT_DETAIL))}>{t('sales.actions.debt')}</Button>
          <Button size="sm" variant="outline" onPress={() => navigate(`${ROUTES.PAYMENT_REQUESTS}?dealerId=${data.id}`)}>{t('sales.actions.payments')}</Button>
        </div>}>
          <DescriptionList columns={3}>
            <DescriptionItem label={t('sales.fields.code')}><span className="font-semibold tabular-nums text-foreground">{data.dealerCode}</span>
              <span className="ml-2"><StatusBadge tone={data.codeStatus === 'VERIFIED' ? 'success' : 'neutral'}>{t(data.codeStatus === 'VERIFIED' ? 'sales.verified' : 'sales.provisional')}</StatusBadge></span></DescriptionItem>
            <DescriptionItem label={t('sales.fields.name')}>{data.dealerName}</DescriptionItem>
            <DescriptionItem label={t('sales.fields.taxCode')}><span className="tabular-nums">{data.taxCode}</span></DescriptionItem>
            <DescriptionItem label={t('sales.fields.contact')}>{data.contactPerson ?? '-'}</DescriptionItem>
            <DescriptionItem label={t('sales.fields.phone')}><span className="tabular-nums">{data.phone ?? '-'}</span></DescriptionItem>
            <DescriptionItem label={t('sales.fields.email')}>{data.email ?? '-'}</DescriptionItem>
            <DescriptionItem label={t('sales.fields.address')} wide>{data.address}</DescriptionItem>
            <DescriptionItem label={t('sales.fields.login')}>{t(data.loginLocked ? 'sales.loginLocked' : 'sales.loginEnabled')}</DescriptionItem>
            <DescriptionItem label={t('sales.fields.discount')}><span className="tabular-nums">{formatPercent(data.discountPercent, 0)}</span>
              {data.discountNote && <span className="block text-muted-foreground">{data.discountNote}</span>}</DescriptionItem>
            <DescriptionItem label={t('sales.fields.tier')}>{/* PENDING(minhpd): tier is display only (UC-SL-12). */}{data.tierCode ? t('sales.tierValue', { tier: data.tierCode }) : '-'}</DescriptionItem>
            <DescriptionItem label={t('credit.limit')}><span className="tabular-nums">{formatCurrency(data.creditLimit)}</span></DescriptionItem>
            <DescriptionItem label={t('credit.debt')}><span className="tabular-nums">{formatCurrency(data.currentDebt)}</span></DescriptionItem>
            <DescriptionItem label={t('credit.available')}><span className={`tabular-nums ${data.availableCredit < 0 ? 'text-danger' : ''}`}>{formatCurrency(data.availableCredit)}</span></DescriptionItem>
            <DescriptionItem label={t('sales.fields.sales')}>{data.salesName ?? '-'}</DescriptionItem>
            <DescriptionItem label={t('sales.fields.createdBy')}>{data.createdBy ?? '-'}</DescriptionItem>
            <DescriptionItem label={t('sales.fields.createdAt')}><span className="tabular-nums">{formatDateTime(data.createdAt)}</span></DescriptionItem>
          </DescriptionList>
        </Section>
      </Tabs.Panel>
      <Tabs.Panel id="branches" className="p-0">
        <DealerBranches dealerId={data.id} canAdd={canAddBranch(data.status)} onAdd={openBranch} />
      </Tabs.Panel>
      <Tabs.Panel id="requests" className="p-0"><DealerRequestsTab dealerId={data.id} /></Tabs.Panel>
    </Tabs>
    {branchOpen && <CreateBranchDialog dealer={data} onClose={() => setBranchOpen(false)} />}
  </>
}

/** Branches tab: code, name, delivery address, receiver, phone, email, status (step 4.1). */
function DealerBranches({ dealerId, canAdd, onAdd }: { dealerId: number; canAdd: boolean; onAdd: () => void }) {
  const { t } = useTranslation('dealer')
  const { data, isLoading } = useBranches({ dealerId, page: 0, size: 100 })
  const columns: DataTableColumn<BranchResponse>[] = [
    { key: 'code', header: t('branches.columns.code'), cell: row => <span className="order-code tabular-nums">{row.branchCode}</span> },
    { key: 'name', header: t('branches.columns.name'), cell: row => row.branchName },
    { key: 'address', header: t('branches.columns.address'), wrap: true, cell: row => row.deliveryAddress },
    { key: 'receiver', header: t('branches.columns.receiver'), cell: row => row.receiverName ?? '-' },
    { key: 'phone', header: t('branches.columns.phone'), cell: row => <span className="tabular-nums">{row.phone ?? '-'}</span> },
    { key: 'email', header: t('branches.columns.email'), cell: row => row.email ?? '-' },
    { key: 'status', header: t('branches.columns.status'), cell: row => <StatusBadge tone={row.status === 'ACTIVE' ? 'success' : 'neutral'}>{t(`branches.status.${row.status}`)}</StatusBadge> },
  ]
  return <Section title={t('sales.tabs.branches')} description={t('sales.branchNote')} flush
    actions={canAdd ? <Button size="sm" variant="outline" onPress={onAdd}><Plus size={14} aria-hidden="true" />{t('sales.actions.branch')}</Button> : undefined}>
    <DataTable columns={columns} data={data?.content} getRowKey={row => row.id} isLoading={isLoading} emptyText={t('branches.noBranch')} label={t('sales.tabs.branches')} />
  </Section>
}

