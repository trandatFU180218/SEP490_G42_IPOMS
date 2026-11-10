import { Button, Input, Label, ListBox, Select } from '@heroui/react'
import { Download } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { StatStrip, StatTile } from '@/components/common/StatStrip'
import { Toolbar } from '@/components/common/Toolbar'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import type { WorkerStatisticsResponse, WorkerStatisticsRow } from '@/types/report'
import { StageOutputChart } from '../components/StageOutputChart'
import { useWorkerStatistics } from '../hooks/useWorkerStatistics'
import { presetRange, rangeError, type PeriodPreset } from '../utils/period'

const PRESETS: PeriodPreset[] = ['DAY', 'MONTH', 'QUARTER', 'YEAR', 'CUSTOM']
const percent = (value: number | null) => value === null ? '—' : `${(value * 100).toFixed(1)}%`
const minutes = (value: number | null) => value === null ? '—' : value.toFixed(1)

/** CSV with a UTF-8 BOM so Excel opens Vietnamese names correctly ("Export to Excel", UC-LL-11 step 7). */
function downloadCsv(data: WorkerStatisticsResponse, headers: string[]) {
  const rows = data.workers.map(row => [row.employeeCode, row.name, row.output, row.okQty, row.ngQty, row.attributedDefects, percent(row.defectRate), minutes(row.avgMinutesPerLens), row.fastFlagCount])
  const escape = (value: unknown) => `"${String(value).replace(/"/g, '""')}"`
  const csv = [headers, ...rows].map(line => line.map(escape).join(',')).join('\r\n')
  const url = URL.createObjectURL(new Blob(['﻿' + csv], { type: 'text/csv;charset=utf-8' }))
  const link = Object.assign(document.createElement('a'), { href: url, download: `worker-statistics_${data.from}_${data.to}.csv` })
  link.click()
  URL.revokeObjectURL(url)
}

/**
 * UC-LL-11 View Worker Statistics: output, NG, attributed defects, cycle time and fast-finish flags per worker and
 * per stage for a day / month / quarter / year or a custom range (≤ 12 months). Default sort: defect rate, highest first.
 * No revenue or price (GBR-LL-24). Targets and evaluation (UC-LL-09) are backlog.
 */
