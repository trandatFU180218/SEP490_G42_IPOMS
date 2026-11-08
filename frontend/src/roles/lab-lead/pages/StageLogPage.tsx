import { Checkbox, Input, Label } from '@heroui/react'
import { Zap } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Toolbar } from '@/components/common/Toolbar'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { usePagination } from '@/hooks/usePagination'
import type { ProcessLogResponse } from '@/types/production'
import { formatDateTime } from '@/utils/format'
import { useProcessLogs } from '@/domains/production/hooks/useProcessLogs'

/**
 * Stage executions for the Lab Leader. A stage finished in less than half of its standard time is flagged by the
 * server (file 00 §3, DN A10/A11); the screen opens on the flagged ones.
 */
export function StageLogPage() {
  const { t } = useTranslation('production')
  const errorMessage = useApiErrorMessage()
  const [fastOnly, setFastOnly] = useState(true)
  const [from, setFrom] = useState('')
  const [to, setTo] = useState('')
  const { page, size, setPage, reset } = usePagination()
  // Inline check for the date range (UC-LL-10 step 4.2 wording); the query waits until it is valid.
  const rangeError = from && to && from > to ? t('stageLog.rangeError') : null
  const query = useProcessLogs({ fastOnly: fastOnly || undefined, from: rangeError ? undefined : from || undefined, to: rangeError ? undefined : to || undefined, page, size })

  const columns: DataTableColumn<ProcessLogResponse>[] = [
    { key: 'finished', header: t('stageLog.columns.finished'), cell: row => formatDateTime(row.finishedAt) },
    { key: 'job', header: t('stageLog.columns.job'), cell: row => <div className="grid"><span className="font-medium tabular-nums">{row.jobNumber}</span><span className="text-xs text-muted-foreground">{row.orderCode}</span></div> },
    { key: 'stage', header: t('stageLog.columns.stage'), cell: row => t(`stages.${row.stage.stageCode}`, { defaultValue: row.stage.stageName }) },
    { key: 'worker', header: t('stageLog.columns.worker'), cell: row => row.worker.name },
    {
      key: 'duration', header: t('stageLog.columns.duration'), className: 'text-right', cell: row => <span className="tabular-nums">
        {t('stageLog.minutes', { count: row.durationMinutes })}{row.standardMinutes !== null ? ` / ${t('stageLog.minutes', { count: row.standardMinutes })}` : ''}
      </span>,
    },
    { key: 'flag', header: t('stageLog.columns.flag'), cell: row => row.fastFlag ? <StatusBadge tone="warning" icon={Zap}>{t('stageLog.fast')}</StatusBadge> : '—' },
    { key: 'machine', header: t('stageLog.columns.machine'), cell: row => row.machine ?? '—' },
    { key: 'qty', header: t('stageLog.columns.qty'), className: 'text-right', cell: row => <span className="tabular-nums">{row.okQty} / {row.ngQty}</span> },
  ]

  return <>
    <PageHeader title={t('stageLog.title')} description={t('stageLog.description')} />
    <Toolbar className="mb-4">
      <Checkbox isSelected={fastOnly} onChange={value => { setFastOnly(value); reset() }}>
        <Checkbox.Control><Checkbox.Indicator /></Checkbox.Control>
        <Checkbox.Content><Label>{t('stageLog.fastOnly')}</Label></Checkbox.Content>
      </Checkbox>
      <div className="flex flex-wrap items-center gap-2">
        <Label htmlFor="stage-log-from" className="text-sm">{t('stageLog.from')}</Label>
        <Input id="stage-log-from" type="date" className="w-40" value={from} onChange={event => { setFrom(event.target.value); reset() }} />
        <Label htmlFor="stage-log-to" className="text-sm">{t('stageLog.to')}</Label>
        <Input id="stage-log-to" type="date" className="w-40" value={to} aria-invalid={!!rangeError} onChange={event => { setTo(event.target.value); reset() }} />
      </div>
    </Toolbar>
    {rangeError && <p role="alert" className="mb-4 text-sm text-destructive">{rangeError}</p>}
    {query.error && <FeedbackNotice status="danger" message={errorMessage(query.error)} eventKey={query.errorUpdatedAt} />}
    <DataTable columns={columns} data={query.data?.content} getRowKey={row => row.id} isLoading={query.isLoading || query.isFetching}
      emptyText={t(fastOnly ? 'stageLog.emptyFast' : 'stageLog.empty')} />
    {query.data && <Pagination page={query.data.page} totalPages={query.data.totalPages} totalElements={query.data.totalElements} onPageChange={setPage} />}
  </>
}
