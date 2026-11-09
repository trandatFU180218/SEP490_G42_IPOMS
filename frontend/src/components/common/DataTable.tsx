import { Skeleton, Table } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import type { ReactNode } from 'react'
import { Inbox } from 'lucide-react'
import { MotionSurface } from './MotionSurface'

export interface DataTableColumn<T> { key: string; header: ReactNode; cell: (row: T) => ReactNode; className?: string }
interface DataTableProps<T> {
  columns: DataTableColumn<T>[]; data: T[] | undefined; getRowKey: (row: T) => string | number;
  isLoading?: boolean; emptyText?: string; onRowClick?: (row: T) => void
}
export function DataTable<T>({ columns, data, getRowKey, isLoading = false, emptyText, onRowClick }: DataTableProps<T>) {
  const { t } = useTranslation(); const rows = data ?? []
  const rowHeaderKey = columns.find(column => column.key !== 'select' && column.key !== 'actions')?.key
  const columnClass = (column: DataTableColumn<T>) => `${column.key === 'actions' ? 'table-action-column' : ''} ${column.className ?? ''}`
  return <MotionSurface distance={0}><div className="min-w-0" aria-busy={isLoading}>
    {isLoading && <span role="status" className="sr-only">{t('loading')}</span>}
    <Table className="operational-table rounded-md border border-border bg-card shadow-none">
      <Table.ScrollContainer>
        <Table.Content aria-label={t('dataTable')} className="min-w-full tabular-nums" onRowAction={onRowClick ? key => {
          const row = rows.find(item => getRowKey(item) === key); if (row) onRowClick(row)
        } : undefined}>
          <Table.Header>{columns.map(column => <Table.Column key={column.key} id={column.key} isRowHeader={column.key === rowHeaderKey} className={`whitespace-nowrap bg-background text-muted-foreground ${columnClass(column)}`}>{column.header}</Table.Column>)}</Table.Header>
          <Table.Body renderEmptyState={() => <div className="operational-empty flex min-h-36 flex-col items-center justify-center gap-3 px-4 py-6 text-center text-sm text-muted-foreground sm:min-h-48"><Inbox size={24} strokeWidth={1.5} aria-hidden="true" />{emptyText ?? t('noData')}</div>}>
            {isLoading && !rows.length ? Array.from({ length: 5 }, (_, index) => <Table.Row key={`loading-${index}`} id={`loading-${index}`} aria-hidden="true">
              {columns.map(column => <Table.Cell key={column.key}><Skeleton className="h-4 w-24 max-w-full rounded-sm" /></Table.Cell>)}
            </Table.Row>) : rows.map(row => <Table.Row key={getRowKey(row)} id={getRowKey(row)} className={isLoading ? 'opacity-60' : undefined}>
              {columns.map(column => <Table.Cell key={column.key} className={`whitespace-nowrap ${columnClass(column)}`}>{column.key === 'actions' ? <div className="table-actions">{column.cell(row)}</div> : column.cell(row)}</Table.Cell>)}
            </Table.Row>)}
          </Table.Body>
        </Table.Content>
      </Table.ScrollContainer>
    </Table>
  </div></MotionSurface>
}
