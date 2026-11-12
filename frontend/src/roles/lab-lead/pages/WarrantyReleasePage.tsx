import { Scale as DecisionIcon, Send as ReleaseIcon } from 'lucide-react'
import { Button, Checkbox, Tabs, Tooltip } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { SearchField } from '@/components/common/SearchField'
import { StatStrip, StatTile } from '@/components/common/StatStrip'
import { Pagination } from '@/components/common/Pagination'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Toolbar } from '@/components/common/Toolbar'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useDebounce } from '@/hooks/useDebounce'
import { WARRANTY_PROCESSING, type WarrantyRequestRow } from '@/types/warranty'
import { formatDateTime } from '@/utils/format'
import { ProcessingStatusBadge } from '@/domains/warranty/components/WarrantyStatusBadges'
import { WARRANTY_PAGE_SIZE, canRelease, isWaitingDealerOrPrice, releaseBlockReason } from '@/domains/warranty/constants/warrantyPolicy'
import { useWarrantyRequests } from '@/domains/warranty/hooks/useWarrantyRequests'
import { WarrantyDecideDialog } from '../components/WarrantyDecideDialog'
import { WarrantyReleaseDialog } from '../components/WarrantyReleaseDialog'

type WarrantyTab = 'decision' | 'release'

/**
 * UC-LL-12 Warranty for the Lab Leader. "Waiting decision": requests QC has verified (AWAITING_LAB_DECISION), decided
 * here as Free of charge / Chargeable / Rejected. "Release for production": approved requests; Chargeable ones wait
 * for the dealer and the final price before Release. No price amount or dealer name is shown (file 00 §2).
 */
