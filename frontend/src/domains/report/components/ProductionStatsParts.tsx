import { ArrowDownRight, ArrowUpRight, Minus } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { Pagination } from '@/components/common/Pagination'
import { StatusBadge } from '@/components/common/StatusBadge'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { Section } from '@/components/common/Section'
import type { ProductionFigures, ProductionMetric, ProductionSourceFilter, ProductionSourceRow, QcFigures, QcInspectorStatistics } from '@/types/report'
import { formatDate, formatNumber, formatPercent } from '@/utils/format'
import { compareValues, type ChangeKind } from '../constants/dashboardPolicy'
import { figureValue, formatFigure, isRate, type FigureKey } from '../constants/productionStatsPolicy'
import { useProductionSources } from '../hooks/useProductionStatistics'
import { DateTime } from '@/components/common/DateTime'

/**
 * Value of the period, then the comparison value, difference and % change (GBR-AC-12). A comparison of 0 shows "New";
 * rates show the difference in points. The value is a button when it opens the source records (AC-13 step 6.1).
 */
export function CompareCell({ figure, current, previous, hasComparison, onOpen, label }: {
  figure: FigureKey; current: ProductionFigures; previous: ProductionFigures; hasComparison: boolean; onOpen?: () => void; label: string
}) {
  const { t } = useTranslation('reports')
  const now = figureValue(current, figure); const before = figureValue(previous, figure)
  const kind: ChangeKind = isRate(figure) ? 'rate' : 'count'
  const change = now === null || before === null ? null : compareValues(now, before, kind)
  // Rates are shown to 1 decimal: a difference that rounds to 0 is "no change" (never "-0").
  const difference = change ? (kind === 'rate' ? Math.round(change.difference * 10) / 10 : change.difference) || 0 : 0
  const Icon = difference > 0 && change?.label !== 'NEW' ? ArrowUpRight : difference < 0 ? ArrowDownRight : Minus
  const changeText = !change ? '–' : change.label === 'NEW' ? t('dashboard.change.new') : change.label === 'NONE' ? '–'
    : `${difference > 0 ? '+' : ''}${kind === 'rate' ? t('dashboard.change.points', { value: formatNumber(difference) })
      : `${formatNumber(difference)} (${difference > 0 ? '+' : ''}${formatPercent(change.percent, 1)})`}`
  const value = <span className="font-semibold tabular-nums text-foreground">{formatFigure(figure, now)}</span>
  return <div className="grid justify-items-end gap-0.5 text-right">
    {onOpen && now !== null && now !== 0
      ? <button type="button" className="order-code--link tabular-nums" aria-label={t('productionStats.openSources', { figure: label })} onClick={onOpen}>{value}</button>
      : value}
    {hasComparison
      ? <small className="inline-flex flex-wrap justify-end gap-1 text-xs text-muted-foreground tabular-nums">
        <span>{formatFigure(figure, before)}</span>
        <span className="inline-flex items-center gap-0.5 font-semibold text-foreground"><Icon className="size-3" aria-hidden="true" />{changeText}</span>
      </small>
      : <small className="text-xs text-muted-foreground">{t('dashboard.change.noComparison')}</small>}
  </div>
}

/** What the user clicked; the modal lists the stage records of the same period and filters. */
export interface SourceDrill { title: string; metric: ProductionMetric; employeeId?: number; stageId?: number }

