import { Button, Tabs } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { SearchField } from '@/components/common/SearchField'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Toolbar } from '@/components/common/Toolbar'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useDebounce } from '@/hooks/useDebounce'
import { WARRANTY_PROCESSING, WARRANTY_REQUEST_STATUS, type WarrantyRequestFilter, type WarrantyRequestRow } from '@/types/warranty'
import { formatDate } from '@/utils/format'
import { OldLensBadge, ProcessingStatusBadge } from '@/domains/warranty/components/WarrantyStatusBadges'
import {
  WARRANTY_PAGE_SIZE,
  canProcessChargeable,
  isWarrantyExpired,
  releaseBlockReason,
} from '@/domains/warranty/constants/warrantyPolicy'
import { useWarrantyRequests } from '@/domains/warranty/hooks/useWarrantyRequests'
import { DateTime } from '@/components/common/DateTime'

type QueueTab = 'new' | 'chargeable'
const FILTERS: Record<QueueTab, WarrantyRequestFilter> = {
  new: { requestStatus: [WARRANTY_REQUEST_STATUS.SUBMITTED] },
  chargeable: { requestStatus: [WARRANTY_REQUEST_STATUS.ACCEPTED], processingStatus: [WARRANTY_PROCESSING.CHARGEABLE], released: false },
}

/**
 * CS work queue across tickets: new requests to accept / reject (UC-CS-11) and Chargeable requests waiting for a
 * price or the dealer's answer (UC-CS-14). Each row opens the request inside its Ticket Detail.
 */
