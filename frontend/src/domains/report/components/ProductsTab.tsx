import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { FilterSelect } from '@/components/common/FilterSelect'
import { Section } from '@/components/common/Section'
import { FilterBar } from '@/components/common/Toolbar'
import type { DashboardFilter, ProductRow } from '@/types/dashboard'
import { formatCurrency, formatNumber } from '@/utils/format'
import { lensGroupOfValue, compareValues, PRODUCT_ATTRIBUTES, SERIES_COLOR, TARGET_COLOR, visibleRate, type ProductAttribute } from '../constants/dashboardPolicy'
import { useDashboardProducts } from '../hooks/useDashboard'
import { ChartCard, DrillDownModal, ExportButton, FigureTable, HeatMap, RateText, type Drill } from './DashboardParts'
import { ComparisonBanner, LoadError, TabLoading } from './DashboardStates'

const attributeOf = (value: string | null, fallback: ProductAttribute): ProductAttribute =>
  (PRODUCT_ATTRIBUTES as readonly string[]).includes(value ?? '') ? value as ProductAttribute : fallback

/**
 * Product analytics (UC-DR-02, GBR-DR-05): one row per value of the "View by" attribute with lenses sold (bar), revenue,
 * average price, defect rate as a dot against the target line, warranty cases and % change; heat map of two attributes.
 * Rows / cells below the minimum sample show the lens count only (GBR-DR-04). The worker name is never shown.
 */
