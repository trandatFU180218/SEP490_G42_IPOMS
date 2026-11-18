import { Button, Tabs } from '@heroui/react'
import { useMemo, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useSearchParams } from 'react-router'
import { DateInput } from '@/components/common/DateInput'
import { FilterSelect } from '@/components/common/FilterSelect'
import { PageHeader } from '@/components/common/PageHeader'
import { FilterBar } from '@/components/common/Toolbar'
import { factoryToday } from '@/constants/dateRules'
import type { DashboardFilter } from '@/types/dashboard'
import { formatDate } from '@/utils/format'
import { ExportButton } from '../components/DashboardParts'
import { BlanksTab } from '../components/BlanksTab'
import { OverviewTab } from '../components/OverviewTab'
import { ProductsTab } from '../components/ProductsTab'
import { RxTechnicalTab } from '../components/RxTechnicalTab'
import {
  comparisonRange, DASHBOARD_COMPARISONS, DASHBOARD_LENS_GROUPS, DASHBOARD_PERIODS, DASHBOARD_TABS, dashboardRangeError, periodRange,
  type DashboardComparison, type DashboardLensGroup, type DashboardPeriod, type DashboardTab,
} from '../constants/dashboardPolicy'

const ALL = 'ALL'
interface Draft { period: DashboardPeriod; from: string; to: string; comparison: DashboardComparison; compareFrom: string; compareTo: string; lensGroup: string }
const oneOf = <T extends string>(values: readonly T[], value: string | null, fallback: T): T => (values as readonly string[]).includes(value ?? '') ? value as T : fallback

/** Reads the filters from the URL (?tab=&period=&from=&to=&cmp=&cfrom=&cto=&lens=), so they survive tab changes and reloads (GBR-DR-02). */
function draftOf(params: URLSearchParams): Draft {
  const period = oneOf(DASHBOARD_PERIODS, params.get('period'), 'MONTH')
  const comparison = oneOf(DASHBOARD_COMPARISONS, params.get('cmp'), 'PREVIOUS')
  return { period, from: params.get('from') ?? '', to: params.get('to') ?? '', comparison, compareFrom: params.get('cfrom') ?? '', compareTo: params.get('cto') ?? '',
    lensGroup: oneOf([ALL, ...DASHBOARD_LENS_GROUPS], params.get('lens'), ALL) }
}
/** The applied filter, or the i18n key of the invalid custom range. */
function filterOf(draft: Draft, today: string): { filter: DashboardFilter; error: string | null; compareError: string | null } {
  const range = draft.period === 'CUSTOM' ? { from: draft.from, to: draft.to } : periodRange(draft.period, today)
  const error = draft.period === 'CUSTOM' ? dashboardRangeError(range) : null
  const compare = draft.comparison === 'CUSTOM' ? { from: draft.compareFrom, to: draft.compareTo } : error ? range : comparisonRange(range, draft.comparison)
  const compareError = draft.comparison === 'CUSTOM' ? dashboardRangeError(compare) : null
  return { filter: { from: range.from, to: range.to, compareFrom: compare.from, compareTo: compare.to,
    ...(draft.lensGroup !== ALL ? { lensGroup: draft.lensGroup as DashboardLensGroup } : {}) }, error, compareError }
}

/**
 * Dashboard (UC-DR-01…04, file 00 §7): one route with the tabs Overview / Products / Blanks / RX Technical; the filters at the
 * top apply to every chart and are kept in the URL when switching tabs (GBR-DR-02). Defaults: current month, previous
 * period, every lens type. `tabs`: the tabs the role may open (Director all; Lab Leader Blanks + RX Technical, decision
 * 16/11). Export (UC-DR-05) is Đợt 2: disabled buttons with the tooltip "Đợt 2".
 */
