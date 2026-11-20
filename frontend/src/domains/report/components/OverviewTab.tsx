import { useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Bar, BarChart, CartesianGrid, LabelList, Legend, Line, LineChart, ReferenceLine, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import { Section } from '@/components/common/Section'
import { StatStrip } from '@/components/common/StatStrip'
import type { DashboardFilter, DashboardOverviewResponse } from '@/types/dashboard'
import { formatCurrency, formatNumber, formatPercent } from '@/utils/format'
import { AXIS, DASHBOARD_LENS_GROUPS, GRID, isAlert, LENS_GROUP_COLOR, monthLabel, paretoRows, SERIES_COLOR, TARGET_COLOR, TOOLTIP, visibleRate } from '../constants/dashboardPolicy'
import { useDashboardOverview } from '../hooks/useDashboard'
import { ExportButton, ChartCard, DrillDownModal, FigureTable, KpiTile, RateText, type Drill } from './DashboardParts'
import { ComparisonBanner, LoadError, TabLoading } from './DashboardStates'

/** Overview (UC-DR-01, GBR-DR-03 / 04): tiles, defect trend vs target, output by lens group, Pareto, revenue by design, alerts. */
export function OverviewTab({ filter, enabled }: { filter: DashboardFilter; enabled: boolean }) {
  const query = useDashboardOverview(filter, enabled)
  const [drill, setDrill] = useState<Drill | null>(null)
  const data = query.data
  if (query.error) return <LoadError onRetry={() => void query.refetch()} />
  if (!data) return <TabLoading />
  return <OverviewContent filter={filter} data={data} onDrill={setDrill} drillModal={<DrillDownModal drill={drill} base={{ screen: 'overview', ...range(filter) }} onClose={() => setDrill(null)} />} />
}
const range = (filter: DashboardFilter) => ({ from: filter.from, to: filter.to, ...(filter.lensGroup ? { lensGroup: filter.lensGroup } : {}) })

function OverviewContent({ data, filter, onDrill, drillModal }: { filter: DashboardFilter; data: DashboardOverviewResponse; onDrill: (drill: Drill) => void; drillModal: ReactNode }) {
  const { t } = useTranslation('reports')
  const { tiles, thresholds } = data; const has = data.comparisonHasData
  const rate = (defects: number, lenses: number) => (lenses ? Math.round((defects / lenses) * 1000) / 10 : 0)
  const avg = (revenue: number, pairs: number) => (pairs ? Math.round(revenue / pairs) : 0)
  const trend = data.defectTrend.map(row => ({ ...row, label: monthLabel(row.month), rate: visibleRate(row.defects, row.lenses, thresholds.minSample) }))
  const output = data.outputByGroup.map(row => ({ ...row, label: monthLabel(row.month) }))
  const pareto = paretoRows(data.defectGroups)
  const groupName = (id: string) => t(`dashboard.lensGroups.${id}`)
  const empty = tiles.lensesProduced.current === 0
  return <>
    <ComparisonBanner meta={data} />
    <StatStrip label={t('dashboard.tiles.title')}>
      <KpiTile label={t('dashboard.tiles.lensesProduced')} value={tiles.lensesProduced} format={formatNumber} hasComparison={has}
        onPress={() => onDrill({ metric: 'lenses', title: t('dashboard.tiles.lensesProduced') })} />
      <KpiTile label={t('dashboard.tiles.revenue')} value={tiles.revenue} format={formatCurrency} hasComparison={has}
        onPress={() => onDrill({ metric: 'revenue', title: t('dashboard.tiles.revenue') })} />
      <KpiTile label={t('dashboard.tiles.avgPrice')} value={{ current: avg(tiles.revenue.current, tiles.pairsDelivered.current), previous: avg(tiles.revenue.previous, tiles.pairsDelivered.previous) }}
        format={formatCurrency} hasComparison={has} />
      <KpiTile label={t('dashboard.tiles.warranty')} value={tiles.warrantyCases} format={formatNumber} hasComparison={has}
        onPress={() => onDrill({ metric: 'warranty', title: t('dashboard.tiles.warranty') })} />
      <KpiTile label={t('dashboard.tiles.defectRate')} kind="rate" format={value => formatPercent(value, 1)} hasComparison={has}
        value={{ current: rate(tiles.defectiveLenses.current, tiles.lensesProduced.current), previous: rate(tiles.defectiveLenses.previous, tiles.lensesProduced.previous) }}
        onPress={() => onDrill({ metric: 'defects', title: t('dashboard.tiles.defectRate') })} />
    </StatStrip>
    {data.warrantyByResult.length > 0 && <p className="text-sm text-muted-foreground">{t('dashboard.warrantyByResult')}{' '}
      {data.warrantyByResult.map(row => `${t(`dashboard.warrantyResult.${row.key}`)}: ${formatNumber(row.count)}`).join(' · ')}</p>}

    <div className="grid gap-4 xl:grid-cols-2">
      <ChartCard title={t('dashboard.overview.trend')} actions={<ExportButton screen="overview" filter={filter} metric="defectMonth" />} description={t('dashboard.overview.trendHint', { target: thresholds.defectTargetPercent, min: thresholds.minSample })}
        chart={<ResponsiveContainer width="100%" height={260}>
          <LineChart data={trend} margin={{ top: 16, right: 24, bottom: 0, left: 0 }}
            onClick={(state: { activeLabel?: string | number }) => { const row = trend.find(item => item.label === state?.activeLabel); if (row) onDrill({ metric: 'defectMonth', key: row.month, title: t('dashboard.overview.trendDrill', { month: row.label }) }) }}>
            <CartesianGrid {...GRID} />
            <XAxis dataKey="label" {...AXIS} />
            <YAxis {...AXIS} unit="%" width={44} />
            <Tooltip {...TOOLTIP} formatter={(value) => (value == null ? t('dashboard.smallSampleShort') : formatPercent(Number(value), 1))} />
            <ReferenceLine y={thresholds.defectTargetPercent} stroke={TARGET_COLOR} strokeDasharray="4 4"
              label={{ value: t('dashboard.overview.target', { value: thresholds.defectTargetPercent }), position: 'insideTopRight', fill: 'var(--muted-foreground)', fontSize: 12 }} />
            <Line type="monotone" dataKey="rate" name={t('dashboard.tiles.defectRate')} stroke={SERIES_COLOR} strokeWidth={2} dot={{ r: 4 }} activeDot={{ r: 6 }} connectNulls={false} />
          </LineChart>
        </ResponsiveContainer>}
        table={<FigureTable label={t('dashboard.overview.trend')} rows={trend} columns={[
          { key: 'month', header: t('dashboard.month'), cell: row => row.label },
          { key: 'lenses', header: t('dashboard.lenses'), className: 'text-right', cell: row => <span className="tabular-nums">{formatNumber(row.lenses)}</span> },
          { key: 'defects', header: t('dashboard.defects'), className: 'text-right', cell: row => <span className="tabular-nums">{formatNumber(row.defects)}</span> },
          { key: 'rate', header: t('dashboard.rate'), className: 'text-right', cell: row => <RateText defects={row.defects} lenses={row.lenses} minSample={thresholds.minSample} /> },
        ]} />} />

      <ChartCard title={t('dashboard.overview.output')} actions={<ExportButton screen="overview" filter={filter} metric="month" />} description={t('dashboard.overview.outputHint')}
        chart={<ResponsiveContainer width="100%" height={260}>
          <BarChart data={output} margin={{ top: 16, right: 8, bottom: 0, left: 0 }}>
            <CartesianGrid {...GRID} />
            <XAxis dataKey="label" {...AXIS} />
            <YAxis {...AXIS} width={52} tickFormatter={value => formatNumber(Number(value))} />
            <Tooltip {...TOOLTIP} formatter={(value, name) => [formatNumber(Number(value)), name]} />
            <Legend wrapperStyle={{ fontSize: 12 }} />
            {DASHBOARD_LENS_GROUPS.map((group, index) => <Bar key={group} dataKey={group} name={groupName(group)} stackId="output" fill={LENS_GROUP_COLOR[group]}
              stroke="#ffffff" strokeWidth={2} radius={index === DASHBOARD_LENS_GROUPS.length - 1 ? [4, 4, 0, 0] : 0} cursor="pointer"
              onClick={(item: { payload?: { month: string; label: string } }) => item.payload && onDrill({ metric: 'month', key: `${item.payload.month}|${group}`,
                title: t('dashboard.overview.outputDrill', { group: groupName(group), month: item.payload.label }) })} />)}
          </BarChart>
        </ResponsiveContainer>}
        table={<FigureTable label={t('dashboard.overview.output')} rows={output} columns={[
          { key: 'month', header: t('dashboard.month'), cell: row => row.label },
          ...DASHBOARD_LENS_GROUPS.map(group => ({ key: group, header: groupName(group), className: 'text-right', cell: (row: (typeof output)[number]) => <span className="tabular-nums">{formatNumber(row[group])}</span> })),
        ]} />} />

      <ChartCard title={t('dashboard.overview.pareto')} actions={<ExportButton screen="overview" filter={filter} metric="defectGroup" />} description={t('dashboard.overview.paretoHint')} empty={!pareto.length}
        chart={<ResponsiveContainer width="100%" height={280}>
          <BarChart data={pareto} margin={{ top: 24, right: 8, bottom: 0, left: 0 }}>
            <CartesianGrid {...GRID} />
            <XAxis dataKey="name" {...AXIS} interval={0} angle={-20} textAnchor="end" height={56} />
            <YAxis {...AXIS} width={44} allowDecimals={false} />
            <Tooltip {...TOOLTIP} formatter={(value, _name, item) => [`${formatNumber(Number(value))} (${t('dashboard.cumulative')} ${formatPercent((item?.payload as { cumulativePercent?: number } | undefined)?.cumulativePercent, 1)})`, t('dashboard.defects')]} />
            <Bar dataKey="count" name={t('dashboard.defects')} fill={SERIES_COLOR} radius={[4, 4, 0, 0]} cursor="pointer"
              onClick={(item: { payload?: { key: string; name: string } }) => item.payload && onDrill({ metric: 'defectGroup', key: item.payload.key, title: item.payload.name })}>
              <LabelList dataKey="cumulativePercent" position="top" formatter={(value: unknown) => formatPercent(Number(value), 0)} fill="var(--muted-foreground)" fontSize={11} />
            </Bar>
          </BarChart>
        </ResponsiveContainer>}
        table={<FigureTable label={t('dashboard.overview.pareto')} rows={pareto} columns={[
          { key: 'group', header: t('dashboard.defectGroup'), cell: row => row.name },
          { key: 'count', header: t('dashboard.defects'), className: 'text-right', cell: row => <span className="tabular-nums">{formatNumber(row.count)}</span> },
          { key: 'cumulative', header: t('dashboard.cumulative'), className: 'text-right', cell: row => <span className="tabular-nums">{formatPercent(row.cumulativePercent, 1)}</span> },
        ]} />} />

      <ChartCard title={t('dashboard.overview.revenueByDesign')} actions={<ExportButton screen="overview" filter={filter} metric="design" />} empty={!data.revenueByDesign.length}
        chart={<ResponsiveContainer width="100%" height={Math.max(200, data.revenueByDesign.length * 36)}>
          <BarChart data={data.revenueByDesign} layout="vertical" margin={{ top: 4, right: 96, bottom: 0, left: 8 }}>
            <CartesianGrid {...GRID} horizontal={false} vertical />
            <XAxis type="number" {...AXIS} tickFormatter={value => `${formatNumber(Math.round(Number(value) / 1_000_000))}tr`} />
            <YAxis type="category" dataKey="design" {...AXIS} width={112} />
            <Tooltip {...TOOLTIP} formatter={value => [formatCurrency(Number(value)), t('dashboard.revenue')]} />
            <Bar dataKey="revenue" name={t('dashboard.revenue')} fill={SERIES_COLOR} radius={[0, 4, 4, 0]} barSize={18} cursor="pointer"
              onClick={(item: { payload?: { design: string } }) => item.payload && onDrill({ metric: 'design', key: item.payload.design, title: t('dashboard.overview.designDrill', { design: item.payload.design }) })}>
              <LabelList dataKey="revenue" position="right" formatter={(value: unknown) => formatCurrency(Number(value))} fill="var(--foreground)" fontSize={11} />
            </Bar>
          </BarChart>
        </ResponsiveContainer>}
        table={<FigureTable label={t('dashboard.overview.revenueByDesign')} rows={data.revenueByDesign} columns={[
          { key: 'design', header: t('dashboard.design'), cell: row => row.design },
          { key: 'revenue', header: t('dashboard.revenue'), className: 'text-right', cell: row => <span className="tabular-nums">{formatCurrency(row.revenue)}</span> },
        ]} />} />
    </div>

    <Section title={t('dashboard.overview.alerts')} description={t('dashboard.overview.alertsHint', { percent: thresholds.alertPercent, min: thresholds.alertMinLenses })} flush
      actions={<ExportButton screen="overview" filter={filter} metric="alert" />}>
      <FigureTable label={t('dashboard.overview.alerts')} rows={data.alerts.filter(row => isAlert(row.defects, row.lenses, thresholds.alertPercent, thresholds.alertMinLenses))} columns={[
        { key: 'design', header: t('dashboard.design'), cell: row => <button type="button" className="order-code--link text-left" onClick={() => onDrill({ metric: 'alert', key: `${row.design}|${row.index}`, title: `${row.design} × ${row.index}` })}>{row.design}</button> },
        { key: 'index', header: t('dashboard.index'), cell: row => <span className="tabular-nums">{row.index}</span> },
        { key: 'lenses', header: t('dashboard.lenses'), className: 'text-right', cell: row => <span className="tabular-nums">{formatNumber(row.lenses)}</span> },
        { key: 'defects', header: t('dashboard.defects'), className: 'text-right', cell: row => <span className="tabular-nums">{formatNumber(row.defects)}</span> },
        { key: 'rate', header: t('dashboard.rate'), className: 'text-right', cell: row => <RateText defects={row.defects} lenses={row.lenses} minSample={thresholds.minSample} /> },
      ]} />
    </Section>
    {empty && <p className="text-sm text-muted-foreground">{t('dashboard.noData')}</p>}
    {drillModal}
  </>
}
