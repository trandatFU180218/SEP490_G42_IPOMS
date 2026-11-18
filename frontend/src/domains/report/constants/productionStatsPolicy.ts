import { defectRate, firstPassYield, timeVsStandard } from '@/constants/productionStatsRules'
import type { ProductionFigures, ProductionMetric } from '@/types/report'
import { formatNumber, formatPercent } from '@/utils/format'

export * from '@/constants/productionStatsRules'

/** A figure of one period: a count, or a rate in % (null = nothing to compute from). */
export type FigureKey = 'lenses' | 'batches' | 'remakes' | 'yield' | 'time' | 'fastScans' | 'ngQty' | 'defectRate' | 'produced'
export const FIGURE_METRIC: Record<FigureKey, ProductionMetric> = {
  lenses: 'output', batches: 'output', remakes: 'remakes', yield: 'yield', time: 'time', fastScans: 'fast', ngQty: 'ng', defectRate: 'ng', produced: 'produced',
}

export function figureValue(figures: ProductionFigures, key: FigureKey): number | null {
  if (key === 'yield') return firstPassYield(figures.qcPassedFirst, figures.qcInspected)
  if (key === 'time') return timeVsStandard(figures.actualMinutes, figures.standardMinutes)
  if (key === 'defectRate') return defectRate(figures.ngQty, figures.finishedLenses)
  return figures[key]
}
export const isRate = (key: FigureKey) => key === 'yield' || key === 'time' || key === 'defectRate'
export const formatFigure = (key: FigureKey, value: number | null) => isRate(key) ? formatPercent(value === null ? null : Math.round(value * 10) / 10, 1) : formatNumber(value)

