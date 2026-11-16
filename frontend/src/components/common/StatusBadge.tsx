import { Chip } from '@heroui/react'
import type { ReactNode } from 'react'
import { MotionSurface } from './MotionSurface'

export type StatusTone = 'neutral' | 'info' | 'success' | 'warning' | 'danger'

/** Tone of the business status → colour of the HeroUI Chip; the colours themselves come from the HeroUI theme. */
const CHIP_COLOR = { neutral: 'default', info: 'accent', success: 'success', warning: 'warning', danger: 'danger' } as const

/** Same tone as text only (the chip's text colour), for places where a pill would be too heavy, e.g. dropdown options. */
const TEXT_COLOR = {
  neutral: 'text-[#334155]', // same as the neutral chip text (reference.css .chip--default)
  info: 'text-[var(--accent-soft-foreground)]',
  success: 'text-[var(--success-soft-foreground)]',
  warning: 'text-[var(--warning-soft-foreground)]',
  danger: 'text-[var(--danger-soft-foreground)]',
} as const

/** Status pill: text + theme colour, no icon (the text already says it; icons are kept for icon-only controls). */
export function StatusBadge({ tone, children }: { tone: StatusTone; children: ReactNode }) {
  return <Chip size="sm" variant="soft" color={CHIP_COLOR[tone]} className="status-badge">
    <MotionSurface key={tone} distance={0}><span className="inline-flex items-center">{children}</span></MotionSurface>
  </Chip>
}

/** Status as coloured text, without the pill. */
export function StatusText({ tone, children }: { tone: StatusTone; children: ReactNode }) {
  return <span className={TEXT_COLOR[tone]}>{children}</span>
}
