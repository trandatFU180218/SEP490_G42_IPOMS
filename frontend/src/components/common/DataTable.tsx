import { Skeleton, Table } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import type { ReactNode } from 'react'
import { Inbox } from 'lucide-react'
import { MotionSurface } from './MotionSurface'

export interface DataTableColumn<T> { key: string; header: ReactNode; cell: (row: T) => ReactNode; className?: string }
interface DataTableProps<T> {
  columns: DataTableColumn<T>[]; data: T[] | undefined; getRowKey: (row: T) => string | number;
  isLoading?: boolean; emptyText?: string; onRowClick?: (row: T) => void
  /** Row shown as selected (e.g. the one open in a DetailPanel). */
  selectedKey?: string | number | null
  /** Accessible name of the table. */
  label?: string
}

/**
 * One solid data surface (8px): light header, horizontal dividers only, hover / selected rows, scrolls sideways on
 * small screens. The first non-select column is the row header; an `actions` column is pushed to the right.
 */
export function DataTable<T>({ columns, data, getRowKey, isLoading = false, emptyText, onRowClick, selectedKey, label }: DataTableProps<T>) {
  const { t } = useTranslation(); const rows = data ?? []
  const rowHeaderKey = columns.find(column => column.key !== 'select' && column.key !== 'actions')?.key
  const columnClass = (column: DataTableColumn<T>) => `${column.key === 'actions' ? 'table-action-column' : ''} ${column.className ?? ''}`
  return <MotionSurface distance={0}><div className="min-w-0" aria-busy={isLoading}>
    {isLoading && <span role="status" className="sr-only">{t('loading')}</span>}
    <Table className="data-table">
      <Table.ScrollContainer>
        <Table.Content aria-label={label ?? t('dataTable')} className="min-w-full tabular-nums" onRowAction={onRowClick ? key => {
          const row = rows.find(item => getRowKey(item) === key); if (row) onRowClick(row)
        } : undefined}>
          <Table.Header>{columns.map(column => <Table.Column key={column.key} id={column.key} isRowHeader={column.key === rowHeaderKey} className={`whitespace-nowrap ${columnClass(column)}`}>{column.header}</Table.Column>)}</Table.Header>
          <Table.Body renderEmptyState={() => <div className="data-table__empty flex min-h-40 flex-col items-center justify-center gap-3 px-4 py-8 text-center text-sm text-muted-foreground">
            <span className="flex size-11 items-center justify-center rounded-lg bg-ice"><Inbox size={20} strokeWidth={1.6} className="text-steel" aria-hidden="true" /></span>{emptyText ?? t('noData')}
          </div>}>
            {isLoading && !rows.length ? Array.from({ length: 5 }, (_, index) => <Table.Row key={`loading-${index}`} id={`loading-${index}`} aria-hidden="true">
              {columns.map(column => <Table.Cell key={column.key}><Skeleton className="h-4 w-24 max-w-full rounded-sm" /></Table.Cell>)}
            </Table.Row>) : rows.map(row => {
              const key = getRowKey(row)
              return <Table.Row key={key} id={key} data-selected-row={selectedKey === key || undefined} className={isLoading ? 'opacity-60' : onRowClick ? 'cursor-pointer' : undefined}>
                {columns.map(column => <Table.Cell key={column.key} className={`whitespace-nowrap ${columnClass(column)}`}>{column.key === 'actions' ? <div className="table-actions">{column.cell(row)}</div> : column.cell(row)}</Table.Cell>)}
              </Table.Row>
            })}
          </Table.Body>
        </Table.Content>
      </Table.ScrollContainer>
    </Table>
  </div></MotionSurface>
}
