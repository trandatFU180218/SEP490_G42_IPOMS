import { Button } from '@heroui/react'
import { ChevronDown, ChevronRight, CircleAlert, PackageCheck, Package, ShieldCheck } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DateInput } from '@/components/common/DateInput'
import { FilterSelect } from '@/components/common/FilterSelect'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { StatStrip, StatTile } from '@/components/common/StatStrip'
import { FilterBar } from '@/components/common/Toolbar'
import { isMockedDomain } from '@/constants/config'
import { factoryToday } from '@/constants/dateRules'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { notify } from '@/services/feedbackStore'
import type { ProductionFigures, ProductionStatisticsFilter } from '@/types/report'
import { formatDate } from '@/utils/format'
import { ChangeHint } from '../components/DashboardParts'
import { Banner, LoadError, TabLoading } from '../components/DashboardStates'
import { CompareCell, ProductionSourcesModal, QcProductivity, type SourceDrill } from '../components/ProductionStatsParts'
import { dashboardRangeError } from '../constants/dashboardPolicy'
import {
  FIGURE_METRIC, MAIN_STAGE_CODES, STATS_COMPARISONS, STATS_PERIODS, figureValue, formatFigure, isRate, statsComparisonRange, statsPeriodRange,
  type FigureKey, type StatsComparison, type StatsPeriod,
} from '../constants/productionStatsPolicy'
import { useExportProductionStatistics, useProductionStatistics, useStatisticsStages } from '../hooks/useProductionStatistics'

const ALL = 'ALL'
interface Draft { period: StatsPeriod; from: string; to: string; comparison: StatsComparison; stageId: string; employeeId: string }
const INITIAL: Draft = { period: 'MONTH', from: '', to: '', comparison: 'PREVIOUS', stageId: ALL, employeeId: ALL }
const SORTS = ['name', 'lenses', 'yield', 'defectRate', 'remakes', 'fastScans'] as const
type Sort = (typeof SORTS)[number]
/** Columns per worker × stage (5 stages): output, NG and defect rate (STOPPED executions count for NG only), Remake, yield, time, fast. */
const FIGURES: FigureKey[] = ['lenses', 'batches', 'ngQty', 'defectRate', 'remakes', 'yield', 'time', 'fastScans']

/** One table row: an employee, or one of its stages when the employee is expanded. */
interface Row {
  key: string; employeeId: number; stageId?: number; label: string; code?: string; unit?: 'LENS' | 'BATCH'
  current: ProductionFigures; previous: ProductionFigures; stageCount: number
}

function filterOf(draft: Draft, today: string): { filter: ProductionStatisticsFilter; error: string | null } {
  const range = draft.period === 'CUSTOM' ? { from: draft.from, to: draft.to } : statsPeriodRange(draft.period, today)
  const error = draft.period === 'CUSTOM' ? dashboardRangeError(range) : null
  const compare = error ? range : statsComparisonRange(range, draft.period, draft.comparison)
  return { filter: { from: range.from, to: range.to, compareFrom: compare.from, compareTo: compare.to,
    ...(draft.stageId !== ALL ? { stageId: Number(draft.stageId) } : {}), ...(draft.employeeId !== ALL ? { employeeId: Number(draft.employeeId) } : {}) }, error }
}
const sortValue = (row: Row, sort: Sort) => sort === 'name' ? 0 : figureValue(row.current, sort) ?? -1

/**
 * View Production Statistics (AC-13 bản 15; UC-AC-14 cũ), Accountant and Director: per employee and each of the 5 production
 * stages (QC is not a stage), output of FINISHED executions in the stage unit (lenses, or batches for Hard Coat / AR Coat),
 * NG of every execution and the defect rate (chốt 17/11), Remake separately, first-pass QC yield, actual time against
 * standard and fast scans; "tròng sản xuất" = lenses that passed QC2; QC productivity from qc_inspection. A period is
 * compared with the previous period or the same period last year (GBR-AC-12). Default: previous month vs the month before.
 * Clicking a figure lists the source stage records (step 6.1).
 * Export Excel (AC-12): the applied filters, disabled while there is no result (step 5.1) or the report domain is mocked.
 */
