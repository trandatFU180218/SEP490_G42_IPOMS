import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Bar, BarChart, CartesianGrid, LabelList, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import { Section } from '@/components/common/Section'
import { StatStrip } from '@/components/common/StatStrip'
import type { DashboardFilter, NamedCount } from '@/types/dashboard'
import { formatDate, formatNumber, formatPercent } from '@/utils/format'
import { AXIS, GRID, SERIES_COLOR, TOOLTIP } from '../constants/dashboardPolicy'
import { useDashboardBlanks } from '../hooks/useDashboard'
import { ChartCard, DrillDownModal, ExportButton, FigureTable, HeatMap, KpiTile, type Drill } from './DashboardParts'
import { Banner, ComparisonBanner, LoadError, TabLoading } from './DashboardStates'

const lossRate = (remake: number, used: number) => (used ? Math.round((remake / used) * 1000) / 10 : 0)

/**
 * Blank usage (UC-DR-03, GBR-DR-06 bản 15): counted from the blank codes on JOBs, including the new blank of each Remake;
 * loss rate = blanks used for Remakes / blanks used, by blank family (Rework reuses the same lens, no blank).
 */
export function BlanksTab({ filter, enabled }: { filter: DashboardFilter; enabled: boolean }) {
  const { t } = useTranslation('reports')
  const query = useDashboardBlanks(filter, enabled)
  const [drill, setDrill] = useState<Drill | null>(null)
  const data = query.data
  if (query.error) return <LoadError onRetry={() => void query.refetch()} />
  if (!data) return <TabLoading />
  const has = data.comparisonHasData
  const indexes = [...new Set(data.indexBase.map(row => row.index))].sort()
  const bases = [...new Set(data.indexBase.map(row => row.base))].sort((a, b) => Number(a) - Number(b))
  const bars = (title: string, rows: NamedCount[], metric: string) => <ChartCard title={title} actions={<ExportButton screen="blanks" filter={filter} metric={metric} />} empty={!rows.length}
    chart={<ResponsiveContainer width="100%" height={Math.max(160, rows.length * 34)}>
      <BarChart data={rows} layout="vertical" margin={{ top: 4, right: 56, bottom: 0, left: 8 }}>
        <CartesianGrid {...GRID} horizontal={false} vertical />
        <XAxis type="number" {...AXIS} allowDecimals={false} tickFormatter={value => formatNumber(Number(value))} />
        <YAxis type="category" dataKey="name" {...AXIS} width={96} />
        <Tooltip {...TOOLTIP} formatter={value => [formatNumber(Number(value)), t('dashboard.blanks.count')]} />
        <Bar dataKey="count" name={t('dashboard.blanks.count')} fill={SERIES_COLOR} radius={[0, 4, 4, 0]} barSize={16} cursor="pointer"
          onClick={(item: { payload?: NamedCount }) => item.payload && setDrill({ metric, key: item.payload.key, title: `${title}: ${item.payload.name}` })}>
          <LabelList dataKey="count" position="right" formatter={(value: unknown) => formatNumber(Number(value))} fill="var(--foreground)" fontSize={11} />
        </Bar>
      </BarChart>
    </ResponsiveContainer>}
    table={<FigureTable label={title} rows={rows} columns={[
      { key: 'name', header: title, cell: row => row.name },
      { key: 'count', header: t('dashboard.blanks.count'), className: 'text-right', cell: row => <span className="tabular-nums">{formatNumber(row.count)}</span> },
    ]} />} />

  return <>
    {data.firstBlankDate && data.period.from < data.firstBlankDate && <Banner status="accent" message={t('dashboard.msgDr02', { date: formatDate(data.firstBlankDate) })} />}
    <ComparisonBanner meta={data} />
    <StatStrip label={t('dashboard.blanks.tiles')}>
      <KpiTile label={t('dashboard.blanks.used')} value={data.tiles.blanksUsed} format={formatNumber} hasComparison={has} onPress={() => setDrill({ metric: 'blanks', title: t('dashboard.blanks.used') })} />
      <KpiTile label={t('dashboard.blanks.remake')} value={data.tiles.remakeBlanks} format={formatNumber} hasComparison={has} onPress={() => setDrill({ metric: 'remake', title: t('dashboard.blanks.remake') })} />
      <KpiTile label={t('dashboard.blanks.lossRate')} kind="rate" format={value => formatPercent(value, 1)} hasComparison={has}
        value={{ current: lossRate(data.tiles.remakeBlanks.current, data.tiles.blanksUsed.current), previous: lossRate(data.tiles.remakeBlanks.previous, data.tiles.blanksUsed.previous) }} />
    </StatStrip>
    <ChartCard title={t('dashboard.blanks.indexBase')} actions={<ExportButton screen="blanks" filter={filter} metric="indexBase" />} description={t('dashboard.blanks.indexBaseHint')} empty={!data.indexBase.length}
      chart={<HeatMap unit="count" xLabel={t('dashboard.blanks.base')} yLabel={t('dashboard.index')} xValues={bases} yValues={indexes} minSample={0}
        cell={(base, index) => { const row = data.indexBase.find(item => item.index === index && item.base === base); return row ? { count: row.count } : undefined }}
        onSelect={(base, index) => setDrill({ metric: 'indexBase', key: `${index}|${base}`, title: `${t('dashboard.index')} ${index} × Base ${base}` })} />}
      table={<FigureTable label={t('dashboard.blanks.indexBase')} rows={data.indexBase} columns={[
        { key: 'index', header: t('dashboard.index'), cell: row => row.index },
        { key: 'base', header: t('dashboard.blanks.base'), cell: row => row.base },
        { key: 'count', header: t('dashboard.blanks.count'), className: 'text-right', cell: row => <span className="tabular-nums">{formatNumber(row.count)}</span> },
      ]} />} />
    <div className="grid gap-4 xl:grid-cols-3">
      {bars(t('dashboard.blanks.byDia'), data.byDia, 'dia')}
      {bars(t('dashboard.blanks.byAdd'), data.byAdd, 'add')}
      {bars(t('dashboard.blanks.byBrand'), data.byBrand, 'brand')}
    </div>
    <Section title={t('dashboard.blanks.lossByFamily')} description={t('dashboard.blanks.lossHint')} flush actions={<ExportButton screen="blanks" filter={filter} metric="family" />}>
      <FigureTable label={t('dashboard.blanks.lossByFamily')} rows={data.lossByFamily} columns={[
        { key: 'family', header: t('dashboard.blanks.family'), cell: row => <button type="button" className="order-code--link text-left" onClick={() => setDrill({ metric: 'family', key: row.family, title: row.family })}>{row.family}</button> },
        { key: 'used', header: t('dashboard.blanks.used'), className: 'text-right', cell: row => <span className="tabular-nums">{formatNumber(row.used)}</span> },
        { key: 'remake', header: t('dashboard.blanks.remake'), className: 'text-right', cell: row => <span className="tabular-nums">{formatNumber(row.remake)}</span> },
        { key: 'rate', header: t('dashboard.blanks.lossRate'), className: 'text-right', cell: row => <span className="tabular-nums">{formatPercent(lossRate(row.remake, row.used), 1)}</span> },
      ]} />
    </Section>
    <DrillDownModal drill={drill} base={{ screen: 'blanks', from: filter.from, to: filter.to, ...(filter.lensGroup ? { lensGroup: filter.lensGroup } : {}) }} onClose={() => setDrill(null)} />
  </>
}
