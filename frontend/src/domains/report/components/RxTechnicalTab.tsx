import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Section } from '@/components/common/Section'
import { StatStrip } from '@/components/common/StatStrip'
import type { DashboardFilter, NamedCount } from '@/types/dashboard'
import { formatNumber, formatPercent } from '@/utils/format'
import { HIGH_CYL_LIMITS, POWER_RANGES, SERIES_COLOR } from '../constants/dashboardPolicy'
import { useDashboardRxTechnical } from '../hooks/useDashboard'
import { DrillDownModal, ExportButton, FigureTable, KpiTile, type Drill } from './DashboardParts'
import { ComparisonBanner, LoadError, TabLoading } from './DashboardStates'

const share = (part: number, total: number) => (total ? Math.round((part / total) * 1000) / 10 : 0)

/** Count + share bar in a table cell; the cell is a button that opens the source orders. */
function ShareCell({ count, total, onPress, label }: { count: number; total: number; onPress: () => void; label: string }) {
  return <button type="button" onClick={onPress} aria-label={label} className="grid w-full min-w-20 gap-1 rounded-[4px] p-1 text-right hover:bg-background">
    <span className="tabular-nums">{formatNumber(count)} <small className="text-muted-foreground">({formatPercent(share(count, total), 1)})</small></span>
    <span className="h-1.5 rounded-r bg-background" aria-hidden="true"><span className="ml-auto block h-1.5 rounded-l-[3px]" style={{ width: `${share(count, total)}%`, background: SERIES_COLOR }} /></span>
  </button>
}

/**
 * RX order technical statistics (UC-DR-04, GBR-DR-07): submitted orders (not Draft / Rejected / Cancelled) counted by eye.
 * Power ranges / high CYL / tint densities are constants (PENDING system parameters, constants/dashboardRules.ts).
 */