export function WarrantyRequestQueuePage() {
  const { t } = useTranslation('warranty')
  const errorMessage = useApiErrorMessage()
  const navigate = useNavigate()
  const [tab, setTab] = useState<QueueTab>('new')
  const [keyword, setKeyword] = useState('')
  const debouncedKeyword = useDebounce(keyword)
  const [page, setPage] = useState(0)
  const query = useWarrantyRequests({ ...FILTERS[tab], keyword: debouncedKeyword || undefined, page, size: WARRANTY_PAGE_SIZE })
  const open = (row: WarrantyRequestRow) =>
    navigate(`${generatePath(ROUTES.WARRANTY_TICKET_DETAIL, { ticketId: String(row.ticketId) })}?request=${row.id}`)
  const eyes = (list: string[] | null) => (list ?? []).map(eye => t(`eyes.${eye}`)).join(', ') || '-'

  const common: DataTableColumn<WarrantyRequestRow>[] = [
    {
      key: 'ticket',
      header: t('columns.ticket'),
      cell: row => (
        <div className="grid">
          <span className="font-medium">{row.ticketCode}</span>
          <span className="text-xs text-muted-foreground">{row.requestCode}</span>
        </div>
      ),
    },
    {
      key: 'order',
      header: t('columns.originalOrder'),
      cell: row => (
        <div className="grid">
          <span>{row.orderCode}</span>
          <span className="text-xs text-muted-foreground">
            {row.dealerName ?? '-'}
            {row.branchName ? ` · ${row.branchName}` : ''}
          </span>
        </div>
      ),
    },
  ]
  const newColumns: DataTableColumn<WarrantyRequestRow>[] = [
    ...common,
    {
      key: 'item',
      header: t('columns.itemEye'),
      cell: row => (
        <div className="grid">
          <span>{row.itemLabel}</span>
          <span className="text-xs text-muted-foreground">{eyes(row.defectEyes)}</span>
        </div>
      ),
    },
    {
      key: 'group',
      header: t('columns.defectGroup'),
      cell: row => t(`defectGroups.${row.defectGroup}`, { defaultValue: row.defectGroup || '-' }),
    },
    {
      key: 'flags',
      header: t('columns.warnings'),
      cell: row => (
        <div className="flex flex-wrap gap-1">
          {row.repeatClaim && <StatusBadge tone="danger">{t('columns.repeatYes')}</StatusBadge>}
          {isWarrantyExpired(row.warrantyValidUntil) && (
            <StatusBadge tone="warning">{t('ticket.expiredOn', { date: formatDate(row.warrantyValidUntil) })}</StatusBadge>
          )}
          {!row.repeatClaim && !isWarrantyExpired(row.warrantyValidUntil) && '-'}
        </div>
      ),
    },
    { key: 'oldLens', header: t('columns.oldLens'), cell: row => <OldLensBadge status={row.oldLensStatus} /> },
    {
      key: 'submitted',
      header: t('columns.submitted'),
      cell: row => (
        <div className="grid">
          <span>{row.submittedBy}</span>
          <span className="text-xs text-muted-foreground">
            <DateTime value={row.submittedAt} />
          </span>
        </div>
      ),
    },
    {
      key: 'actions',
      header: '',
      cell: row => (
        <Button size="sm" variant="primary" onPress={() => open(row)}>
          {t('actions.review')}
        </Button>
      ),
    },
  ]
  const chargeableColumns: DataTableColumn<WarrantyRequestRow>[] = [
    ...common,
    { key: 'eyes', header: t('columns.eyesToRework'), cell: row => eyes(row.eyesToRework) },
    { key: 'status', header: t('columns.result'), cell: row => <ProcessingStatusBadge status={row.processingStatus} /> },
    {
      key: 'price',
      header: t('columns.priceStatus'),
      cell: row => {
        const block = releaseBlockReason(row)
        return (
          <div className="grid gap-1">
            <span>
              {row.warrantyOrder
                ? t('chargeable.linkedOrder', { code: row.warrantyOrder.orderCode })
                : row.closure
                  ? t(`closureShort.${row.closure.outcome}`)
                  : t('chargeable.noOrder')}
            </span>
            {block && <StatusBadge tone={row.warrantyOrder ? 'success' : 'warning'}>{t(block)}</StatusBadge>}
          </div>
        )
      },
    },
    {
      key: 'qcResult',
      header: t('columns.qcResult'),
      cell: row =>
        row.qcResult ? (
          <div className="grid">
            <span>{t(`result.${row.qcResult}`)}</span>
            <span className="text-xs text-muted-foreground">
              <DateTime value={row.qcVerifiedAt} />
            </span>
          </div>
        ) : (
          '-'
        ),
    },
    // Same rule as the request detail: nothing left to process once the "-BH" order exists (the row still opens it).
    {
      key: 'actions',
      header: '',
      cell: row =>
        canProcessChargeable(row) ? (
          <Button size="sm" variant="primary" onPress={() => open(row)}>
            {t('actions.processChargeable')}
          </Button>
        ) : null,
    },
  ]

  return (
    <>
      <PageHeader title={t('queue.title')} description={t('queue.description')} />
      <Tabs
        selectedKey={tab}
        onSelectionChange={key => {
          setTab(key as QueueTab)
          setPage(0)
        }}
      >
        <Tabs.ListContainer className="mb-5">
          <Tabs.List aria-label={t('queue.title')}>
            {(['new', 'chargeable'] as const).map(id => (
              <Tabs.Tab key={id} id={id}>
                {t(`queue.tabs.${id}`)}
                <Tabs.Indicator />
              </Tabs.Tab>
            ))}
          </Tabs.List>
        </Tabs.ListContainer>
      </Tabs>
      <Toolbar className="mb-4">
        <SearchField
          label={t('search')}
          maxLength={60}
          value={keyword}
          onChange={event => {
            setKeyword(event.target.value)
            setPage(0)
          }}
        />
      </Toolbar>
      {query.error && <FeedbackNotice status="danger" message={errorMessage(query.error)} eventKey={query.errorUpdatedAt} />}
      <DataTable
        columns={tab === 'new' ? newColumns : chargeableColumns}
        data={query.data?.content}
        getRowKey={row => row.id}
        onRowClick={open}
        isLoading={query.isLoading || query.isFetching}
        emptyText={t(`empty.queue.${tab}`)}
      />
      {query.data && (
        <Pagination
          page={query.data.page}
          totalPages={query.data.totalPages}
          totalElements={query.data.totalElements}
          onPageChange={setPage}
        />
      )}
    </>
  )
}