export function DashboardPage({ tabs = DASHBOARD_TABS }: { tabs?: readonly DashboardTab[] }) {
  const { t } = useTranslation('reports')
  const [params, setParams] = useSearchParams()
  const tab = oneOf(tabs, params.get('tab'), tabs[0])
  const applied = useMemo(() => draftOf(params), [params])
  const [draft, setDraft] = useState<Draft>(applied)
  const today = factoryToday()
  const { filter, error, compareError } = filterOf(applied, today)
  const draftCheck = filterOf(draft, today)
  const valid = !error && !compareError
  const dirty = JSON.stringify(draft) !== JSON.stringify(applied)

  const write = (next: Draft, nextTab = tab) => {
    const query = new URLSearchParams(params)
    const set = (key: string, value: string, fallback: string) => { if (value && value !== fallback) query.set(key, value); else query.delete(key) }
    set('tab', nextTab, tabs[0]); set('period', next.period, 'MONTH'); set('cmp', next.comparison, 'PREVIOUS'); set('lens', next.lensGroup, ALL)
    set('from', next.period === 'CUSTOM' ? next.from : '', ''); set('to', next.period === 'CUSTOM' ? next.to : '', '')
    set('cfrom', next.comparison === 'CUSTOM' ? next.compareFrom : '', ''); set('cto', next.comparison === 'CUSTOM' ? next.compareTo : '', '')
    setParams(query, { replace: true })
  }
  const patch = (value: Partial<Draft>) => setDraft(current => ({ ...current, ...value }))
  const apply = () => { if (!draftCheck.error && !draftCheck.compareError) write(draft) }
  const reset = () => { const initial = draftOf(new URLSearchParams()); setDraft(initial); write(initial) }

  return <>
    <PageHeader title={t('dashboard.title')} description={t('dashboard.description')} actions={<ExportButton />} />
    <FilterBar label={t('dashboard.filters')} className="items-start">
      <FilterSelect label={t('dashboard.period')} value={draft.period} className="sm:w-44" onChange={value => patch({ period: value as DashboardPeriod })}
        options={DASHBOARD_PERIODS.map(id => ({ id, label: t(`dashboard.periods.${id}`) }))} />
      {draft.period === 'CUSTOM' && <>
        <DateInput compactLabel label={t('dashboard.from')} value={draft.from} max={draft.to || undefined} onChange={from => patch({ from })} />
        <DateInput compactLabel label={t('dashboard.to')} value={draft.to} min={draft.from || undefined} isInvalid={!!draftCheck.error}
          errorMessage={draftCheck.error ? t(draftCheck.error) : undefined} onChange={to => patch({ to })} />
      </>}
      <FilterSelect label={t('dashboard.comparison')} value={draft.comparison} className="sm:w-52" onChange={value => patch({ comparison: value as DashboardComparison })}
        options={DASHBOARD_COMPARISONS.map(id => ({ id, label: t(`dashboard.comparisons.${id}`) }))} />
      {draft.comparison === 'CUSTOM' && <>
        <DateInput compactLabel label={t('dashboard.compareFrom')} value={draft.compareFrom} max={draft.compareTo || undefined} onChange={compareFrom => patch({ compareFrom })} />
        <DateInput compactLabel label={t('dashboard.compareTo')} value={draft.compareTo} min={draft.compareFrom || undefined} isInvalid={!!draftCheck.compareError}
          errorMessage={draftCheck.compareError ? t(draftCheck.compareError) : undefined} onChange={compareTo => patch({ compareTo })} />
      </>}
      <FilterSelect label={t('dashboard.lensType')} value={draft.lensGroup} className="sm:w-44" onChange={lensGroup => patch({ lensGroup })}
        options={[{ id: ALL, label: t('dashboard.allLensTypes') }, ...DASHBOARD_LENS_GROUPS.map(id => ({ id, label: t(`dashboard.lensGroups.${id}`) }))]} />
      <Button variant="primary" isDisabled={!dirty || !!draftCheck.error || !!draftCheck.compareError} onPress={apply}>{t('dashboard.apply')}</Button>
      {(dirty || params.toString().replace(/(^|&)tab=[^&]*/, '')) && <Button variant="ghost" onPress={reset}>{t('dashboard.reset')}</Button>}
    </FilterBar>
    <p className="text-sm text-muted-foreground">{valid
      ? t('dashboard.periodSummary', { from: formatDate(filter.from), to: formatDate(filter.to), compareFrom: formatDate(filter.compareFrom), compareTo: formatDate(filter.compareTo) })
      : t('dashboard.validation.fix')}</p>

    {tabs.length > 1 && <Tabs selectedKey={tab} onSelectionChange={key => write(applied, key as DashboardTab)}>
      <Tabs.ListContainer>
        <Tabs.List aria-label={t('dashboard.title')}>
          {tabs.map(id => <Tabs.Tab key={id} id={id}>{t(`dashboard.tabs.${id}`)}<Tabs.Indicator /></Tabs.Tab>)}
        </Tabs.List>
      </Tabs.ListContainer>
    </Tabs>}
    {tab === 'overview' && <OverviewTab filter={filter} enabled={valid} />}
    {tab === 'products' && <ProductsTab filter={filter} enabled={valid} attribute={params.get('by')} heatX={params.get('hx')} heatY={params.get('hy')}
      onView={(key, value) => { const query = new URLSearchParams(params); query.set(key, value); setParams(query, { replace: true }) }} />}
    {tab === 'blanks' && <BlanksTab filter={filter} enabled={valid} />}
    {tab === 'rx-technical' && <RxTechnicalTab filter={filter} enabled={valid} />}
  </>
}
