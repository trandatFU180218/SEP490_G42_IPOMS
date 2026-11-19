import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'

/**
 * Detail pages (order detail, dealer detail; user 19/11 redesign): titled groups of label / value rows, laid out side by side
 * (DetailGroups) so a field is found by its topic first, then by scanning the label column. Styles: reference.css "detail-*".
 */
export function DetailGroups({ children, columns }: { children: ReactNode; /** Fixed 2 columns on wide screens (default: as many as fit). */ columns?: 2 }) {
  return <div className="detail-groups" data-columns={columns}>{children}</div>
}

/** One topic (customer, dealer, lens configuration…) with its rows. */
export function DetailGroup({ title, children }: { title: string; children: ReactNode }) {
  return <section className="detail-group"><h3 className="detail-group__title">{title}</h3><dl className="detail-rows">{children}</dl></section>
}

/** Rows without a group title (a single topic already named by its panel). */
export function DetailRows({ children }: { children: ReactNode }) {
  return <dl className="detail-rows">{children}</dl>
}

/** One label / value row; an empty value (null, undefined, '', false) shows "Không có" in muted italics (user 19/11: lighter than "-"). */
export function DetailRow({ label, children, numeric }: { label: string; children: ReactNode; numeric?: boolean }) {
  const { t } = useTranslation()
  const empty = children === null || children === undefined || children === '' || children === false
  return <div><dt>{label}</dt><dd className={numeric ? 'tabular-nums' : undefined} data-empty={empty || undefined}>{empty ? t('noValue') : children}</dd></div>
}
