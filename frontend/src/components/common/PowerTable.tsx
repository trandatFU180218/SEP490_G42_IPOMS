import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { formatDiopter } from '@/utils/format'

export interface PowerRow { eye: string; sph: number | null; cyl: number | null; axis: number | null; add: number | null; quantity?: number }

/** SPH / CYL / AXIS / ADD per eye (GBR-CM-13 format). `highlight` marks eyes to look at; `extra` adds columns. */
export function PowerTable<R extends PowerRow>({ rows, highlight = [], showQuantity, extra, label }: {
  rows: R[]
  highlight?: string[]
  showQuantity?: boolean
  extra?: { header: ReactNode; cell: (row: R) => ReactNode }[]
  label?: string
}) {
  const { t } = useTranslation('production')
  return <div className="overflow-x-auto">
    <table className="power-table" aria-label={label}>
      <thead><tr>
        {(['eye', 'sph', 'cyl', 'axis', 'add'] as const).map(column => <th key={column} scope="col">{t(`eye.${column}`)}</th>)}
        {showQuantity && <th scope="col">{t('eye.quantity')}</th>}
        {extra?.map((column, index) => <th key={index} scope="col">{column.header}</th>)}
      </tr></thead>
      <tbody>{rows.map(row => <tr key={row.eye} data-highlight={highlight.includes(row.eye) || undefined}>
        <th scope="row">{row.eye}</th>
        <td>{formatDiopter(row.sph)}</td><td>{formatDiopter(row.cyl)}</td><td>{row.axis ?? '-'}</td><td>{formatDiopter(row.add)}</td>
        {showQuantity && <td>{row.quantity ?? '-'}</td>}
        {extra?.map((column, index) => <td key={index}>{column.cell(row)}</td>)}
      </tr>)}</tbody>
    </table>
  </div>
}
