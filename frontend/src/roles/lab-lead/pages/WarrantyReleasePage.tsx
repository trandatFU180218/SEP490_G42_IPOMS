import { Button, Tabs } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { OrderCodeLabel } from '@/components/common/OrderCodeLabel'
import { PageHeader } from '@/components/common/PageHeader'
import { SearchField } from '@/components/common/SearchField'
import { StatStrip, StatTile } from '@/components/common/StatStrip'
import { Pagination } from '@/components/common/Pagination'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Toolbar } from '@/components/common/Toolbar'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useDebounce } from '@/hooks/useDebounce'
import { WARRANTY_PROCESSING, type WarrantyRequestFilter, type WarrantyRequestRow } from '@/types/warranty'
import { formatDateTime } from '@/utils/format'
import { ProcessingStatusBadge } from '@/domains/warranty/components/WarrantyStatusBadges'
import { WARRANTY_PAGE_SIZE, canApproveProduction } from '@/domains/warranty/constants/warrantyPolicy'
import { useWarrantyRequests } from '@/domains/warranty/hooks/useWarrantyRequests'
import { WarrantyReleaseDialog } from '../components/WarrantyReleaseDialog'

type WarrantyTab = 'approve' | 'inProduction'

/** Server filters of each tab: requests that can be approved now; reworks in production or closed after it. */
const TAB_FILTER: Record<WarrantyTab, Pick<WarrantyRequestFilter, 'processingStatus' | 'released' | 'productionReady'>> = {
  approve: { processingStatus: [WARRANTY_PROCESSING.APPROVED_FREE, WARRANTY_PROCESSING.CHARGEABLE], productionReady: true },
  inProduction: { processingStatus: [WARRANTY_PROCESSING.IN_PRODUCTION, WARRANTY_PROCESSING.CLOSED], released: true },
}

/**
 * UC-LL-12 Warranty for the Lab Leader: QC has set the final result (nhóm chốt 10/11), so the Lab Leader only approves
 * production – Free of charge, or Chargeable once the dealer agreed a final price – which sets IN_PRODUCTION.
 * No price amount or dealer name is shown (GBR-CM-05).
 */
