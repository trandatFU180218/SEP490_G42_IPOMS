import { ArrowRight, PencilLine } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import type { OrderChangedField } from '@/types/order'

/** Translated name of a changed field key (constants/orderRules.ts returnedOrderChanges): "Cặp 1 · Mắt R · SPH", "Ghi chú"... */
function useChangedFieldLabel() {
  const { t } = useTranslation('orders')
  return (field: string) => {
    const parts = field.split('.')
    if (parts[0] !== 'items') return t(`changed.fields.${field}`, { defaultValue: field })
    const pair = t('changed.item', { n: parts[1] })
    if (parts.length === 3) return `${pair} · ${t(`changed.fields.${parts[2]}`, { defaultValue: parts[2] })}`
    return `${pair} · ${t('changed.eye', { side: parts[2] })} · ${t(`changed.fields.${parts[3]}`, { defaultValue: parts[3] })}`
  }
}

/**
 * UC-DE-13: fields edited since the order was returned, each with an "Edited" mark (text + icon, not colour only) and
 * old → new. Used live on the edit form and, after the resubmission, on the order detail for CS / Lab.
 */
export function OrderChangedFields({ rows, emptyText }: { rows: OrderChangedField[]; emptyText: string }) {
  const { t } = useTranslation('orders')
  const label = useChangedFieldLabel()
  if (!rows.length) return <p className="text-sm text-muted-foreground">{emptyText}</p>
  return <ul className="grid gap-2" aria-label={t('changed.title')}>
    {rows.map(row => <li key={row.field} className="grid gap-1 rounded-md border border-border px-3 py-2 text-sm sm:grid-cols-[minmax(0,14rem)_minmax(0,1fr)] sm:items-center sm:gap-3">
      <span className="flex items-center gap-2 font-medium">
        <PencilLine aria-hidden="true" size={16} className="shrink-0 text-brand" />
        <span><span className="sr-only">{t('changed.edited')}: </span>{label(row.field)}</span>
      </span>
      <span className="flex flex-wrap items-center gap-2 tabular-nums">
        <span className="text-muted-foreground line-through decoration-1">{row.oldValue ?? '-'}</span>
        <ArrowRight aria-label={t('changed.to')} size={14} className="shrink-0" />
        <span className="font-medium">{row.newValue ?? '-'}</span>
      </span>
    </li>)}
  </ul>
}
