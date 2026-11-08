import { Button, Input, Label, ListBox, Select } from '@heroui/react'
import { Search } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { Toolbar } from '@/components/common/Toolbar'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useDebounce } from '@/hooks/useDebounce'
import { usePagination } from '@/hooks/usePagination'
import { DEFECT_STATUS, type DefectReportDetailResponse, type DefectStatus } from '@/types/quality'
import { formatDateTime } from '@/utils/format'
import { DefectReportSummary } from '../components/DefectReportSummary'
import { dispositionLabelKey } from '../constants/disposition'
import { useDefectReports } from '../hooks/useDefectReport'

const ALL = 'ALL'
const STATUSES = [ALL, ...Object.values(DEFECT_STATUS)] as const

/** UC-QC-04 View QC Report: every defect report with its state and decision, read-only. Shared by QC and the Lab Leader. */
export function QcInspectionListPage() {
  const { t } = useTranslation('quality')
  const errorMessage = useApiErrorMessage()
  const [status, setStatus] = useState<DefectStatus | typeof ALL>(ALL)
  const [keyword, setKeyword] = useState('')
  const debouncedKeyword = useDebounce(keyword)
  const { page, size, setPage, reset } = usePagination()
  const [selected, setSelected] = useState<DefectReportDetailResponse | null>(null)
  const query = useDefectReports({ statusCodes: status === ALL ? undefined : [status], keyword: debouncedKeyword || undefined, page, size, sort: 'reportedAt,desc' })

  const columns: DataTableColumn<DefectReportDetailResponse>[] = [
    { key: 'job', header: t('disposition.columns.job'), cell: row => <div className="grid"><span className="font-medium tabular-nums">{row.jobNumber}</span><span className="text-xs text-muted-foreground">{row.orderCode}</span></div> },
    { key: 'source', header: t('disposition.columns.source'), cell: row => `${t(`disposition.source.${row.source}`)}${row.failLevel ? ` · ${t(`disposition.failLevel.${row.failLevel}`)}` : ''}` },
    { key: 'defect', header: t('disposition.columns.defect'), cell: row => `${row.defectCode.code} · ${t(`defect.eyes.${row.eye}`)}` },
    { key: 'responsible', header: t('defect.responsible'), cell: row => row.responsible?.name ?? '—' },
    { key: 'status', header: t('qcList.columns.status'), cell: row => t(`qcList.status.${row.status}`) },
    { key: 'decision', header: t('disposition.columns.decision'), cell: row => row.decision ? t(dispositionLabelKey(row.decision.decision)) : '—' },
    { key: 'reported', header: t('disposition.columns.reported'), cell: row => formatDateTime(row.reportedAt) },
    { key: 'view', header: '', cell: row => <Button size="sm" variant="outline" onPress={() => setSelected(row)}>{t('disposition.view')}</Button> },
  ]

  return <>
    <PageHeader title={t('qcList.title')} description={t('qcList.description')} />
    <Toolbar className="mb-4">
      <div className="relative min-w-0 w-full max-w-md">
        <Search className="absolute top-1/2 left-3 size-4 -translate-y-1/2 text-steel" aria-hidden="true" />
        <Input className="w-full pl-9" placeholder={t('disposition.search')} aria-label={t('disposition.search')} maxLength={60}
          value={keyword} onChange={event => { setKeyword(event.target.value); reset() }} />
      </div>
      <Select className="w-full sm:w-60" aria-label={t('qcList.statusFilter')} value={status} onChange={value => { setStatus((value ?? ALL) as DefectStatus | typeof ALL); reset() }}>
        <Label className="sr-only">{t('qcList.statusFilter')}</Label>
        <Select.Trigger className="min-h-10"><Select.Value /><Select.Indicator /></Select.Trigger>
        <Select.Popover><ListBox aria-label={t('qcList.statusFilter')}>
          {STATUSES.map(code => {
            const label = code === ALL ? t('qcList.allStatuses') : t(`qcList.status.${code}`)
            return <ListBox.Item key={code} id={code} textValue={label}><Label>{label}</Label><ListBox.ItemIndicator /></ListBox.Item>
          })}
        </ListBox></Select.Popover>
      </Select>
    </Toolbar>
    {query.error && <FeedbackNotice status="danger" message={errorMessage(query.error)} eventKey={query.errorUpdatedAt} />}
    <DataTable columns={columns} data={query.data?.content} getRowKey={row => row.id} isLoading={query.isLoading || query.isFetching} emptyText={t('qcList.empty')} />
    {query.data && <Pagination page={query.data.page} totalPages={query.data.totalPages} totalElements={query.data.totalElements} onPageChange={setPage} />}
    <AppModal size="lg" open={!!selected} onClose={() => setSelected(null)} title={selected ? t('disposition.dialogTitle', { job: selected.jobNumber }) : ''}>
      {selected && <div className="max-h-[70svh] overflow-y-auto pr-1">
        <DefectReportSummary report={selected} />
        {selected.dismissal && <p className="mt-4 text-sm">{t('qcList.dismissedBy', { name: selected.dismissal.dismissedBy, at: formatDateTime(selected.dismissal.dismissedAt) })}: {selected.dismissal.reason}</p>}
      </div>}
    </AppModal>
  </>
}