export function WarrantyReleasePage() {
  const { t } = useTranslation('warranty')
  const errorMessage = useApiErrorMessage()
  const [tab, setTab] = useState<WarrantyTab>('approve')
  const [keyword, setKeyword] = useState('')
  const debouncedKeyword = useDebounce(keyword)
  const [page, setPage] = useState(0)
  const [approving, setApproving] = useState<number | null>(null)
  const query = useWarrantyRequests({ ...TAB_FILTER[tab], keyword: debouncedKeyword || undefined, page, size: WARRANTY_PAGE_SIZE })
  const reset = () => setPage(0)
  // Count-only queries for the summary strip.
  const approveCount = useWarrantyRequests({ ...TAB_FILTER.approve, page: 0, size: 1 }).data?.totalElements
  const inProductionCount = useWarrantyRequests({ processingStatus: [WARRANTY_PROCESSING.IN_PRODUCTION], page: 0, size: 1 }).data?.totalElements
  const switchTab = (next: WarrantyTab) => { setTab(next); reset() }
  const eyes = (list: string[] | null) => (list ?? []).map(eye => t(`eyes.${eye}`)).join(', ') || '-'

  const ticket: DataTableColumn<WarrantyRequestRow> = { key: 'ticket', header: t('columns.ticket'), cell: row => <div className="grid"><span className="font-medium">{row.ticketCode}</span><span className="text-xs text-muted-foreground">{row.requestCode}</span></div> }
  const order: DataTableColumn<WarrantyRequestRow> = { key: 'order', header: t('columns.originalOrder'), cell: row => <div className="grid"><OrderCodeLabel code={row.orderCode} /><span className="text-xs tabular-nums text-muted-foreground">{row.originalJobNumber}</span></div> }
  const item: DataTableColumn<WarrantyRequestRow> = { key: 'item', header: t('columns.itemRework'), cell: row => <div className="grid"><span>{row.itemLabel}</span><span className="text-xs text-muted-foreground">{eyes(row.eyesToRework)}</span></div> }

  const approveColumns: DataTableColumn<WarrantyRequestRow>[] = [
    ticket, order, item,
    { key: 'result', header: t('columns.qcResult'), cell: row => <ProcessingStatusBadge status={row.processingStatus} /> },
    { key: 'fault', header: t('columns.fault'), cell: row => row.faultAttribution ? t(`fault.${row.faultAttribution}`) : '-' },
    { key: 'oldLens', header: t('columns.oldLens'), cell: row => t(`oldLens.${row.oldLensStatus}`) },
    { key: 'verified', header: t('columns.qcVerifiedAt'), cell: row => formatDateTime(row.qcVerifiedAt) },
    { key: 'eligible', header: t('columns.eligible'), cell: row => canApproveProduction(row) ? <StatusBadge tone="success">{t('columns.eligibleYes')}</StatusBadge> : '-' },
    { key: 'actions', header: '', cell: row => <Button size="sm" variant="primary" isDisabled={!canApproveProduction(row)} onPress={() => setApproving(row.id)}>{t('actions.approveProduction')}</Button> },
  ]

  const inProductionColumns: DataTableColumn<WarrantyRequestRow>[] = [
    ticket, order, item,
    { key: 'status', header: t('columns.result'), cell: row => <ProcessingStatusBadge status={row.processingStatus} /> },
    { key: 'production', header: t('columns.production'), cell: row => row.release ? <div className="grid"><OrderCodeLabel size="sm" code={row.release.orderCode} /><span className="text-xs tabular-nums text-muted-foreground">{row.release.jobNumber}</span></div> : '-' },
    { key: 'approved', header: t('columns.approvedBy'), cell: row => row.release ? <div className="grid"><span>{row.release.releasedBy}</span><span className="text-xs text-muted-foreground">{formatDateTime(row.release.releasedAt)}</span></div> : '-' },
    { key: 'closure', header: t('columns.closure'), cell: row => row.closure ? t(`closureShort.${row.closure.outcome}`) : '-' },
    { key: 'actions', header: '', cell: row => <Button size="sm" variant="outline" onPress={() => setApproving(row.id)}>{t('actions.view')}</Button> },
  ]

  return <>
    <PageHeader title={t('title')} description={t('description')} />
    <StatStrip label={t('title')}>
      <StatTile label={t('tabs.approve')} value={approveCount} tone="warning" selected={tab === 'approve'} onPress={() => switchTab('approve')} />
      <StatTile label={t('processing.IN_PRODUCTION')} value={inProductionCount} tone="info" selected={tab === 'inProduction'} onPress={() => switchTab('inProduction')} />
    </StatStrip>
    <Tabs selectedKey={tab} onSelectionChange={key => switchTab(key as WarrantyTab)}>
      <Tabs.ListContainer className="mb-5">
        <Tabs.List aria-label={t('title')}>
          {(['approve', 'inProduction'] as const).map(id => <Tabs.Tab key={id} id={id}>{t(`tabs.${id}`)}<Tabs.Indicator /></Tabs.Tab>)}
        </Tabs.List>
      </Tabs.ListContainer>
    </Tabs>
    <Toolbar className="mb-4">
      <SearchField label={t('search')} maxLength={60} value={keyword} onChange={event => { setKeyword(event.target.value); reset() }} />
    </Toolbar>
    {query.error && <FeedbackNotice status="danger" message={errorMessage(query.error)} eventKey={query.errorUpdatedAt} />}
    <DataTable columns={tab === 'approve' ? approveColumns : inProductionColumns} data={query.data?.content} getRowKey={row => row.id} selectedKey={approving}
      isLoading={query.isLoading || query.isFetching} emptyText={t(`empty.${tab}`)} />
    {query.data && <Pagination page={query.data.page} totalPages={query.data.totalPages} totalElements={query.data.totalElements} onPageChange={setPage} />}

    <WarrantyReleaseDialog requestId={approving} onClose={() => setApproving(null)} />
  </>
}