export function ProductionStatisticsPage() {
  const { t } = useTranslation('reports'); const { t: tp } = useTranslation('production'); const errorMessage = useApiErrorMessage()
  const exportStats = useExportProductionStatistics()
  const today = factoryToday()
  const [draft, setDraft] = useState<Draft>(INITIAL)
  const [applied, setApplied] = useState<Draft>(INITIAL)
  const [expanded, setExpanded] = useState<number[]>([])
  const [sort, setSort] = useState<Sort>('lenses')
  const [drill, setDrill] = useState<SourceDrill | null>(null)
  const { filter, error } = filterOf(applied, today)
  const draftCheck = filterOf(draft, today)
  const query = useProductionStatistics(filter, !error)
  // Employee options: everyone with records in the period, whatever stage / employee is selected.
  const everyone = useProductionStatistics({ ...filter, stageId: undefined, employeeId: undefined }, !error)
  const stages = (useStatisticsStages().data ?? []).filter(stage => (MAIN_STAGE_CODES as readonly string[]).includes(stage.stageCode))
    .sort((a, b) => a.seqNo - b.seqNo)
  const data = query.data
  const hasComparison = !!data?.comparisonHasData
  const dirty = JSON.stringify(draft) !== JSON.stringify(applied)
  const patch = (value: Partial<Draft>) => setDraft(current => ({ ...current, ...value }))
  const stageName = (code: string, name: string) => tp(`stages.${code}`, { defaultValue: name })
  const figureLabel = (figure: FigureKey) => t(`productionStats.figures.${figure}`)
  const open = (figure: FigureKey, title: string, employeeId?: number, stageId?: number) =>
    setDrill({ title: `${figureLabel(figure)} · ${title}`, metric: FIGURE_METRIC[figure], employeeId: employeeId ?? filter.employeeId, stageId: stageId ?? filter.stageId })

  const rows: Row[] = (() => {
    const employees = [...(data?.employees ?? [])].sort((a, b) => sort === 'name' ? a.name.localeCompare(b.name, 'vi')
      : sortValue({ current: b.current } as Row, sort) - sortValue({ current: a.current } as Row, sort))
    return employees.flatMap(employee => [
      { key: `e${employee.employeeId}`, employeeId: employee.employeeId, label: employee.name, code: employee.employeeCode,
        current: employee.current, previous: employee.previous, stageCount: employee.stages.length },
      ...(expanded.includes(employee.employeeId) ? employee.stages.map(stage => ({
        key: `e${employee.employeeId}s${stage.stage.id}`, employeeId: employee.employeeId, stageId: stage.stage.id,
        label: `${stage.stage.seqNo}. ${stageName(stage.stage.stageCode, stage.stage.stageName)}`, unit: stage.unit,
        current: stage.current, previous: stage.previous, stageCount: 0,
      })) : []),
    ])
  })()

  const toggle = (id: number) => setExpanded(current => current.includes(id) ? current.filter(item => item !== id) : [...current, id])
  const columns: DataTableColumn<Row>[] = [
    { key: 'who', header: t('productionStats.columns.employee'), wrap: true, cell: row => row.stageId === undefined
      ? <button type="button" className="inline-flex items-start gap-1.5 text-left" aria-expanded={expanded.includes(row.employeeId)}
        aria-label={t(expanded.includes(row.employeeId) ? 'productionStats.collapse' : 'productionStats.expand', { name: row.label })} onClick={() => toggle(row.employeeId)}>
        {expanded.includes(row.employeeId) ? <ChevronDown className="mt-0.5 size-4 shrink-0" aria-hidden="true" /> : <ChevronRight className="mt-0.5 size-4 shrink-0" aria-hidden="true" />}
        <span className="grid"><span className="font-semibold text-foreground">{row.label}</span>
          <small className="text-xs text-muted-foreground">{t('productionStats.employeeMeta', { code: row.code, count: row.stageCount })}</small></span>
      </button>
      : <span className="grid pl-6"><span>{row.label}</span><small className="text-xs text-muted-foreground">{t(`productionStats.unit.${row.unit}`)}</small></span> },
    ...FIGURES.filter(figure => figure !== 'batches').map(figure => ({
      key: figure, header: figure === 'lenses' ? t('productionStats.columns.output') : figureLabel(figure), className: 'text-right',
      cell: (row: Row) => {
        // Output in the unit of the stage; the employee row shows lenses and, below, batches.
        const key: FigureKey = figure === 'lenses' && row.unit === 'BATCH' ? 'batches' : figure
        const title = row.stageId === undefined ? row.label : `${rows.find(item => item.key === `e${row.employeeId}`)?.label ?? ''} · ${row.label}`
        return <div className="grid gap-1">
          <CompareCell figure={key} current={row.current} previous={row.previous} hasComparison={hasComparison} label={figureLabel(key)}
            onOpen={() => open(key, title, row.employeeId, row.stageId)} />
          {figure === 'lenses' && row.stageId === undefined && row.current.batches + row.previous.batches > 0
            && <CompareCell figure="batches" current={row.current} previous={row.previous} hasComparison={hasComparison} label={figureLabel('batches')}
              onOpen={() => open('batches', title, row.employeeId)} />}
        </div>
      },
    })),
  ]
  const empty = !!data && data.employees.length === 0
  const totalTitle = t('productionStats.allEmployees')

  return <>
    <PageHeader title={t('productionStats.title')} description={t('productionStats.description')} actions={<Button variant="outline" isPending={exportStats.isPending}
      isDisabled={!data || empty || !!error || isMockedDomain('report')}
      onPress={() => exportStats.mutate({ ...filter, periodType: applied.period, comparisonType: applied.comparison }, { onError: failure => notify('danger', errorMessage(failure)) })}>{t('dashboard.export')}</Button>} />
    <FilterBar label={t('productionStats.filters')} className="items-start">
      <FilterSelect label={t('dashboard.period')} value={draft.period} className="sm:w-44" onChange={value => patch({ period: value as StatsPeriod })}
        options={STATS_PERIODS.map(id => ({ id, label: t(`productionStats.periods.${id}`) }))} />
      {draft.period === 'CUSTOM' && <>
        <DateInput compactLabel label={t('dashboard.from')} value={draft.from} max={draft.to || undefined} onChange={from => patch({ from })} />
        <DateInput compactLabel label={t('dashboard.to')} value={draft.to} min={draft.from || undefined} isInvalid={!!draftCheck.error}
          errorMessage={draftCheck.error ? t(draftCheck.error) : undefined} onChange={to => patch({ to })} />
      </>}
      <FilterSelect label={t('dashboard.comparison')} value={draft.comparison} className="sm:w-52" onChange={value => patch({ comparison: value as StatsComparison })}
        options={STATS_COMPARISONS.map(id => ({ id, label: t(`productionStats.comparisons.${id}`) }))} />
      <FilterSelect label={t('productionStats.stage')} value={draft.stageId} className="sm:w-48" onChange={stageId => patch({ stageId })}
        options={[{ id: ALL, label: t('productionStats.allStages') }, ...stages.map(stage => ({ id: String(stage.id), label: `${stage.seqNo}. ${stageName(stage.stageCode, stage.stageName)}` }))]} />
      <FilterSelect label={t('productionStats.employee')} value={draft.employeeId} className="sm:w-52" onChange={employeeId => patch({ employeeId })}
        options={[{ id: ALL, label: totalTitle }, ...(everyone.data?.employees ?? []).map(row => ({ id: String(row.employeeId), label: `${row.name} (${row.employeeCode})` }))]} />
      <Button variant="primary" isDisabled={!dirty || !!draftCheck.error} onPress={() => { setApplied(draft); setExpanded([]) }}>{t('productionStats.view')}</Button>
      {(dirty || JSON.stringify(applied) !== JSON.stringify(INITIAL)) && <Button variant="ghost" onPress={() => { setDraft(INITIAL); setApplied(INITIAL) }}>{t('dashboard.reset')}</Button>}
    </FilterBar>
    <p className="text-sm text-muted-foreground">{error ? t('dashboard.validation.fix')
      : t('dashboard.periodSummary', { from: formatDate(filter.from), to: formatDate(filter.to), compareFrom: formatDate(filter.compareFrom), compareTo: formatDate(filter.compareTo) })}</p>

    {query.isLoading && <TabLoading />}
    {query.isError && <LoadError onRetry={() => void query.refetch()} />}
    {empty && <Banner status="accent" message={t('productionStats.noData')} />}
    {data && !empty && <>
      {!hasComparison && <Banner status="accent" message={t('productionStats.noComparison', { period: `${formatDate(data.comparison.from)} – ${formatDate(data.comparison.to)}` })} />}
      <StatStrip label={t('productionStats.summary')}>
        {(['produced', 'lenses', 'yield', 'defectRate'] as const).map(figure => {
          const value = { current: figureValue(data.totals.current, figure) ?? 0, previous: figureValue(data.totals.previous, figure) ?? 0 }
          const Icon = { produced: PackageCheck, lenses: Package, yield: ShieldCheck, defectRate: CircleAlert }[figure]
          return <StatTile key={figure} label={t(`productionStats.tiles.${figure}`)} icon={Icon} value={formatFigure(figure, figureValue(data.totals.current, figure))}
            hint={<ChangeHint value={value} kind={isRate(figure) ? 'rate' : 'count'} hasComparison={hasComparison} format={number => formatFigure(figure, number)} />}
            onPress={() => open(figure, totalTitle)} />
        })}
      </StatStrip>
      <Section title={t('productionStats.tableTitle')} description={t('productionStats.tableHint')} flush
        actions={<FilterSelect label={t('productionStats.sort')} value={sort} className="sm:w-52" onChange={value => setSort(value as Sort)}
          options={SORTS.map(id => ({ id, label: t(`productionStats.sorts.${id}`) }))} />}>
        <DataTable columns={columns} data={rows} getRowKey={row => row.key} isLoading={query.isFetching && !query.isLoading} label={t('productionStats.tableTitle')}
          emptyText={t('productionStats.noData')} />
      </Section>
      <QcProductivity rows={data.qcInspectors} hasComparison={hasComparison} />
    </>}
    <ProductionSourcesModal drill={drill} range={{ from: filter.from, to: filter.to }} onClose={() => setDrill(null)} />
  </>
}