export function RxTechnicalTab({ filter, enabled }: { filter: DashboardFilter; enabled: boolean }) {
  const { t } = useTranslation('reports')
  const query = useDashboardRxTechnical(filter, enabled)
  const [drill, setDrill] = useState<Drill | null>(null)
  const data = query.data
  if (query.error) return <LoadError onRetry={() => void query.refetch()} />
  if (!data) return <TabLoading />
  const has = data.comparisonHasData
  const open = (metric: string, title: string, key?: string) => setDrill({ metric, key, title })
  /** A figure that counts orders (tint, prism, over-spec, Smart Thin, coatings); power and CYL count eyes. */
  const openOrders = (metric: string, title: string, orders: number, key?: string) => setDrill({ metric, key, title, orders })
  const surcharge = data.overSpec.surchargeOrders
  const counts = (title: string, rows: NamedCount[], metric: string, label: (row: NamedCount) => string = row => row.name) => {
    const total = rows.reduce((sum, row) => sum + row.count, 0)
    return <Section title={title} flush actions={<ExportButton screen="rx-technical" filter={filter} metric={metric} />}>
      {!rows.length ? <p className="p-6 text-center text-sm text-muted-foreground">{t('dashboard.noData')}</p>
        : <FigureTable label={title} rows={rows} columns={[
          { key: 'name', header: title, cell: row => label(row) },
          { key: 'count', header: t('dashboard.rx.orders'), className: 'text-right', cell: row => <ShareCell count={row.count} total={total} label={`${label(row)}: ${row.count}`} onPress={() => openOrders(metric, `${title}: ${label(row)}`, row.count, row.key)} /> },
        ]} />}
    </Section>
  }

  return <>
    <ComparisonBanner meta={data} />
    <StatStrip label={t('dashboard.rx.tiles')}>
      <KpiTile label={t('dashboard.rx.orders')} value={data.orders} format={formatNumber} hasComparison={has} />
      <KpiTile label={t('dashboard.rx.eyes')} value={data.eyes} format={formatNumber} hasComparison={has} />
      <KpiTile label={t('dashboard.rx.overSpec')} value={data.overSpec.orders} format={formatNumber} hasComparison={has} onPress={() => openOrders('overSpec', t('dashboard.rx.overSpec'), data.overSpec.orders.current)} />
      {surcharge && <KpiTile label={t('dashboard.rx.surchargeRate')} kind="rate" format={value => formatPercent(value, 1)} hasComparison={has} value={{ current: share(surcharge.current, data.overSpec.orders.current), previous: share(surcharge.previous, data.overSpec.orders.previous) }} />}
    </StatStrip>
    <StatStrip label={t('dashboard.rx.special')}>
      <KpiTile label={t('dashboard.rx.smartThin')} value={data.smartThin.orders} format={formatNumber} hasComparison={has} onPress={() => openOrders('smartThin', t('dashboard.rx.smartThin'), data.smartThin.orders.current)} />
      <KpiTile label={t('dashboard.rx.smartThinOver')} value={data.smartThin.overLimit} format={formatNumber} hasComparison={has} onPress={() => openOrders('smartThinOver', t('dashboard.rx.smartThinOver'), data.smartThin.overLimit.current)} />
      <KpiTile label={t('dashboard.rx.prism')} value={data.prism.orders} format={formatNumber} hasComparison={has} onPress={() => openOrders('prism', t('dashboard.rx.prism'), data.prism.orders.current)} />
      <KpiTile label={t('dashboard.rx.tint')} value={data.tint.orders} format={formatNumber} hasComparison={has} onPress={() => openOrders('tint', t('dashboard.rx.tint'), data.tint.orders.current)} />
    </StatStrip>

    <Section title={t('dashboard.rx.powerByIndex')} description={t('dashboard.rx.powerHint')} flush actions={<ExportButton screen="rx-technical" filter={filter} metric="power" />}>
      <FigureTable label={t('dashboard.rx.powerByIndex')} rows={data.powerByIndex} columns={[
        { key: 'index', header: t('dashboard.index'), cell: row => <span className="font-semibold tabular-nums">{row.index}</span> },
        ...POWER_RANGES.map(range => ({ key: range, header: t(`dashboard.rx.power.${range}`), className: 'text-right',
          cell: (row: (typeof data.powerByIndex)[number]) => <ShareCell count={row.ranges[range]} total={row.eyes} label={`${row.index} ${t(`dashboard.rx.power.${range}`)}: ${row.ranges[range]}`}
            onPress={() => open('power', `${row.index} · ${t(`dashboard.rx.power.${range}`)}`, `${row.index}|${range}`)} /> })),
        { key: 'eyes', header: t('dashboard.rx.eyes'), className: 'text-right', cell: row => <span className="tabular-nums">{formatNumber(row.eyes)}</span> },
      ]} />
    </Section>
    <Section title={t('dashboard.rx.highCyl')} description={t('dashboard.rx.highCylHint')} flush actions={<ExportButton screen="rx-technical" filter={filter} metric="cyl" />}>
      <FigureTable label={t('dashboard.rx.highCyl')} rows={data.highCyl} columns={[
        { key: 'index', header: t('dashboard.index'), cell: row => <span className="font-semibold tabular-nums">{row.index}</span> },
        ...HIGH_CYL_LIMITS.map((limit, position) => ({ key: String(limit), header: t('dashboard.rx.cylBeyond', { value: limit.toFixed(2) }), className: 'text-right',
          cell: (row: (typeof data.highCyl)[number]) => { const count = [row.beyond2, row.beyond3, row.beyond4][position]
            return <ShareCell count={count} total={row.eyes} label={`${row.index} CYL < ${limit}: ${count}`} onPress={() => open('cyl', `${row.index} · CYL < ${limit.toFixed(2)}`, `${row.index}|${limit}`)} /> } })),
        { key: 'eyes', header: t('dashboard.rx.eyes'), className: 'text-right', cell: row => <span className="tabular-nums">{formatNumber(row.eyes)}</span> },
      ]} />
    </Section>
    <div className="grid gap-4 xl:grid-cols-2">
      {counts(t('dashboard.rx.prismPower'), data.prism.byPower, 'prismPower', row => `${row.name} Δ`)}
      {/* One row per base direction B.I / B.O / B.U / B.D (V12); an order with two directions counts in both. */}
      {counts(t('dashboard.rx.prismBase'), data.prism.byBase, 'prismBase', row => t(`dashboard.rx.base.${row.key}`))}
      {counts(t('dashboard.rx.tintType'), data.tint.byType, 'tintType', row => t(`dashboard.rx.tintTypes.${row.key}`))}
      {counts(t('dashboard.rx.tintDensity'), data.tint.byDensity, 'tintDensity')}
    </div>
    <StatStrip label={t('dashboard.rx.coatings')}>
      {data.specialCoatings.map(row => <KpiTile key={row.key} label={t(`dashboard.rx.coating.${row.key}`)} value={row.orders} format={formatNumber} hasComparison={has}
        onPress={() => openOrders(row.key, t(`dashboard.rx.coating.${row.key}`), row.orders.current)} />)}
    </StatStrip>
    <DrillDownModal drill={drill} base={{ screen: 'rx-technical', from: filter.from, to: filter.to, ...(filter.lensGroup ? { lensGroup: filter.lensGroup } : {}) }} onClose={() => setDrill(null)} />
  </>
}
