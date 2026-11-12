import { CountingNumber } from '@animate-ui/react/primitives/texts/counting-number'
import { useShouldReduceMotion } from '@animate-ui/react/utils/motion'
import type { LucideIcon } from 'lucide-react'
import type { ReactNode } from 'react'
import { formatNumber } from '@/utils/format'
import { MotionSurface } from './MotionSurface'
import type { StatusTone } from './StatusBadge'

export interface StatTileProps {
  label: string
  /** Real figure from an existing query (a count, or a formatted value such as a duration); undefined while loading (shows "-"). Never made up. */
  value: number | ReactNode | undefined
  tone?: StatusTone | 'highlight'
  hint?: ReactNode
  /** Makes the tile a quick filter; `selected` marks the active one. */
  onPress?: () => void
  selected?: boolean
  /** Icon in the top-right box, chosen for what the figure counts; no icon when none is given. */
  icon?: LucideIcon
}

/** Whole numbers count up from 0 when they appear and from the old value when they change (animate-ui CountingNumber). */
function TileNumber({ value }: { value: number }) {
  const reduce = useShouldReduceMotion()
  if (reduce || !Number.isInteger(value)) return <>{formatNumber(value)}</>
  return <CountingNumber number={value} thousandSeparator="." transition={{ stiffness: 110, damping: 24 }} aria-label={formatNumber(value)} />
}

export function StatTile({ label, value, tone = 'neutral', hint, onPress, selected, icon }: StatTileProps) {
  const Icon = icon
  const body = <>
    <span className="stat-tile__label">{label}{Icon && <span className="stat-tile__icon" aria-hidden="true"><Icon /></span>}</span>
    <span className="stat-tile__value">{value === undefined || value === null ? '-' : typeof value === 'number' ? <TileNumber value={value} /> : value}</span>
    {hint && <span className="stat-tile__hint">{hint}</span>}
  </>
  return onPress
    ? <button type="button" className="stat-tile" data-tone={tone} aria-pressed={!!selected} onClick={onPress}>{body}</button>
    : <div className="stat-tile" data-tone={tone}>{body}</div>
}

/** Row of 2–4 real figures above a list; tiles can act as quick filters. */
export function StatStrip({ children, label }: { children: ReactNode; label: string }) {
  return <MotionSurface distance={4}><section className="stat-strip" aria-label={label}>{children}</section></MotionSurface>
}