/** AC-13 step 6.1: JOB number, order code, stage, employee, start and finish, quantity and QC result. */
export function ProductionSourcesModal({ drill, range, onClose }: { drill: SourceDrill | null; range: { from: string; to: string }; onClose: () => void }) {
  const { t } = useTranslation('reports'); const { t: tp } = useTranslation('production'); const errorMessage = useApiErrorMessage()
  const [page, setPage] = useState(0)
  const filter: ProductionSourceFilter | null = drill ? { ...range, metric: drill.metric, employeeId: drill.employeeId, stageId: drill.stageId, page, size: 20 } : null
  const query = useProductionSources(filter)
  const columns: DataTableColumn<ProductionSourceRow>[] = [
    { key: 'job', header: t('productionStats.sources.job'), cell: row => <span className="font-semibold tabular-nums">{row.jobNo}</span> },
    { key: 'order', header: t('productionStats.sources.order'), cell: row => <span className="order-code tabular-nums">{row.orderCode}</span> },
    { key: 'stage', header: t('productionStats.sources.stage'), wrap: true, cell: row => <div className="grid">
      <span>{tp(`stages.${row.stage.stageCode}`, { defaultValue: row.stage.stageName })}</span>
      {row.batchCode && <small className="text-xs text-muted-foreground tabular-nums">{t('productionStats.sources.batch', { code: row.batchCode })}</small>}
    </div> },
    { key: 'employee', header: t('productionStats.sources.employee'), cell: row => row.employeeName },
    { key: 'time', header: t('productionStats.sources.time'), wrap: true, cell: row => <div className="grid tabular-nums">
      <span><DateTime value={row.startedAt} /></span><small className="text-xs text-muted-foreground"><DateTime value={row.finishedAt} /></small>
    </div> },
    { key: 'minutes', header: t('productionStats.sources.minutes'), className: 'text-right', cell: row => <span className="tabular-nums">
      {t('productionStats.sources.minutesValue', { actual: formatNumber(row.actualMinutes), standard: formatNumber(row.standardMinutes) })}</span> },
    { key: 'quantity', header: t('productionStats.sources.quantity'), className: 'text-right', cell: row => <span className="tabular-nums">{row.quantity}</span> },
    { key: 'qc', header: t('productionStats.sources.qc'), cell: row => row.qcResult
      ? <StatusBadge tone={row.qcResult === 'PASS' ? 'success' : 'danger'}>{t(`productionStats.sources.qcResult.${row.qcResult}`)}</StatusBadge> : '-' },
    { key: 'flags', header: t('productionStats.sources.flags'), wrap: true, cell: row => <span className="inline-flex flex-wrap gap-1">
      {row.status === 'STOPPED' && <StatusBadge tone="danger">{t('productionStats.sources.stopped', { count: row.ngQty ?? 0 })}</StatusBadge>}
      {row.outputGroup !== 'ORIGINAL' && <StatusBadge tone="warning">{t(`productionStats.sources.group.${row.outputGroup}`)}</StatusBadge>}
      {row.fast && <StatusBadge tone="danger">{t('productionStats.sources.fast')}</StatusBadge>}
      {row.outputGroup === 'ORIGINAL' && !row.fast && row.status !== 'STOPPED' && '-'}
    </span> },
  ]
  return <AppModal open={!!drill} onClose={() => { setPage(0); onClose() }} title={drill?.title ?? ''} size="lg">
    <p className="mb-3 text-sm text-muted-foreground">{t('productionStats.sources.hint', { from: formatDate(range.from), to: formatDate(range.to) })}</p>
    {query.error && <FeedbackNotice status="danger" message={errorMessage(query.error)} />}
    <DataTable columns={columns} data={query.data?.content} getRowKey={row => row.id} isLoading={query.isLoading || query.isFetching} label={drill?.title}
      emptyText={t('dashboard.noData')} />
    {query.data && <Pagination page={query.data.page} totalPages={query.data.totalPages} totalElements={query.data.totalElements} onPageChange={setPage} />}
  </AppModal>
}

const QC_FIGURES: (keyof QcFigures)[] = ['qc1', 'qc2', 'passed', 'failed']

/** QC productivity (qc_inspection, one row per lens and checkpoint): inspections at QC1 / QC2, passed and failed, by inspector. */
export function QcProductivity({ rows, hasComparison }: { rows: readonly QcInspectorStatistics[]; hasComparison: boolean }) {
  const { t } = useTranslation('reports')
  const columns: DataTableColumn<QcInspectorStatistics>[] = [
    { key: 'who', header: t('productionStats.qc.inspector'), cell: row => <span className="grid"><span className="font-semibold text-foreground">{row.name}</span>
      <small className="text-xs text-muted-foreground">{row.employeeCode}</small></span> },
    ...QC_FIGURES.map(figure => ({
      key: figure, header: t(`productionStats.qc.${figure}`), className: 'text-right',
      cell: (row: QcInspectorStatistics) => <span className="grid justify-items-end tabular-nums">
        <span className="font-semibold text-foreground">{formatNumber(row.current[figure])}</span>
        {hasComparison && <small className="text-xs text-muted-foreground">{formatNumber(row.previous[figure])}</small>}
      </span>,
    })),
  ]
  return <Section title={t('productionStats.qc.title')} description={t('productionStats.qc.hint')} flush>
    <DataTable columns={columns} data={[...rows]} getRowKey={row => row.employeeId} label={t('productionStats.qc.title')} emptyText={t('productionStats.noData')} />
  </Section>
}