export function WarrantyReleasePage() {
  const { t } = useTranslation('warranty')
  const errorMessage = useApiErrorMessage()
  const [tab, setTab] = useState<WarrantyTab>('decision')
  const [keyword, setKeyword] = useState('')
  const debouncedKeyword = useDebounce(keyword)
  const [page, setPage] = useState(0)
  const [showReleased, setShowReleased] = useState(false)
  const [deciding, setDeciding] = useState<number | null>(null)
  const [releasing, setReleasing] = useState<number | null>(null)
  const query = useWarrantyRequests({
    processingStatus: tab === 'decision' ? [WARRANTY_PROCESSING.AWAITING_LAB_DECISION] : [WARRANTY_PROCESSING.APPROVED_FREE, WARRANTY_PROCESSING.CHARGEABLE],
    released: tab === 'release' ? showReleased : undefined,
    keyword: debouncedKeyword || undefined, page, size: WARRANTY_PAGE_SIZE,
  })
  const reset = () => setPage(0)
  // Count-only queries for the summary strip.
  const decisionCount = useWarrantyRequests({ processingStatus: [WARRANTY_PROCESSING.AWAITING_LAB_DECISION], page: 0, size: 1 }).data?.totalElements
  const releaseCount = useWarrantyRequests({ processingStatus: [WARRANTY_PROCESSING.APPROVED_FREE, WARRANTY_PROCESSING.CHARGEABLE], released: false, page: 0, size: 1 }).data?.totalElements
  const switchTab = (next: WarrantyTab) => { setTab(next); reset() }
  const eyes = (list: string[] | null) => (list ?? []).map(eye => t(`eyes.${eye}`)).join(', ') || '-'

  const decisionColumns: DataTableColumn<WarrantyRequestRow>[] = [
    { key: 'ticket', header: t('columns.ticket'), cell: row => <div className="grid"><span className="font-medium">{row.ticketCode}</span><span className="text-xs text-muted-foreground">{row.requestCode}</span></div> },
    { key: 'order', header: t('columns.originalOrder'), cell: row => <div className="grid"><span>{row.orderCode}</span><span className="text-xs tabular-nums text-muted-foreground">{row.originalJobNumber}</span></div> },
    { key: 'item', header: t('columns.itemEye'), cell: row => <div className="grid"><span>{row.itemLabel}</span><span className="text-xs text-muted-foreground">{eyes(row.defectEyes)}</span></div> },
    { key: 'group', header: t('columns.defectGroup'), cell: row => row.defectGroup },
    { key: 'recommended', header: t('columns.qcRecommended'), cell: row => row.qcRecommendedResult ? t(`result.${row.qcRecommendedResult}`) : '-' },
    { key: 'fault', header: t('columns.fault'), cell: row => row.faultAttribution ? t(`fault.${row.faultAttribution}`) : '-' },
    { key: 'oldLens', header: t('columns.oldLens'), cell: row => t(`oldLens.${row.oldLensStatus}`) },
    { key: 'repeat', header: t('columns.repeat'), cell: row => row.repeatClaim ? <StatusBadge tone="danger">{t('columns.repeatYes')}</StatusBadge> : '-' },
    { key: 'verified', header: t('columns.qcVerifiedAt'), cell: row => formatDateTime(row.qcVerifiedAt) },
    { key: 'actions', header: '', cell: row => <Button size="sm" variant="primary" onPress={() => setDeciding(row.id)}>{t('actions.decide')}</Button> },
  ]

  const releaseColumns: DataTableColumn<WarrantyRequestRow>[] = [
    { key: 'ticket', header: t('columns.ticket'), cell: row => <div className="grid"><span className="font-medium">{row.ticketCode}</span><span className="text-xs text-muted-foreground">{row.requestCode}</span></div> },
    { key: 'order', header: t('columns.order'), cell: row => row.orderCode },
    { key: 'eyes', header: t('columns.eyesToRework'), cell: row => eyes(row.eyesToRework) },
    { key: 'result', header: t('columns.result'), cell: row => <ProcessingStatusBadge status={row.processingStatus} /> },
    {
      key: 'price', header: t('columns.priceStatus'), cell: row => row.processingStatus !== WARRANTY_PROCESSING.CHARGEABLE ? '-' : <div className="grid gap-1">
        <span>{row.pricing ? `${t(`pricing.${row.pricing.type}`)}${row.pricing.preferentialApproval ? ` · ${t(`preferential.${row.pricing.preferentialApproval}`)}` : ''}` : '-'}</span>
        <span className="text-xs text-muted-foreground">{t('columns.dealer')}: {row.dealerResponse ? t(`dealerResponse.${row.dealerResponse}`) : '-'}</span>
        {isWaitingDealerOrPrice(row) && <StatusBadge tone="warning">{t('columns.waitingDealerPrice')}</StatusBadge>}
      </div>,
    },
    { key: 'decided', header: t('columns.decided'), cell: row => row.decision ? <div className="grid"><span>{row.decision.decidedBy}</span><span className="text-xs text-muted-foreground">{formatDateTime(row.decision.decidedAt)}</span></div> : '-' },
    {
      key: 'actions', header: '', cell: row => {
        if (row.release) return <div className="grid text-xs"><StatusBadge tone="success">{t('columns.released')}</StatusBadge><span className="text-muted-foreground">{row.release.releasedBy} · {formatDateTime(row.release.releasedAt)}</span></div>
        if (canRelease(row)) return <Button size="sm" variant="primary" onPress={() => setReleasing(row.id)}>{t('actions.release')}</Button>
        const reason = t(releaseBlockReason(row) ?? 'release.blocked.notApproved')
        return <Tooltip delay={200}>
          <Tooltip.Trigger><span tabIndex={0} aria-label={reason}><Button size="sm" variant="outline" isDisabled>{t('actions.release')}</Button></span></Tooltip.Trigger>
          <Tooltip.Content>{reason}</Tooltip.Content>
        </Tooltip>
      },
    },
  ]

  return <>
    <PageHeader title={t('title')} description={t('description')} />
    <StatStrip label={t('title')}>
      <StatTile label={t('tabs.decision')} value={decisionCount} tone="warning" icon={DecisionIcon} selected={tab === 'decision'} onPress={() => switchTab('decision')} />
      <StatTile label={t('tabs.release')} value={releaseCount} tone="info" icon={ReleaseIcon} selected={tab === 'release'} onPress={() => switchTab('release')} />
    </StatStrip>
    <Tabs selectedKey={tab} onSelectionChange={key => switchTab(key as WarrantyTab)}>
      <Tabs.ListContainer className="mb-5">
        <Tabs.List aria-label={t('title')}>
          {(['decision', 'release'] as const).map(id => <Tabs.Tab key={id} id={id}>{t(`tabs.${id}`)}<Tabs.Indicator /></Tabs.Tab>)}
        </Tabs.List>
      </Tabs.ListContainer>
    </Tabs>
    <Toolbar className="mb-4">
      <SearchField label={t('search')} maxLength={60} value={keyword} onChange={event => { setKeyword(event.target.value); reset() }} />
      {tab === 'release' && <Checkbox isSelected={showReleased} onChange={value => { setShowReleased(value); reset() }}>
        <Checkbox.Content><Checkbox.Control><Checkbox.Indicator /></Checkbox.Control><span className="text-sm">{t('showReleased')}</span></Checkbox.Content>
      </Checkbox>}
    </Toolbar>
    {query.error && <FeedbackNotice status="danger" message={errorMessage(query.error)} eventKey={query.errorUpdatedAt} />}
    <DataTable columns={tab === 'decision' ? decisionColumns : releaseColumns} data={query.data?.content} getRowKey={row => row.id} selectedKey={deciding ?? releasing}
      isLoading={query.isLoading || query.isFetching} emptyText={t(tab === 'decision' ? 'empty.decision' : showReleased ? 'empty.released' : 'empty.release')} />
    {query.data && <Pagination page={query.data.page} totalPages={query.data.totalPages} totalElements={query.data.totalElements} onPageChange={setPage} />}

    <WarrantyDecideDialog requestId={deciding} onClose={() => setDeciding(null)} />
    <WarrantyReleaseDialog requestId={releasing} onClose={() => setReleasing(null)} />
  </>
}
