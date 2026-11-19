import type { ReactNode } from 'react'
import { cn } from '@/utils/cn'
import { Section } from './Section'

/**
 * Building blocks of the detail pages (user 19/11 redesign). Pick by content:
 * - DetailLayout: main column + sticky summary card on the right (orders, payments, dealers, branches).
 * - KeyFigures: bento tiles for the few figures a decision depends on (approval / credit requests, dashboards of one record).
 * - DetailGroups (DetailGroups.tsx): titled groups of label / value rows for the facts.
 * - ReasonBlock: a free text written by someone (reason, note), quoted with its author.
 * Styles: reference.css "detail-*", "key-figure*", "reason-block".
 */
export function DetailLayout({ children, aside }: { children: ReactNode; aside?: ReactNode }) {
  return <div className={cn('detail-layout', aside && 'rx-layout')}>
    <div className="grid min-w-0 gap-5">{children}</div>
    {aside}
  </div>
}

/** Summary card on the right of a DetailLayout (sticky on wide screens). */
export function DetailAside({ title, actions, children }: { title: string; actions?: ReactNode; children: ReactNode }) {
  return <aside className="rx-summary order-summary" aria-label={title}><Section title={title} actions={actions}>{children}</Section></aside>
}

export interface SummaryRow { label: string; value: ReactNode; strong?: boolean }
/** Label / value lines of a summary card; values right-aligned, tabular. */
export function SummaryRows({ rows, divided }: { rows: (SummaryRow | false | null | undefined)[]; divided?: boolean }) {
  return <dl className={cn('rx-summary__rows', divided && 'rx-summary__meta')}>
    {rows.filter((row): row is SummaryRow => !!row).map(row => <div key={row.label} className={row.strong ? 'rx-summary__strong' : undefined}>
      <dt>{row.label}</dt><dd className="detail-wrap">{row.value ?? '-'}</dd></div>)}
  </dl>
}

/** Bento grid of key figures: tiles of one or two columns. */
export function KeyFigures({ children, label }: { children: ReactNode; label: string }) {
  return <div className="key-figures" role="group" aria-label={label}>{children}</div>
}

export type KeyFigureTone = 'default' | 'accent' | 'danger' | 'warning' | 'success'
/** One tile: label, large value, a short hint (comparison, "when requested"…), optional extra (bar, badge). */
export function KeyFigure({ label, value, hint, tone = 'default', wide, text, children }: {
  label: string; value: ReactNode; hint?: ReactNode; tone?: KeyFigureTone; wide?: boolean; /** The value is a short sentence, not a figure (smaller type). */ text?: boolean; children?: ReactNode
}) {
  return <div className="key-figure" data-tone={tone} data-wide={wide || undefined} data-text={text || undefined}>
    <span className="key-figure__label">{label}</span>
    <strong className="key-figure__value tabular-nums">{value}</strong>
    {hint && <span className="key-figure__hint">{hint}</span>}
    {children}
  </div>
}

/** Text written by someone (reason, note) as a quote, with who wrote it and when. */
export function ReasonBlock({ children, author, empty }: { children?: ReactNode; author?: ReactNode; empty: string }) {
  const blank = children === null || children === undefined || children === ''
  return <figure className="reason-block" data-empty={blank || undefined}>
    <blockquote className="whitespace-pre-line">{blank ? empty : children}</blockquote>
    {author && !blank && <figcaption>{author}</figcaption>}
  </figure>
}

export interface TimelineStep { key: string; label: string; meta?: ReactNode; state: 'done' | 'current' | 'todo' | 'danger' }
/** Vertical steps of a record's progress (warranty request, order…): done steps filled, the current one ringed. */
export function DetailTimeline({ steps, label }: { steps: TimelineStep[]; label: string }) {
  return <ol className="detail-timeline" aria-label={label}>
    {steps.map(step => <li key={step.key} data-state={step.state} aria-current={step.state === 'current' ? 'step' : undefined}>
      <span className="detail-timeline__dot" aria-hidden="true" />
      <div className="min-w-0"><span className="detail-timeline__label">{step.label}</span>{step.meta && <span className="detail-timeline__meta">{step.meta}</span>}</div>
    </li>)}
  </ol>
}

/** Thin bar of a share (0–100 %), coloured by a tone the caller takes from the server's status. */
export function ShareBar({ percent, tone = 'default', label }: { percent: number; tone?: KeyFigureTone; label: string }) {
  const value = Math.max(0, Math.min(100, percent))
  return <div className="share-bar" data-tone={tone} role="meter" aria-label={label} aria-valuemin={0} aria-valuemax={100} aria-valuenow={Math.round(value)}>
    <span style={{ width: `${value}%` }} /></div>
}
