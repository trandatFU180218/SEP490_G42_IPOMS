import type { ReactNode } from 'react'
import { formatNumber } from '@/utils/format'
import { MotionSurface } from './MotionSurface'
import type { StatusTone } from './StatusBadge'

export interface StatTileProps {
  label: string
  /** Real count from an existing query; undefined while loading (shows "—"). Never a made-up figure. */
  value: number | undefined
  tone?: StatusTone | 'highlight'
  hint?: ReactNode
  /** Makes the tile a quick filter; `selected` marks the active one. */
  onPress?: () => void
  selected?: boolean
}

export function StatTile({ label, value, tone = 'neutral', hint, onPress, selected }: StatTileProps) {
  const body = <>
    <span className="stat-tile__label">{label}</span>
    <span className="stat-tile__value">{value === undefined ? '—' : formatNumber(value)}</span>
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
