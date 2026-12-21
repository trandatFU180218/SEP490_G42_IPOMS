import { Button } from '@heroui/react'
import { useMutation } from '@tanstack/react-query'
import { ArrowDownRight, ArrowUpRight, Download, Minus, Table2 } from 'lucide-react'
import { useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { Pagination } from '@/components/common/Pagination'
import { Section } from '@/components/common/Section'
import { StatTile } from '@/components/common/StatStrip'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import type { Compared, DashboardFilter, DashboardSourceFilter, DashboardSourceRow } from '@/types/dashboard'
import { useAuth } from '@/hooks/useAuth'
import { notify } from '@/services/feedbackStore'
import { dashboardApi } from '../api/dashboardApi'
import { formatCurrency, formatDate, formatDiopter, formatNumber, formatPercent } from '@/utils/format'
import { compareValues, HEAT_RAMP, visibleRate, type ChangeKind } from '../constants/dashboardPolicy'
import { useDashboardSources } from '../hooks/useDashboard'

/** What the user clicked: opens the drill-down with the source records (same period and filters). */
export interface Drill {
  metric: string
  key?: string
  title: string
  /** Set when the figure counts orders: the list has one row per eye, so its heading gives both counts. */
  orders?: number
}

/** "So với kỳ trước: 1.234 · ▲ 12,3%" (GBR-DR-02): New when the comparison is 0, "–" when both are 0, points for a rate. */
export function ChangeHint({ value, kind = 'count', format, hasComparison }: { value: Compared; kind?: ChangeKind; format: (n: number) => string; hasComparison: boolean }) {
  const { t } = useTranslation('reports')
  if (!hasComparison) return <span>{t('dashboard.change.noComparison')}</span>
  const change = compareValues(value.current, value.previous, kind)
  const Icon = change.label === 'UP' ? ArrowUpRight : change.label === 'DOWN' ? ArrowDownRight : Minus
  const text = change.label === 'NEW' ? t('dashboard.change.new') : change.label === 'NONE' ? '–'
    : kind === 'rate' ? t('dashboard.change.points', { value: `${change.difference > 0 ? '+' : ''}${formatNumber(Math.round(change.difference * 10) / 10)}` })
      : `${change.difference > 0 ? '+' : ''}${formatPercent(change.percent, 1)}`
  return <span className="inline-flex flex-wrap items-center gap-1">
    <span>{t('dashboard.change.previous', { value: format(value.previous) })}</span>
    <span className="inline-flex items-center gap-0.5 font-semibold text-foreground"><Icon className="size-3.5" aria-hidden="true" />{text}</span>
  </span>
}

/** A figure tile with its comparison; clicking opens the source records (UC-DR-01 6.1). */
export function KpiTile({ label, value, kind, format, hasComparison, onPress, display }: {
  label: string; value: Compared; kind?: ChangeKind; format: (n: number) => string; hasComparison: boolean; onPress?: () => void; display?: string
}) {
  return <StatTile label={label} value={display ?? format(value.current)} hint={<ChangeHint value={value} kind={kind} format={format} hasComparison={hasComparison} />} onPress={onPress} />
}

export function ExportButton({ screen, filter, metric }: {
  screen: DashboardSourceFilter['screen']; filter: DashboardFilter; metric: string
}) {
  const { t } = useTranslation('reports')
  const { user } = useAuth()
  const errorMessage = useApiErrorMessage()
  const run = useMutation({
    mutationFn: () => dashboardApi.exportSelection(screen, filter, metric),
    onSuccess: ({ blob, fileName }) => {
      const url = URL.createObjectURL(blob)
      const link = document.createElement('a')
      link.href = url
      link.download = fileName
      link.click()
      setTimeout(() => URL.revokeObjectURL(url), 0)
    },
    onError: error => { notify('danger', errorMessage(error)) },
  })
  if (!user?.roles.includes('DIRECTOR')) return null
  return <Button size="sm" variant="outline" isPending={run.isPending}
    onPress={() => run.mutate()}><Download className="size-4" aria-hidden="true" />{t('dashboard.export')}</Button>
}

/** A chart panel with export and a table view (relief for colour / hover: every figure is also in the table). */
export function ChartCard({ title, description, chart, table, empty, actions }: {
  title: string; description?: string; chart: ReactNode; table?: ReactNode; empty?: boolean; actions?: ReactNode
}) {
  const { t } = useTranslation('reports')
  const [showTable, setShowTable] = useState(false)
  return <Section title={title} description={description} actions={<>
    {actions}
    {table && !empty && <Button size="sm" variant="ghost" aria-pressed={showTable} onPress={() => setShowTable(value => !value)}>
      <Table2 className="size-4" aria-hidden="true" />{showTable ? t('dashboard.showChart') : t('dashboard.showTable')}</Button>}
  </>}>
    {empty ? <p className="py-6 text-center text-sm text-muted-foreground">{t('dashboard.noData')}</p> : showTable ? table : chart}
  </Section>
}

/** Rate cell: the rate when the sample is large enough, otherwise only the lens count (GBR-DR-04). */
export function RateText({ defects, lenses, minSample }: { defects: number; lenses: number; minSample: number }) {
  const { t } = useTranslation('reports')
  const rate = visibleRate(defects, lenses, minSample)
  return rate === null ? <span className="text-muted-foreground">{t('dashboard.smallSample', { count: lenses })}</span> : <span className="tabular-nums">{formatPercent(rate, 1)}</span>
}

/**
 * Heat map as a CSS grid (sequential blue, light → dark by defect rate); each cell shows the rate and the lens count, or the
 * count only below the minimum sample. Cells are buttons: click / Enter opens the defective lenses of that cell.
 */
export function HeatMap({ xLabel, yLabel, xValues, yValues, cell, maxRate, minSample, onSelect, unit = 'rate', xName = value => value, yName = value => value }: {
  xLabel: string; yLabel: string; xValues: string[]; yValues: string[]; cell: (x: string, y: string) => { count: number; defects?: number } | undefined
  maxRate?: number; minSample: number; onSelect?: (x: string, y: string) => void; unit?: 'rate' | 'count'
  /** Shown names of the values; the cells and onSelect keep the values. */
  xName?: (x: string) => string; yName?: (y: string) => string
}) {
  const { t } = useTranslation('reports')
  const values = xValues.flatMap(x => yValues.map(y => cell(x, y)?.count ?? 0))
  const maxCount = Math.max(1, ...values)
  const level = (ratio: number) => Math.min(HEAT_RAMP.length - 1, Math.floor(ratio * HEAT_RAMP.length))
  return <div className="overflow-x-auto">
    <table className="w-full border-separate text-sm" style={{ borderSpacing: 2 }}>
      <caption className="sr-only">{`${yLabel} × ${xLabel}`}</caption>
      <thead><tr><th scope="col" className="p-2 text-left text-xs font-semibold uppercase text-muted-foreground">{yLabel} \ {xLabel}</th>
        {xValues.map(x => <th key={x} scope="col" className="p-2 text-center text-xs font-semibold text-muted-foreground">{xName(x)}</th>)}</tr></thead>
      <tbody>{yValues.map(y => <tr key={y}><th scope="row" className="whitespace-nowrap p-2 text-left text-xs font-semibold text-muted-foreground">{yName(y)}</th>
        {xValues.map(x => {
          const data = cell(x, y)
          if (!data || data.count === 0) return <td key={x} className="rounded-[4px] bg-background p-2 text-center text-muted-foreground">-</td>
          const rate = unit === 'rate' ? visibleRate(data.defects ?? 0, data.count, minSample) : null
          const step = unit === 'rate' ? (rate === null ? -1 : level(rate / Math.max(1, maxRate ?? 20))) : level(data.count / maxCount)
          const label = unit === 'rate' ? (rate === null ? t('dashboard.smallSample', { count: data.count }) : `${formatPercent(rate, 1)} · ${formatNumber(data.count)}`) : formatNumber(data.count)
          return <td key={x} className="p-0">
            <button type="button" disabled={!onSelect} onClick={() => onSelect?.(x, y)} aria-label={`${yName(y)} × ${xName(x)}: ${label}`}
              className="h-full min-h-11 w-full rounded-[4px] p-2 text-center tabular-nums outline-offset-2 focus-visible:outline-2"
              style={{ background: step < 0 ? 'var(--background)' : HEAT_RAMP[step], color: step >= 3 ? '#ffffff' : 'var(--foreground)' }}>{label}</button>
          </td>
        })}</tr>)}</tbody>
    </table>
    <p className="mt-2 text-xs text-muted-foreground">{unit === 'rate' ? t('dashboard.heatLegendRate', { min: minSample }) : t('dashboard.heatLegendCount')}</p>
  </div>
}

/** Source records of a figure (orders / JOBs), filtered by the same period (drill-down). */
export function DrillDownModal({ drill, base, onClose }: { drill: Drill | null; base: Omit<DashboardSourceFilter, 'metric' | 'key' | 'page' | 'size'>; onClose: () => void }) {
  const { t } = useTranslation('reports'); const errorMessage = useApiErrorMessage()
  const [page, setPage] = useState(0)
  const query = useDashboardSources(drill ? { ...base, metric: drill.metric, key: drill.key, page, size: 20 } : null)
  const blanks = base.screen === 'blanks'; const technical = base.screen === 'rx-technical'
  const columns: DataTableColumn<DashboardSourceRow>[] = [
    { key: 'date', header: t('dashboard.sources.date'), cell: row => <span className="tabular-nums">{formatDate(row.date)}</span> },
    { key: 'order', header: t('dashboard.sources.order'), cell: row => <span className="order-code tabular-nums">{row.orderCode}</span> },
    { key: 'job', header: t('dashboard.sources.job'), cell: row => <span className="tabular-nums">{row.jobNo ?? '-'}</span> },
    { key: 'dealer', header: t('dashboard.sources.dealer'), cell: row => <span className="tabular-nums">{row.dealerCode}</span> },
    { key: 'product', header: t('dashboard.sources.product'), cell: row => row.product },
    ...(blanks ? [
      { key: 'blank', header: t('dashboard.sources.blank'), cell: (row: DashboardSourceRow) => <span className="tabular-nums">{row.blankCode ?? '-'}</span> },
      { key: 'attrs', header: t('dashboard.sources.blankAttrs'), cell: (row: DashboardSourceRow) => <span className="tabular-nums">{[row.index, row.base != null ? `B${row.base}` : null, row.dia, row.add != null ? `+${row.add.toFixed(2)}` : null, row.brand].filter(Boolean).join(' · ')}</span> },
    ] : [
      { key: 'eye', header: t('dashboard.sources.eye'), cell: (row: DashboardSourceRow) => row.eye ?? '-' },
      { key: 'rx', header: t('dashboard.sources.rx'), cell: (row: DashboardSourceRow) => <span className="tabular-nums">{`${formatDiopter(row.sph)} / ${formatDiopter(row.cyl)}${row.axis != null ? ` × ${row.axis}` : ''}${row.add != null ? ` · ADD ${formatDiopter(row.add)}` : ''}`}</span> },
    ]),
    ...(technical ? [
      { key: 'prism', header: t('dashboard.sources.prism'), cell: (row: DashboardSourceRow) => row.prism ?? '-' },
      { key: 'services', header: t('dashboard.sources.services'), wrap: true, cell: (row: DashboardSourceRow) => row.services.join(', ') || '-' },
    ] : [
      { key: 'defect', header: t('dashboard.sources.defect'), wrap: true, cell: (row: DashboardSourceRow) => row.defectGroup ? `${row.defectGroup}${row.detectionStage ? ` · ${row.detectionStage}` : ''}` : '-' },
      { key: 'disposition', header: t('dashboard.sources.disposition'), cell: (row: DashboardSourceRow) => row.disposition ? t(`dashboard.disposition.${row.disposition}`) : '-' },
    ]),
    ...(base.screen === 'overview' || base.screen === 'products' ? [{ key: 'amount', header: t('dashboard.sources.amount'), className: 'text-right',
      cell: (row: DashboardSourceRow) => <span className="tabular-nums">{formatCurrency(row.amount)}</span> }] : []),
  ]
  return <AppModal open={!!drill} onClose={() => { setPage(0); onClose() }} title={drill?.title ?? ''} size="lg">
    <p className="mb-3 text-sm text-muted-foreground">{t('dashboard.sources.hint', { from: formatDate(base.from), to: formatDate(base.to) })}</p>
    {drill?.orders !== undefined && query.data && <p className="mb-3 text-sm font-semibold">{t('dashboard.sources.ordersAndEyes', {
      orders: formatNumber(drill.orders), eyes: formatNumber(query.data.totalElements) })}</p>}
    {query.error && <FeedbackNotice status="danger" message={errorMessage(query.error)} />}
    <DataTable columns={columns} data={query.data?.content} getRowKey={row => row.id} isLoading={query.isLoading || query.isFetching} label={drill?.title} emptyText={t('dashboard.noData')} />
    {query.data && <Pagination page={query.data.page} totalPages={query.data.totalPages} totalElements={query.data.totalElements} onPageChange={setPage} />}
  </AppModal>
}

/** Simple accessible table for the "table view" of a chart. */
export function FigureTable<T>({ columns, rows, label }: { columns: DataTableColumn<T>[]; rows: T[]; label: string }) {
  return <DataTable columns={columns} data={rows} getRowKey={(row, index) => `${JSON.stringify(row)}#${index}`} label={label} />
}
