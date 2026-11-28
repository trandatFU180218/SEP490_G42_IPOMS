import { Button } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { SearchField } from '@/components/common/SearchField'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Toolbar } from '@/components/common/Toolbar'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useDebounce } from '@/hooks/useDebounce'
import { WARRANTY_PROCESSING, WARRANTY_REQUEST_STATUS, type WarrantyRequestRow } from '@/types/warranty'
import { OldLensBadge } from '@/domains/warranty/components/WarrantyStatusBadges'
import { WARRANTY_PAGE_SIZE } from '@/domains/warranty/constants/warrantyPolicy'
import { useWarrantyRequests } from '@/domains/warranty/hooks/useWarrantyRequests'
import { WarrantyVerifyDialog } from '../components/WarrantyVerifyDialog'
import { DateTime } from '@/components/common/DateTime'

/**
 * UC-QC-05 queue: requests CS accepted (AWAITING_QC), oldest first. A ticket barcode can be scanned into the search.
 * No price or dealer data (file 00 §2).
 */
export function WarrantyVerificationPage() {
  const { t } = useTranslation('warranty')
  const errorMessage = useApiErrorMessage()
  const [keyword, setKeyword] = useState('')
  const debouncedKeyword = useDebounce(keyword)
  const [page, setPage] = useState(0)
  const [verifying, setVerifying] = useState<number | null>(null)
  const query = useWarrantyRequests({
    requestStatus: [WARRANTY_REQUEST_STATUS.ACCEPTED], processingStatus: [WARRANTY_PROCESSING.AWAITING_QC],
    keyword: debouncedKeyword || undefined, page, size: WARRANTY_PAGE_SIZE,
  })
  const eyes = (list: string[]) => list.map(eye => t(`eyes.${eye}`)).join(', ')

  const columns: DataTableColumn<WarrantyRequestRow>[] = [
    { key: 'ticket', header: t('columns.ticket'), cell: row => <div className="grid"><span className="font-medium">{row.ticketCode}</span><span className="text-xs text-muted-foreground">{row.requestCode}</span></div> },
    { key: 'order', header: t('columns.originalOrder'), cell: row => <div className="grid"><span>{row.orderCode}</span><span className="text-xs tabular-nums text-muted-foreground">{row.originalJobNumber}</span></div> },
    { key: 'item', header: t('columns.itemEye'), cell: row => <div className="grid"><span>{row.itemLabel}</span><span className="text-xs text-muted-foreground">{eyes(row.defectEyes)}</span></div> },
    { key: 'group', header: t('columns.defectGroup'), cell: row => t(`defectGroups.${row.defectGroup}`, { defaultValue: row.defectGroup || '-' }) },
    { key: 'oldLens', header: t('columns.oldLens'), cell: row => <OldLensBadge status={row.oldLensStatus} /> },
    { key: 'repeat', header: t('columns.repeat'), cell: row => row.repeatClaim ? <StatusBadge tone="danger">{t('columns.repeatYes')}</StatusBadge> : '-' },
    { key: 'submitted', header: t('columns.submittedAt'), cell: row => <DateTime value={row.submittedAt} /> },
    { key: 'actions', header: '', cell: row => <Button size="sm" variant="primary" onPress={() => setVerifying(row.id)}>{t('actions.verify')}</Button> },
  ]

  return <>
    <PageHeader title={t('qcVerify.pageTitle')} description={t('qcVerify.pageDescription')} />
    <Toolbar className="mb-4">
      <SearchField label={t('search')} maxLength={60} value={keyword} onChange={event => { setKeyword(event.target.value); setPage(0) }} />
    </Toolbar>
    {query.error && <FeedbackNotice status="danger" message={errorMessage(query.error)} eventKey={query.errorUpdatedAt} />}
    <DataTable columns={columns} data={query.data?.content} getRowKey={row => row.id} isLoading={query.isLoading || query.isFetching} emptyText={t('empty.verification')} />
    {query.data && <Pagination page={query.data.page} totalPages={query.data.totalPages} totalElements={query.data.totalElements} onPageChange={setPage} />}
    <WarrantyVerifyDialog requestId={verifying} onClose={() => setVerifying(null)} />
  </>
}
