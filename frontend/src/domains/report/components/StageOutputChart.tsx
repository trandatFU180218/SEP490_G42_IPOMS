import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import type { StageStatisticsRow } from '@/types/report'

/**
 * Lenses completed per stage, one series (single hue, no legend: the title names it). Horizontal bars with a
 * rounded data end anchored at the baseline; hovering or focusing a row shows output and NG. The same numbers are
 * in the table under the chart, so nothing depends on color or hover alone.
 */
export function StageOutputChart({ rows, title }: { rows: StageStatisticsRow[]; title: string }) {
  const { t } = useTranslation('production')
  const { t: tr } = useTranslation('reports')
  const [active, setActive] = useState<number | null>(null)
  const max = Math.max(1, ...rows.map(row => row.output))
  return <figure className="rounded-lg border border-border bg-card p-5">
    <figcaption className="mb-4 text-sm font-medium">{title}</figcaption>
    <ul className="grid gap-3" role="list">
      {rows.map(row => {
        const name = t(`stages.${row.stage.stageCode}`, { defaultValue: row.stage.stageName })
        const isActive = active === row.stage.id
        return <li key={row.stage.id} className="relative grid grid-cols-[minmax(7rem,10rem)_1fr_auto] items-center gap-3 text-sm"
          tabIndex={0} aria-label={tr('workerStats.chartRow', { stage: name, output: row.output, ng: row.ngQty })}
          onMouseEnter={() => setActive(row.stage.id)} onMouseLeave={() => setActive(null)} onFocus={() => setActive(row.stage.id)} onBlur={() => setActive(null)}>
          <span className="truncate text-muted-foreground">{row.stage.seqNo}. {name}</span>
          <span className="h-3 rounded-r bg-background" aria-hidden="true">
            <span className="block h-3 rounded-r-[4px]" style={{ width: `${(row.output / max) * 100}%`, background: 'var(--brand)', opacity: active === null || isActive ? 1 : 0.55 }} />
          </span>
          <span className="tabular-nums">{row.output}</span>
          {isActive && <span role="tooltip" className="absolute left-40 -top-9 z-10 rounded-md border border-border bg-overlay px-2 py-1 text-xs shadow-sm">
            {name}: {tr('workerStats.tooltip', { output: row.output, ng: row.ngQty })}
          </span>}
        </li>
      })}
    </ul>
  </figure>
}