export function WorkerStatisticsPage() {
  const { t } = useTranslation('reports')
  const errorMessage = useApiErrorMessage()
  const [preset, setPreset] = useState<PeriodPreset>('MONTH')
  const [custom, setCustom] = useState(presetRange('MONTH'))
  const range = preset === 'CUSTOM' ? custom : presetRange(preset)
  const invalid = rangeError(range.from, range.to)
  const query = useWorkerStatistics(range, !invalid)
  const data = query.data

  const columns: DataTableColumn<WorkerStatisticsRow>[] = [
    { key: 'worker', header: t('workerStats.columns.worker'), cell: row => <div className="grid"><span className="font-medium">{row.name}</span><span className="text-xs text-muted-foreground">{row.employeeCode}</span></div> },
    { key: 'output', header: t('workerStats.columns.output'), className: 'text-right', cell: row => <span className="tabular-nums">{row.output}</span> },
    { key: 'ok', header: t('workerStats.columns.ok'), className: 'text-right', cell: row => <span className="tabular-nums">{row.okQty}</span> },
    { key: 'ng', header: t('workerStats.columns.ng'), className: 'text-right', cell: row => <span className="tabular-nums">{row.ngQty}</span> },
    { key: 'defects', header: t('workerStats.columns.defects'), className: 'text-right', cell: row => <span className="tabular-nums">{row.attributedDefects}</span> },
    { key: 'rate', header: t('workerStats.columns.rate'), className: 'text-right', cell: row => <span className="tabular-nums">{percent(row.defectRate)}</span> },
    { key: 'cycle', header: t('workerStats.columns.cycle'), className: 'text-right', cell: row => <span className="tabular-nums">{minutes(row.avgMinutesPerLens)}</span> },
    { key: 'fast', header: t('workerStats.columns.fast'), className: 'text-right', cell: row => <span className="tabular-nums">{row.fastFlagCount}</span> },
  ]
  const headers = ['code', 'worker', 'output', 'ok', 'ng', 'defects', 'rate', 'cycle', 'fast'].map(key => t(`workerStats.csv.${key}`))
  const workers = [...(data?.workers ?? [])].sort((a, b) => (b.defectRate ?? -1) - (a.defectRate ?? -1))

  return <>
    <PageHeader title={t('workerStats.title')} description={t('workerStats.description')} />
    <Toolbar className="mb-4">
      <Select className="w-full sm:w-48" aria-label={t('workerStats.period')} value={preset} onChange={value => setPreset((value ?? 'MONTH') as PeriodPreset)}>
        <Label className="sr-only">{t('workerStats.period')}</Label>
        <Select.Trigger className="min-h-10"><Select.Value /><Select.Indicator /></Select.Trigger>
        <Select.Popover><ListBox aria-label={t('workerStats.period')}>
          {PRESETS.map(code => <ListBox.Item key={code} id={code} textValue={t(`workerStats.presets.${code}`)}><Label>{t(`workerStats.presets.${code}`)}</Label><ListBox.ItemIndicator /></ListBox.Item>)}
        </ListBox></Select.Popover>
      </Select>
      {preset === 'CUSTOM' && <div className="flex flex-wrap items-center gap-2">
        <Label htmlFor="stats-from" className="text-sm">{t('workerStats.from')}</Label>
        <Input id="stats-from" type="date" className="w-40" value={custom.from} onChange={event => setCustom(current => ({ ...current, from: event.target.value }))} />
        <Label htmlFor="stats-to" className="text-sm">{t('workerStats.to')}</Label>
        <Input id="stats-to" type="date" className="w-40" value={custom.to} aria-invalid={!!invalid} onChange={event => setCustom(current => ({ ...current, to: event.target.value }))} />
      </div>}
      <Button variant="outline" isDisabled={!data?.workers.length} onPress={() => data && downloadCsv(data, headers)}>
        <Download size={16} aria-hidden="true" />{t('workerStats.export')}
      </Button>
    </Toolbar>
    {invalid && <p role="alert" className="mb-4 text-sm text-destructive">{t(invalid)}</p>}
    {query.error && <FeedbackNotice status="danger" message={errorMessage(query.error)} eventKey={query.errorUpdatedAt} />}

    {data && <>
      <p className="mb-4 text-sm text-muted-foreground">{t('workerStats.range', { from: data.from, to: data.to })}</p>
      <StatStrip label={t('workerStats.chartTitle')}>
        <StatTile label={t('workerStats.cards.totalOutput')} value={data.totalOutput} tone="success" />
        <StatTile label={t('workerStats.cards.totalNg')} value={data.totalNg} tone="danger" />
        <StatTile label={t('workerStats.cards.totalDefects')} value={data.totalAttributedDefects} tone="warning" />
        <div className="stat-tile" data-tone="info"><span className="stat-tile__label">{t('workerStats.cards.avgCycle')}</span><span className="stat-tile__value">{minutes(data.avgMinutesPerLens)}</span></div>
      </StatStrip>
      {data.totalOutput === 0
        ? <p className="mb-6 text-sm text-muted-foreground">{t('workerStats.empty')}</p>
        : <div className="mb-6 grid gap-4 lg:grid-cols-2">
          <StageOutputChart rows={data.stages} title={t('workerStats.chartTitle')} />
          <DataTable columns={[
            { key: 'stage', header: t('workerStats.columns.stage'), cell: row => `${row.stage.seqNo}. ${t(`stages.${row.stage.stageCode}`, { ns: 'production', defaultValue: row.stage.stageName })}` },
            { key: 'output', header: t('workerStats.columns.output'), className: 'text-right', cell: row => <span className="tabular-nums">{row.output}</span> },
            { key: 'ng', header: t('workerStats.columns.ng'), className: 'text-right', cell: row => <span className="tabular-nums">{row.ngQty}</span> },
          ]} data={data.stages} getRowKey={row => row.stage.id} />
        </div>}
    </>}
    <DataTable columns={columns} data={invalid ? [] : workers} getRowKey={row => row.employeeId} isLoading={query.isLoading} emptyText={t('workerStats.empty')} />
  </>
}
