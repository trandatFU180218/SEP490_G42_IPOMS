import { Button, Input } from '@heroui/react'
import { Search } from 'lucide-react'
import { useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { useSearchParams } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { Toolbar } from '@/components/common/Toolbar'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useDebounce } from '@/hooks/useDebounce'
import { usePagination } from '@/hooks/usePagination'
import type { JobDetailResponse, JobResponse } from '@/types/production'
import { formatDateTime } from '@/utils/format'
import { JobDetailPanel } from '../components/JobDetailPanel'
import { useJobDetail, useJobList } from '../hooks/useJobs'
import { useProductionStages } from '../hooks/useOrderSetup'
import { useProcessLogs } from '../hooks/useProcessLogs'

interface ItemLookupPageProps {
  /** Role-specific content under the JOB detail: defect history, decision buttons… */
  renderExtra?: (job: JobDetailResponse) => ReactNode
}

/**
 * UC-LL-07 / UC-QC-03 View Order Item Detail: find a JOB by JOB number or order code, then see its prescription,
 * blank, route progress and stage history. `?job=<id>` opens one JOB directly (links from order detail, QC list).
 */
export function ItemLookupPage({ renderExtra }: ItemLookupPageProps) {
  const { t } = useTranslation('production')
  const errorMessage = useApiErrorMessage()
  const [params, setParams] = useSearchParams()
  const selectedId = Number(params.get('job')) || null
  const [keyword, setKeyword] = useState('')
  const debouncedKeyword = useDebounce(keyword)
  const { page, size, setPage, reset } = usePagination()
  const list = useJobList({ keyword: debouncedKeyword || undefined, page, size, sort: 'id,desc' })
  const select = (jobId: number | null) => setParams(jobId ? { job: String(jobId) } : {}, { replace: true })

  const columns: DataTableColumn<JobResponse>[] = [
    { key: 'job', header: t('job.columns.job'), cell: job => <span className="font-medium tabular-nums">{job.jobNumber}</span> },
    { key: 'order', header: t('jobDetail.order'), cell: job => job.orderCode },
    { key: 'lens', header: t('jobDetail.lens'), cell: job => job.lensName },
    { key: 'stage', header: t('job.columns.stage'), cell: job => `${job.stage.seqNo}. ${t(`stages.${job.stage.stageCode}`, { defaultValue: job.stage.stageName })}${job.step ? ` · ${t(`job.step.${job.step}`)}` : ''}` },
    { key: 'status', header: t('jobDetail.status'), cell: job => `${t(`job.status.${job.status}`)}${job.qcGate ? ` · ${job.qcGate}` : ''}` },
    { key: 'updated', header: t('jobDetail.updated'), cell: job => formatDateTime(job.finishedAt ?? job.startedAt) },
    { key: 'open', header: '', cell: job => <Button size="sm" variant={job.id === selectedId ? 'primary' : 'outline'} onPress={() => select(job.id)}>{t('jobDetail.open')}</Button> },
  ]

  return <>
    <PageHeader title={t('jobDetail.title')} description={t('jobDetail.description')} />
    {selectedId !== null && <SelectedJob jobId={selectedId} onClose={() => select(null)} renderExtra={renderExtra} />}
    <Toolbar className="mb-4">
      <div className="relative min-w-0 w-full max-w-md">
        <Search className="absolute top-1/2 left-3 size-4 -translate-y-1/2 text-steel" aria-hidden="true" />
        <Input className="w-full pl-9" placeholder={t('jobDetail.search')} aria-label={t('jobDetail.search')} maxLength={60}
          value={keyword} onChange={event => { setKeyword(event.target.value); reset() }} />
      </div>
    </Toolbar>
    {list.error && <FeedbackNotice status="danger" message={errorMessage(list.error)} eventKey={list.errorUpdatedAt} />}
    <DataTable columns={columns} data={list.data?.content} getRowKey={job => job.id} isLoading={list.isLoading || list.isFetching} emptyText={t('jobDetail.empty')} />
    {list.data && <Pagination page={list.data.page} totalPages={list.data.totalPages} totalElements={list.data.totalElements} onPageChange={setPage} />}
  </>
}

function SelectedJob({ jobId, onClose, renderExtra }: { jobId: number; onClose: () => void; renderExtra?: (job: JobDetailResponse) => ReactNode }) {
  const { t } = useTranslation('production')
  const errorMessage = useApiErrorMessage()
  const detail = useJobDetail(jobId)
  const stages = useProductionStages().data ?? []
  const logs = useProcessLogs({ jobId, size: 100 }).data?.content ?? []
  if (detail.isLoading) return <p className="mb-6 text-sm text-muted-foreground">{t('jobDetail.loading')}</p>
  if (!detail.data) return detail.error ? <FeedbackNotice status="danger" message={errorMessage(detail.error)} eventKey={detail.errorUpdatedAt} /> : null
  const job = detail.data
  return <section className="mb-8 rounded-lg border border-border bg-card p-5" aria-labelledby="job-detail-heading">
    <header className="mb-5 flex flex-wrap items-center justify-between gap-3">
      <h2 id="job-detail-heading" className="text-lg font-semibold tabular-nums">{t('jobDetail.jobTitle', { job: job.jobNumber })}</h2>
      <Button size="sm" variant="ghost" onPress={onClose}>{t('jobDetail.close')}</Button>
    </header>
    <JobDetailPanel job={job} stages={stages} logs={logs} />
    {renderExtra && <div className="mt-6 grid gap-4">{renderExtra(job)}</div>}
  </section>
}