export function ProductsTab({ filter, enabled, attribute: attributeParam, heatX: heatXParam, heatY: heatYParam, onView }: {
  filter: DashboardFilter; enabled: boolean; attribute: string | null; heatX: string | null; heatY: string | null; onView: (key: 'by' | 'hx' | 'hy', value: string) => void
}) {
  const { t } = useTranslation('reports')
  const attribute = attributeOf(attributeParam, 'DESIGN'); const heatX = attributeOf(heatXParam, 'INDEX'); const heatY = attributeOf(heatYParam, 'COATING')
  const query = useDashboardProducts({ ...filter, attribute, heatX, heatY }, enabled)
  const [drill, setDrill] = useState<Drill | null>(null)
  const data = query.data
  if (query.error) return <LoadError onRetry={() => void query.refetch()} />
  if (!data) return <TabLoading />
  const { thresholds } = data
  /** Lens types carry the group name of the Overview (PAL = FF PRO); every other value is shown as it is. */
  const valueLabel = (id: ProductAttribute, value: string) => { const group = lensGroupOfValue(id, value); return group ? t(`dashboard.lensGroups.${group}`) : value }
  const attributeName = (id: ProductAttribute) => t(`dashboard.attributes.${id}`)
  const options = PRODUCT_ATTRIBUTES.map(id => ({ id, label: attributeName(id) }))
  const maxSold = Math.max(1, ...data.rows.map(row => row.lensesSold.current))
  const rates = data.rows.map(row => visibleRate(row.defects, row.lenses, thresholds.minSample) ?? 0)
  const maxRate = Math.max(thresholds.alertPercent * 1.5, ...rates)
  const avg = (row: ProductRow) => (row.pairs ? Math.round(row.revenue / row.pairs) : null)
  const change = (row: ProductRow) => {
    const value = compareValues(row.lensesSold.current, row.lensesSold.previous)
    if (!data.comparisonHasData) return '-'
    return value.label === 'NEW' ? t('dashboard.change.new') : value.label === 'NONE' ? '–' : `${value.difference > 0 ? '+' : ''}${formatNumber(Math.round((value.percent ?? 0) * 10) / 10)}%`
  }
  const cellOf = (x: string, y: string) => { const cell = data.heat.cells.find(item => item.x === x && item.y === y); return cell ? { count: cell.lenses, defects: cell.defects } : undefined }
  const base = { screen: 'products' as const, from: filter.from, to: filter.to, attribute, heatX, heatY, ...(filter.lensGroup ? { lensGroup: filter.lensGroup } : {}) }
  const openRow = (row: ProductRow) => setDrill({ metric: 'row', key: row.value, title: t('dashboard.products.rowDrill', { value: valueLabel(attribute, row.value) }) })

  return <>
    <ComparisonBanner meta={data} />
    <Section title={t('dashboard.products.title')} description={t('dashboard.products.hint', { target: thresholds.defectTargetPercent, min: thresholds.minSample })} flush
      actions={<ExportButton screen="products" filter={{ ...filter, attribute, heatX, heatY } as DashboardFilter} metric="row" />}>
      <FilterBar label={t('dashboard.products.viewBy')}>
        <FilterSelect label={t('dashboard.products.viewBy')} value={attribute} className="sm:w-52" onChange={value => onView('by', value)} options={options} />
      </FilterBar>
      {!data.rows.length ? <p className="p-6 text-center text-sm text-muted-foreground">{t('dashboard.noData')}</p>
        : <div className="overflow-x-auto"><table className="table-banded w-full text-sm">
          <caption className="sr-only">{t('dashboard.products.title')}</caption>
          <thead><tr className="border-b border-border text-left text-xs font-semibold uppercase text-muted-foreground">
            <th scope="col" className="p-3">{attributeName(attribute)}</th>
            <th scope="col" className="p-3">{t('dashboard.products.lensesSold')}</th>
            <th scope="col" className="p-3 text-right">{t('dashboard.revenue')}</th>
            <th scope="col" className="p-3 text-right">{t('dashboard.tiles.avgPrice')}</th>
            <th scope="col" className="p-3">{t('dashboard.products.defectVsTarget', { target: thresholds.defectTargetPercent })}</th>
            <th scope="col" className="p-3 text-right">{t('dashboard.tiles.warranty')}</th>
            <th scope="col" className="p-3 text-right">{t('dashboard.products.change')}</th>
          </tr></thead>
          <tbody>{data.rows.map(row => {
            const rate = visibleRate(row.defects, row.lenses, thresholds.minSample)
            return <tr key={row.value} className="cursor-pointer border-b border-border last:border-0 hover:bg-background" onClick={() => openRow(row)}>
              <th scope="row" className="p-3 text-left font-semibold"><button type="button" className="text-left" onClick={event => { event.stopPropagation(); openRow(row) }}>{valueLabel(attribute, row.value)}</button></th>
              <td className="min-w-48 p-3"><div className="flex items-center gap-2">
                <span className="h-3 flex-1 rounded-r bg-background" aria-hidden="true"><span className="block h-3 rounded-r-[4px]" style={{ width: `${(row.lensesSold.current / maxSold) * 100}%`, background: SERIES_COLOR }} /></span>
                <span className="w-14 text-right tabular-nums">{formatNumber(row.lensesSold.current)}</span></div></td>
              <td className="p-3 text-right tabular-nums">{formatCurrency(row.revenue)}</td>
              <td className="p-3 text-right tabular-nums">{formatCurrency(avg(row))}</td>
              <td className="min-w-48 p-3">{rate === null ? <RateText defects={row.defects} lenses={row.lenses} minSample={thresholds.minSample} />
                : <div className="flex items-center gap-2">
                  <span className="relative h-3 flex-1" aria-hidden="true">
                    <span className="absolute inset-x-0 top-1/2 h-px bg-border" />
                    <span className="absolute top-0 h-3 w-0.5" style={{ left: `${(thresholds.defectTargetPercent / maxRate) * 100}%`, background: TARGET_COLOR }} />
                    <span className="absolute top-1/2 size-2.5 -translate-x-1/2 -translate-y-1/2 rounded-full ring-2 ring-white" style={{ left: `${Math.min(100, (rate / maxRate) * 100)}%`, background: SERIES_COLOR }} />
                  </span>
                  <RateText defects={row.defects} lenses={row.lenses} minSample={thresholds.minSample} /></div>}</td>
              <td className="p-3 text-right tabular-nums">{formatNumber(row.warrantyCases)}</td>
              <td className="p-3 text-right tabular-nums">{change(row)}</td>
            </tr>
          })}</tbody>
        </table></div>}
    </Section>

    <ChartCard title={t('dashboard.products.heat', { x: attributeName(heatX), y: attributeName(heatY) })} description={t('dashboard.products.heatHint')} empty={!data.heat.cells.some(cell => cell.lenses)}
      actions={<>
        <ExportButton screen="products" filter={{ ...filter, attribute, heatX, heatY } as DashboardFilter} metric="cell" />
        <FilterSelect label={t('dashboard.products.heatY')} value={heatY} className="sm:w-40" onChange={value => onView('hy', value)} options={options.filter(option => option.id !== heatX)} />
        <FilterSelect label={t('dashboard.products.heatX')} value={heatX} className="sm:w-40" onChange={value => onView('hx', value)} options={options.filter(option => option.id !== heatY)} />
      </>}
      chart={<HeatMap xLabel={attributeName(heatX)} yLabel={attributeName(heatY)} xValues={data.heat.xValues} yValues={data.heat.yValues} cell={cellOf}
        xName={x => valueLabel(heatX, x)} yName={y => valueLabel(heatY, y)}
        maxRate={maxRate} minSample={thresholds.minSample} onSelect={(x, y) => setDrill({ metric: 'cell', key: `${x}|${y}`, title: `${attributeName(heatY)} ${valueLabel(heatY, y)} × ${attributeName(heatX)} ${valueLabel(heatX, x)}` })} />}
      table={<FigureTable label={t('dashboard.products.heat', { x: attributeName(heatX), y: attributeName(heatY) })} rows={data.heat.cells.filter(cell => cell.lenses)} columns={[
        { key: 'y', header: attributeName(heatY), cell: row => valueLabel(heatY, row.y) },
        { key: 'x', header: attributeName(heatX), cell: row => valueLabel(heatX, row.x) },
        { key: 'lenses', header: t('dashboard.lenses'), className: 'text-right', cell: row => <span className="tabular-nums">{formatNumber(row.lenses)}</span> },
        { key: 'rate', header: t('dashboard.rate'), className: 'text-right', cell: row => <RateText defects={row.defects} lenses={row.lenses} minSample={thresholds.minSample} /> },
      ]} />} />
    <DrillDownModal drill={drill} base={base} onClose={() => setDrill(null)} />
  </>
}
